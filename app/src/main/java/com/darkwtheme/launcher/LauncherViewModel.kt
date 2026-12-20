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
import android.app.WallpaperManager
import android.widget.Toast
import androidx.compose.runtime.Immutable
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

const val HOME_COLS = 5
const val PAGE_MUL = 1000
const val MAX_HOME_PAGES = 10

/**
 * Bosh ekran katakchalariga ilovalarni joylaydi. Saqlangan joy to'g'ri va bo'sh bo'lsa saqlanadi,
 * aks holda ilova birinchi bo'sh katakka tushadi (kerak bo'lsa yangi sahifa ochiladi).
 * blocked — soat va vidjetlar egallagan kataklar (sahifa * 1000 + katak).
 */
fun computeHomeLayout(
    favs: List<String>,
    stored: Map<String, Int>,
    rows: Int,
    blocked: Set<Int>,
    minPages: Int,
): Pair<Map<String, Int>, Int> {
    val perPage = HOME_COLS * rows.coerceAtLeast(1)
    var pages = minPages.coerceAtLeast(1)
    val used = HashSet<Int>()
    val result = LinkedHashMap<String, Int>()
    val pending = ArrayList<String>()
    for (pkg in favs) {
        val v = stored[pkg]
        val pg = if (v != null) v / PAGE_MUL else -1
        val sl = if (v != null) v % PAGE_MUL else -1
        val ok = v != null && pg in 0 until MAX_HOME_PAGES && sl in 0 until perPage && v !in blocked
        if (ok && used.add(v!!)) {
            result[pkg] = v
            if (pg >= pages) pages = pg + 1
        } else {
            pending.add(pkg)
        }
    }
    for (pkg in pending) {
        var placed = false
        var pg = 0
        while (!placed) {
            if (pg >= pages) pages = pg + 1
            for (sl in 0 until perPage) {
                val v = pg * PAGE_MUL + sl
                if (v in blocked) continue
                if (used.add(v)) {
                    result[pkg] = v
                    placed = true
                    break
                }
            }
            pg++
        }
    }
    return result to pages
}

enum class Screen { HOME, DRAWER, SETTINGS, HIDDEN, SECURITY }
enum class CredType { PIN, PATTERN }

