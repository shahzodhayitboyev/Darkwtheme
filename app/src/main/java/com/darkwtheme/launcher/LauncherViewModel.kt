package com.darkwtheme.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class Screen { HOME, DRAWER, SETTINGS, HIDDEN, SECURITY }
enum class CredType { PIN, PATTERN }

data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap,
    val originalLabel: String = label,
    val customIcon: Boolean = false,
) {
    val key: String get() = "$packageName/$activityName"
}

class AuthRequest(val title: String, val onSuccess: () -> Unit)

/** PackageManager orqali o'rnatilgan ilovalarni o'qiydi. */
object AppRepository {
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                AppEntry(
                    label = ri.loadLabel(pm).toString(),
                    packageName = ri.activityInfo.packageName,
                    activityName = ri.activityInfo.name,
                    icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap(),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
}

class LauncherPrefs(context: Context) {
    private val sp = context.getSharedPreferences("dark_wtheme", Context.MODE_PRIVATE)

    var showIcons: Boolean
        get() = sp.getBoolean("show_icons", true)
        set(v) = sp.edit().putBoolean("show_icons", v).apply()

    var monochrome: Boolean
        get() = sp.getBoolean("monochrome", true)
        set(v) = sp.edit().putBoolean("monochrome", v).apply()

    var showClock: Boolean
        get() = sp.getBoolean("show_clock", true)
        set(v) = sp.edit().putBoolean("show_clock", v).apply()

    var autoKeyboard: Boolean
        get() = sp.getBoolean("auto_keyboard", false)
        set(v) = sp.edit().putBoolean("auto_keyboard", v).apply()

    var clockStyle: Int
        get() = sp.getInt("clock_style", 0)
        set(v) = sp.edit().putInt("clock_style", v).apply()

    var clock24: Boolean
        get() = sp.getBoolean("clock_24", true)
        set(v) = sp.edit().putBoolean("clock_24", v).apply()

    var favorites: List<String>
        get() = sp.getString("favorites", "").orEmpty().split(",").filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("favorites", v.joinToString(",")).apply()

    // ---- Yashirilgan va qulflangan ilovalar ----
    var hidden: Set<String>
        get() = sp.getStringSet("hidden", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("hidden", v.toSet()).apply()

    var locked: Set<String>
        get() = sp.getStringSet("locked", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("locked", v.toSet()).apply()

    // ---- Ilova bo'yicha nom va ikonka ----
    fun label(pkg: String): String? = sp.getString("label_$pkg", null)
    fun setLabel(pkg: String, value: String?) {
        val e = sp.edit()
        if (value == null) e.remove("label_$pkg") else e.putString("label_$pkg", value)
        e.apply()
    }

    /** 0 = asl ikonka, 1 = harfli doira, 2 = galereyadan rasm */
    fun iconMode(pkg: String): Int = sp.getInt("iconmode_$pkg", 0)
    fun setIconMode(pkg: String, mode: Int) {
        val e = sp.edit()
        if (mode == 0) e.remove("iconmode_$pkg") else e.putInt("iconmode_$pkg", mode)
        e.apply()
    }

    // ---- PIN / grafik chizma (faqat tuzlangan PBKDF2 xesh saqlanadi) ----
    val credentialType: CredType?
        get() = sp.getString("cred_type", null)?.let { runCatching { CredType.valueOf(it) }.getOrNull() }

    fun saveCredential(type: CredType, secret: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        sp.edit()
            .putString("cred_type", type.name)
            .putString("cred_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("cred_hash", Base64.encodeToString(hash(secret, salt), Base64.NO_WRAP))
            .apply()
    }

    fun verifyCredential(secret: String): Boolean {
        val salt = sp.getString("cred_salt", null) ?: return false
        val stored = sp.getString("cred_hash", null) ?: return false
        val expected = Base64.decode(stored, Base64.NO_WRAP)
        val actual = hash(secret, Base64.decode(salt, Base64.NO_WRAP))
        return MessageDigest.isEqual(expected, actual)
    }

    fun clearCredential() {
        sp.edit().remove("cred_type").remove("cred_salt").remove("cred_hash").apply()
    }

    private fun hash(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, 20_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = LauncherPrefs(app)
    private var rawApps: List<AppEntry> = emptyList()
    private val iconCache = HashMap<String, ImageBitmap>()
    private val iconDir = File(app.filesDir, "icons").apply { mkdirs() }

    // Ko'rinadigan ilovalar (yashirinlari chiqarib tashlangan, nom/ikonka qo'llangan)
    var apps by mutableStateOf<List<AppEntry>>(emptyList()); private set
    var hiddenApps by mutableStateOf<List<AppEntry>>(emptyList()); private set

    var screen by mutableStateOf(Screen.HOME)
    var query by mutableStateOf("")
    var menuApp by mutableStateOf<AppEntry?>(null)
    var editApp by mutableStateOf<AppEntry?>(null)
    var notice by mutableStateOf<String?>(null)

    var showIcons by mutableStateOf(prefs.showIcons); private set
    var monochrome by mutableStateOf(prefs.monochrome); private set
    var showClock by mutableStateOf(prefs.showClock); private set
    var autoKeyboard by mutableStateOf(prefs.autoKeyboard); private set
    var clockStyle by mutableStateOf(prefs.clockStyle); private set
    var clock24 by mutableStateOf(prefs.clock24); private set
    var favorites by mutableStateOf(prefs.favorites); private set

    var hidden by mutableStateOf(prefs.hidden); private set
    var locked by mutableStateOf(prefs.locked); private set
    var credentialType by mutableStateOf(prefs.credentialType); private set
    val hasCredential: Boolean get() = credentialType != null

    // Autentifikatsiya oynasi holati
    var auth by mutableStateOf<AuthRequest?>(null)
    var authError by mutableStateOf<String?>(null); private set
    var authErrorTick by mutableStateOf(0); private set
    private var failedAttempts = 0
    private var lockedUntil = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(receiver) }
    }

    fun refresh() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.Default) { AppRepository.load(getApplication()) }
            rawApps = list
            rebuild()
        }
    }