@Immutable
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap,
    val originalLabel: String = label,
    val customIcon: Boolean = false,
) {
    val key: String = "$packageName/$activityName"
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
        get() = sp.getBoolean("show_clock", false)
        set(v) = sp.edit().putBoolean("show_clock", v).apply()

    /** Bosh sahifaga erkin joylangan vidjetlar: id -> sahifa * 1000 + qator */
    var placedWidgets: Map<String, Int>
        get() = sp.getString("placed_widgets", "").orEmpty().split(";").mapNotNull { e ->
            val i = e.lastIndexOf(':')
            val n = e.substring(i + 1).toIntOrNull()
            if (i > 0 && n != null) e.substring(0, i) to n else null
        }.toMap()
        set(v) = sp.edit().putString("placed_widgets", v.entries.joinToString(";") { it.key + ":" + it.value }).apply()

    /** Eski "guruh" vidjetlari erkin joylashga bir marta o'tkazilganmi. */
    var widgetsMigrated: Boolean
        get() = sp.getBoolean("widgets_migrated", false)
        set(v) = sp.edit().putBoolean("widgets_migrated", v).apply()

    /** Bosh ekrandagi yoqilgan vidjetlar (id lar ro'yxati) */
    var widgets: List<String>
        get() = sp.getString("widgets", "quote").orEmpty().split(",").filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("widgets", v.joinToString(",")).apply()

    var autoKeyboard: Boolean
        get() = sp.getBoolean("auto_keyboard", false)
        set(v) = sp.edit().putBoolean("auto_keyboard", v).apply()

    /** 0 = ichki rasm (Oy va ko'l), 1 = tizim fon rasmi */
    var bgMode: Int
        get() = sp.getInt("bg_mode", 1)
        set(v) = sp.edit().putInt("bg_mode", v).apply()

    var drawerGrid: Boolean
        get() = sp.getBoolean("drawer_grid", true)
        set(v) = sp.edit().putBoolean("drawer_grid", v).apply()

    var wallpaperApplied: Boolean
        get() = sp.getBoolean("wallpaper_applied", false)
        set(v) = sp.edit().putBoolean("wallpaper_applied", v).apply()

    var bubbles: List<String>
        get() = sp.getString("bubbles", "").orEmpty().split(",").filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("bubbles", v.joinToString(",")).apply()

    /** Boshqa ilova ichidan pastdan ushlab chetga olib borib pufakcha qilish ishorasi */
    var edgeGesture: Boolean
        get() = sp.getBoolean("edge_gesture", true)
        set(v) = sp.edit().putBoolean("edge_gesture", v).apply()

    var lockSettings: Boolean
        get() = sp.getBoolean("lock_settings", false)
        set(v) = sp.edit().putBoolean("lock_settings", v).apply()

    /** Soat joylashuvi: 0 = tepada, 1 = o'rtada, 2 = pastda */
    var clockPos: Int
        get() = sp.getInt("clock_pos", 0)
        set(v) = sp.edit().putInt("clock_pos", v).apply()

    var dim: Float
        get() = sp.getFloat("dim", 0.28f)
        set(v) = sp.edit().putFloat("dim", v).apply()

    var gridColumns: Int
        get() = sp.getInt("grid_columns", 4)
        set(v) = sp.edit().putInt("grid_columns", v).apply()

    fun useCount(pkg: String): Int = sp.getInt("use_$pkg", 0)
    fun bumpUse(pkg: String) = sp.edit().putInt("use_$pkg", useCount(pkg) + 1).apply()

    var clockStyle: Int
        get() = sp.getInt("clock_style", 0)
        set(v) = sp.edit().putInt("clock_style", v).apply()

    var clock24: Boolean
        get() = sp.getBoolean("clock_24", true)
        set(v) = sp.edit().putBoolean("clock_24", v).apply()

    var favorites: List<String>
        get() = sp.getString("favorites", "").orEmpty().split(",").filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("favorites", v.joinToString(",")).apply()

    // ---- Bosh ekran sahifalari va ilovalar joylashuvi ----
    var homePages: Int
        get() = sp.getInt("home_pages", 1).coerceAtLeast(1)
        set(v) = sp.edit().putInt("home_pages", v).apply()

    /** paket -> sahifa * 1000 + katak raqami (qator * ustunlar + ustun) */
    var homePos: Map<String, Int>
        get() = sp.getString("home_pos", "").orEmpty().split(";").mapNotNull { e ->
            val i = e.lastIndexOf(':')
            val n = e.substring(i + 1).toIntOrNull()
            if (i > 0 && n != null) e.substring(0, i) to n else null
        }.toMap()
        set(v) = sp.edit().putString("home_pos", v.entries.joinToString(";") { it.key + ":" + it.value }).apply()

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
    var widgets by mutableStateOf(prefs.widgets); private set
    var placed by mutableStateOf(prefs.placedWidgets); private set
    var swRunning by mutableStateOf(false); private set
    var swStart by mutableStateOf(0L); private set
    var swAccum by mutableStateOf(0L); private set
    var autoKeyboard by mutableStateOf(prefs.autoKeyboard); private set
    var clockStyle by mutableStateOf(prefs.clockStyle); private set
    var bgMode by mutableStateOf(prefs.bgMode); private set
    var drawerGrid by mutableStateOf(prefs.drawerGrid); private set
    var dim by mutableStateOf(prefs.dim); private set
    var gridColumns by mutableStateOf(prefs.gridColumns); private set
    var lockSettings by mutableStateOf(prefs.lockSettings); private set
    var edgeGesture by mutableStateOf(prefs.edgeGesture); private set
    var clockPos by mutableStateOf(prefs.clockPos); private set
    var usageTick by mutableStateOf(0); private set
    var clock24 by mutableStateOf(prefs.clock24); private set
    var favorites by mutableStateOf(prefs.favorites); private set
    var homePos by mutableStateOf(prefs.homePos); private set
    var homePages by mutableStateOf(prefs.homePages); private set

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
        // Hamma vidjet alohida (erkin) bo'lishi uchun: soat bilan guruhlangan eskilarini bir marta o'tkazamiz
        if (!prefs.widgetsMigrated) {
            val loose = widgets.filter { it !in placed }
            if (loose.isNotEmpty()) {
                placed = placed + loose.associateWith { 900 }
                prefs.placedWidgets = placed
            }
            prefs.widgetsMigrated = true
        }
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
        prefs.bumpUse(app.packageName); usageTick++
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

    // ------------------------- bosh ekran sahifalari -------------------------
    /** Hisoblangan joylashuvni saqlaydi (ilovalar hali yuklanmagan bo'lsa chaqirilmaydi). */
    fun setHomeLayout(layout: Map<String, Int>, pages: Int) {
        val keep = homePos.filter { (k, _) -> k !in layout && k in favorites }
        homePos = layout + keep
        homePages = pages.coerceAtLeast(1)
        prefs.homePos = homePos
        prefs.homePages = homePages
    }

    /** Ilovani boshqa katakka o'tkazadi; katak band bo'lsa, ikkala ilova o'rin almashadi. */
    fun moveHome(pkg: String, target: Int, layout: Map<String, Int>, pages: Int) {
        val next = layout.toMutableMap()
        val old = next[pkg]
        val other = next.entries.firstOrNull { it.value == target && it.key != pkg }?.key
        if (other != null && old != null) next[other] = old
        next[pkg] = target
        setHomeLayout(next, maxOf(pages, target / PAGE_MUL + 1))
    }

    fun addHomePage(currentPages: Int) {
        if (currentPages >= MAX_HOME_PAGES) return
        homePages = currentPages + 1
        prefs.homePages = homePages
    }

    /** Faqat bo'sh sahifani o'chiradi; yuqoridagi sahifalar bittaga pastga siljiydi. */
    fun removeHomePage(page: Int) {
        if (homePages <= 1) return
        if (homePos.any { (k, v) -> k in favorites && v / PAGE_MUL == page }) return
        val shifted = HashMap<String, Int>()
        for ((k, v) in homePos) {
            val pg = v / PAGE_MUL
            when {
                pg == page -> Unit
                pg > page -> shifted[k] = v - PAGE_MUL
                else -> shifted[k] = v
            }
        }
        homePos = shifted
        homePages -= 1
        prefs.homePos = homePos
        prefs.homePages = homePages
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
    fun updateShowIcons(v: Boolean) { showIcons = v; prefs.showIcons = v }
    fun updateMonochrome(v: Boolean) { monochrome = v; prefs.monochrome = v }
    fun updateShowClock(v: Boolean) { showClock = v; prefs.showClock = v }
    fun toggleWidget(id: String, on: Boolean) {
        val l = widgets.filter { it != id } + if (on) listOf(id) else emptyList()
        widgets = l
        prefs.widgets = l
        // Guruhga qo'shilsa yoki o'chirilsa, erkin joylashuvi bekor bo'ladi
        if (id in placed) { placed = placed - id; prefs.placedWidgets = placed }
    }
    /** Vidjetni bosh sahifaga erkin joylaydi (aniq joyni bosh ekran o'zi topadi). */
    fun placeWidget(id: String) {
        val l = widgets.filter { it != id } + id
        widgets = l
        prefs.widgets = l
        placed = placed + (id to 900)
        prefs.placedWidgets = placed
    }
    fun updatePlaced(m: Map<String, Int>) {
        if (m == placed) return
        placed = m
        prefs.placedWidgets = m
    }
    fun swToggle() {
        val t = android.os.SystemClock.elapsedRealtime()
        if (swRunning) { swAccum += t - swStart; swRunning = false } else { swStart = t; swRunning = true }
    }
    fun swReset() { swRunning = false; swAccum = 0L }
    fun updateClockStyle(v: Int) { clockStyle = v; prefs.clockStyle = v }
    fun updateClock24(v: Boolean) { clock24 = v; prefs.clock24 = v }
    fun updateAutoKeyboard(v: Boolean) { autoKeyboard = v; prefs.autoKeyboard = v }
    fun updateBgMode(v: Int) { bgMode = v; prefs.bgMode = v }
    // ------------------------- suzuvchi pufakchalar -------------------------
    fun isBubble(pkg: String): Boolean = pkg in prefs.bubbles

    private fun bubbleIntent(action: String, pkg: String? = null): Intent {
        val ctx = getApplication<Application>()
        return Intent(ctx, BubbleService::class.java).setAction(action).apply {
            if (pkg != null) putExtra(BubbleService.EXTRA_PKG, pkg)
        }
    }

    fun toggleBubble(app: AppEntry) {
        val ctx = getApplication<Application>()
        if (isBubble(app.packageName)) {
            ContextCompat.startForegroundService(ctx, bubbleIntent(BubbleService.ACTION_REMOVE, app.packageName))
            return
        }
        if (!Settings.canDrawOverlays(ctx)) {
            Toast.makeText(ctx, "Avval \"Boshqa ilovalar ustida ko'rsatish\" ruxsatini bering", Toast.LENGTH_LONG).show()
            openOverlayPermission()
            return
        }
        if (prefs.bubbles.size >= BubbleService.MAX) {
            Toast.makeText(ctx, "Eng ko'pi bilan ${BubbleService.MAX} ta pufakcha", Toast.LENGTH_SHORT).show()
            return
        }
        ContextCompat.startForegroundService(ctx, bubbleIntent(BubbleService.ACTION_ADD, app.packageName))
    }

    fun closeAllBubbles() {
        if (prefs.bubbles.isEmpty()) return
        ContextCompat.startForegroundService(getApplication<Application>(), bubbleIntent(BubbleService.ACTION_CLEAR))
    }

    fun updateEdgeGesture(v: Boolean) { edgeGesture = v; prefs.edgeGesture = v }

    fun openAccessibilitySettings() = startSafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openOverlayPermission() = startSafe(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getApplication<Application>().packageName))
    )

    /** Sozlamalarni ochish: parol yoqilgan bo'lsa avval PIN / grafik chizma so'raladi. */
    fun openSettings() {
        if (lockSettings && hasCredential) requireAuth("Sozlamalar") { screen = Screen.SETTINGS }
        else screen = Screen.SETTINGS
    }

    fun updateLockSettings(on: Boolean) {
        if (on && !hasCredential) {
            notice = "Sozlamalarni himoyalash uchun avval PIN yoki grafik chizma o'rnating."
            screen = Screen.SECURITY
            return
        }
        lockSettings = on
        prefs.lockSettings = on
    }

    fun updateClockPos(v: Int) { clockPos = v; prefs.clockPos = v }
    fun updateDim(v: Float) { dim = v; prefs.dim = v }
    fun updateGridColumns(v: Int) { gridColumns = v; prefs.gridColumns = v }
    fun topApps(n: Int): List<AppEntry> =
        apps.filter { prefs.useCount(it.packageName) > 0 }
            .sortedByDescending { prefs.useCount(it.packageName) }
            .take(n)

    fun updateDrawerGrid(v: Boolean) { drawerGrid = v; prefs.drawerGrid = v }

    /** Ichki "Oy va ko'l" rasmini tizim fon rasmi (bosh + qulf ekrani) qilib o'rnatadi. */
    /** Ilova birinchi marta ochilganda "Oy va ko'l" fonini bosh va qulf ekraniga avtomatik o'rnatadi. */
    fun applyWallpaperOnFirstRun() {
        if (!prefs.wallpaperApplied) applyMoonWallpaper(silent = true)
    }

    fun applyMoonWallpaper(silent: Boolean = false) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = BitmapFactory.decodeResource(ctx.resources, R.drawable.bg_moon_lake)
                    val wm = WallpaperManager.getInstance(ctx)
                    wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                }.isSuccess
            }
            if (ok) { updateBgMode(1); prefs.wallpaperApplied = true }
            if (!silent || !ok) Toast.makeText(
                ctx,
                if (ok) "Fon rasmi o'rnatildi" else "Fon rasmini o'rnatib bo'lmadi",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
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