    // ------------------------- ko'rinish ro'yxatini qurish -------------------------
    private fun rebuild() {
        val all = rawApps.map { applyCustom(it) }.sortedBy { it.label.lowercase() }
        apps = all.filter { it.packageName !in hidden }
        hiddenApps = all.filter { it.packageName in hidden }
    }

    private fun applyCustom(raw: AppEntry): AppEntry {
        val pkg = raw.packageName
        val label = prefs.label(pkg) ?: raw.label
        return when (prefs.iconMode(pkg)) {
            1 -> raw.copy(label = label, icon = letterIcon(label), customIcon = true)
            2 -> loadCustomIcon(pkg)
                ?.let { raw.copy(label = label, icon = it, customIcon = true) }
                ?: raw.copy(label = label)
            else -> raw.copy(label = label)
        }
    }

    private fun iconFile(pkg: String) = File(iconDir, "$pkg.png")

    private fun loadCustomIcon(pkg: String): ImageBitmap? =
        iconCache[pkg] ?: BitmapFactory.decodeFile(iconFile(pkg).path)
            ?.asImageBitmap()
            ?.also { iconCache[pkg] = it }

    // ------------------------- navigatsiya -------------------------
    fun goHome() {
        screen = Screen.HOME
        query = ""
        menuApp = null
        auth = null
    }

    /** Launcherdan chiqib ketilganda maxfiy ekranlarni yopamiz. */
    fun onLeave() {
        if (screen == Screen.HIDDEN) screen = Screen.HOME
        auth = null
    }

    // ------------------------- ilovani ochish -------------------------
    fun open(app: AppEntry) {
        if (app.packageName in locked) {
            requireAuth(app.label) { launchNow(app) }
        } else {
            launchNow(app)
        }
    }

    private fun launchNow(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { getApplication<Application>().startActivity(intent) }
        goHome()
    }

    // ------------------------- sevimlilar -------------------------
    fun toggleFavorite(pkg: String) {
        val new = if (pkg in favorites) favorites - pkg else favorites + pkg
        favorites = new
        prefs.favorites = new
    }

    // ------------------------- yashirish / qulflash -------------------------
    fun hide(pkg: String) {
        hidden = hidden + pkg
        prefs.hidden = hidden
        rebuild()
    }

    fun unhide(pkg: String) {
        hidden = hidden - pkg
        prefs.hidden = hidden
        rebuild()
    }

    fun toggleLock(app: AppEntry) {
        val pkg = app.packageName
        menuApp = null
        when {
            pkg in locked -> requireAuth("Qulfni olish") {
                locked = locked - pkg
                prefs.locked = locked
            }
            !hasCredential -> {
                notice = "Ilovani qulflash uchun avval PIN yoki grafik chizma o'rnating."
                screen = Screen.SECURITY
            }
            else -> {
                locked = locked + pkg
                prefs.locked = locked
            }
        }
    }

    // ------------------------- PIN / grafik chizma -------------------------
    fun setCredential(type: CredType, secret: String) {
        prefs.saveCredential(type, secret)
        credentialType = type
        notice = null
    }

    fun removeCredential() {
        prefs.clearCredential()
        credentialType = null
        locked = emptySet()
        prefs.locked = emptySet()
    }

    fun requireAuth(title: String, action: () -> Unit) {
        if (!hasCredential) {
            action()
        } else {
            authError = null
            auth = AuthRequest(title, action)
        }
    }

    fun submitAuth(secret: String) {
        val request = auth ?: return
        val now = SystemClock.elapsedRealtime()
        if (now < lockedUntil) {
            authError = "Juda ko'p urinish. " + ((lockedUntil - now) / 1000 + 1) + " soniya kuting."
            authErrorTick++
            return
        }
        if (prefs.verifyCredential(secret)) {
            failedAttempts = 0
            authError = null
            auth = null
            request.onSuccess()
        } else {
            failedAttempts++
            if (failedAttempts >= 5) {
                failedAttempts = 0
                lockedUntil = now + 30_000L
                authError = "5 marta xato. 30 soniya kuting."
            } else {
                authError = "Noto'g'ri. Qaytadan urinib ko'ring."
            }
            authErrorTick++
        }
    }

    // ------------------------- nom va ikonka -------------------------
    fun iconModeOf(pkg: String): Int = prefs.iconMode(pkg)

    fun applyCustomization(pkg: String, name: String, mode: Int) {
        val original = rawApps.firstOrNull { it.packageName == pkg }?.originalLabel
        val clean = name.trim()
        prefs.setLabel(pkg, if (clean.isEmpty() || clean == original) null else clean)
        val finalMode = if (mode == 2 && !iconFile(pkg).exists()) 0 else mode
        prefs.setIconMode(pkg, finalMode)
        rebuild()
    }

    fun setCustomImage(pkg: String, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = decodeCircle(getApplication(), uri, 192) ?: return@runCatching false
                    iconFile(pkg).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    true
                }.getOrDefault(false)
            }
            if (ok) {
                iconCache.remove(pkg)
                prefs.setIconMode(pkg, 2)
                rebuild()
            }
        }
    }

    // ------------------------- tizim oynalari -------------------------
    fun openAppInfo(app: AppEntry) = startSafe(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName))
    )

    fun uninstall(app: AppEntry) = startSafe(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName))
    )

    fun openDefaultLauncherSettings() = startSafe(Intent(Settings.ACTION_HOME_SETTINGS))

    private fun startSafe(intent: Intent) {
        runCatching {
            getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ------------------------- sozlamalar -------------------------
    fun setShowIcons(v: Boolean) { showIcons = v; prefs.showIcons = v }
    fun setMonochrome(v: Boolean) { monochrome = v; prefs.monochrome = v }
    fun setShowClock(v: Boolean) { showClock = v; prefs.showClock = v }
    fun setClockStyle(v: Int) { clockStyle = v; prefs.clockStyle = v }
    fun setClock24(v: Boolean) { clock24 = v; prefs.clock24 = v }
    fun setAutoKeyboard(v: Boolean) { autoKeyboard = v; prefs.autoKeyboard = v }
}

/** Oq doira ichida qora bosh harf: minimalist "harfli" ikonka. */
private fun letterIcon(label: String, size: Int = 128): ImageBitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xFFFFFFFF.toInt()
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    paint.color = 0xFF000000.toInt()
    paint.textSize = size * 0.5f
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    val letter = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
    canvas.drawText(letter, size / 2f, y, paint)
    return bmp.asImageBitmap()
}

/** Galereya rasmini kvadratga qirqib, doira shaklida qaytaradi. */
private fun decodeCircle(context: Context, uri: Uri, size: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= size * 2 && bounds.outHeight / (sample * 2) >= size * 2) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val src = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val side = minOf(src.width, src.height)
    val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
    val scaled = Bitmap.createScaledBitmap(cropped, size, size, true)
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(scaled, 0f, 0f, paint)
    return out
}
