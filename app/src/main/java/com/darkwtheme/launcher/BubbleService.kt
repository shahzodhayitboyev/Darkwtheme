package com.darkwtheme.launcher

import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

/**
 * Suzuvchi ilova pufakchalari (bir vaqtda 5 tagacha).
 * - Chekkaga tortilsa kichrayadi.
 * - Yanada chekkaga tortilsa ekran chetiga yopishib, kichik va xira bo'lib qoladi.
 * - Bosilsa ilova ochiladi (erkin oynalar yoqilgan telefonlarda kichik oynada).
 * - Pastdagi "✕" ga tashlansa yopiladi.
 */
class BubbleService : Service() {

    companion object {
        const val ACTION_ADD = "com.darkwtheme.launcher.BUBBLE_ADD"
        const val ACTION_REMOVE = "com.darkwtheme.launcher.BUBBLE_REMOVE"
        const val ACTION_CLEAR = "com.darkwtheme.launcher.BUBBLE_CLEAR"
        const val EXTRA_PKG = "pkg"
        const val MAX = 5
        private const val BASE_DP = 56
        private const val CHANNEL = "bubbles"
        private const val NOTIF_ID = 41
    }

    private class Bubble(val pkg: String, val view: FrameLayout, val lp: WindowManager.LayoutParams) {
        var docked = false
        var anim: ValueAnimator? = null
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: LauncherPrefs
    private val bubbles = LinkedHashMap<String, Bubble>()

    private var trash: FrameLayout? = null
    private var trashLp: WindowManager.LayoutParams? = null
    private var trashHot = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = LauncherPrefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        val pkg = intent?.getStringExtra(EXTRA_PKG)
        when (intent?.action) {
            ACTION_ADD -> if (pkg != null) {
                val list = prefs.bubbles
                if (pkg !in list) {
                    if (list.size >= MAX) {
                        Toast.makeText(this, "Eng ko'pi bilan $MAX ta pufakcha", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.bubbles = list + pkg
                    }
                }
            }
            ACTION_REMOVE -> if (pkg != null) prefs.bubbles = prefs.bubbles - pkg
            ACTION_CLEAR -> prefs.bubbles = emptyList()
        }
        if (!Settings.canDrawOverlays(this) || prefs.bubbles.isEmpty()) {
            removeAllViews()
            stopSelf()
            return START_NOT_STICKY
        }
        sync()
        return START_STICKY
    }

    override fun onDestroy() {
        removeAllViews()
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Suzuvchi pufakchalar", NotificationManager.IMPORTANCE_MIN)
        )
        val clear = PendingIntent.getService(
            this, 0,
            Intent(this, BubbleService::class.java).setAction(ACTION_CLEAR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Suzuvchi pufakchalar yoqilgan")
            .setContentText("Hammasini yopish uchun bosing")
            .setContentIntent(clear)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun screenSize(): Pair<Int, Int> =
        resources.displayMetrics.let { it.widthPixels to it.heightPixels }

    private fun overlayType() = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun sync() {
        val want = prefs.bubbles
        bubbles.keys.filter { it !in want }.forEach { dropView(it) }
        want.forEach { if (it !in bubbles) addBubbleView(it) }
    }

    private fun dropView(pkg: String) {
        bubbles.remove(pkg)?.let { b ->
            b.anim?.cancel()
            runCatching { wm.removeView(b.view) }
        }
    }

    private fun removeBubble(pkg: String) {
        prefs.bubbles = prefs.bubbles - pkg
        dropView(pkg)
        if (bubbles.isEmpty()) stopSelf()
    }

    private fun removeAllViews() {
        bubbles.keys.toList().forEach { dropView(it) }
        hideTrash()
    }

    // ------------------------------------------------------------------
    private fun addBubbleView(pkg: String) {
        val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return
        val size = dp(BASE_DP)

        val root = FrameLayout(this)
        root.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(235, 21, 21, 21))
            setStroke(dp(1), Color.argb(60, 255, 255, 255))
        }
        root.elevation = dp(6).toFloat()
        val iv = ImageView(this).apply {
            setImageDrawable(icon)
            val p = dp(10)
            setPadding(p, p, p, p)
        }
        root.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val (w, h) = screenSize()
        val lp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = w - size - dp(8)
            y = (dp(140) + bubbles.size * (size + dp(12))).coerceAtMost(h - size - dp(80))
        }
        val b = Bubble(pkg, root, lp)
        attachTouch(b)
        if (runCatching { wm.addView(root, lp) }.isSuccess) bubbles[pkg] = b
    }

    private fun attachTouch(b: Bubble) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val size = dp(BASE_DP)

        b.view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = b.lp.x; startY = b.lp.y
                    moved = false
                    b.anim?.cancel()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && hypot(dx, dy) > slop) {
                        moved = true
                        showTrash()
                    }
                    if (moved) {
                        val (w, h) = screenSize()
                        b.lp.x = (startX + dx).toInt().coerceIn(-dp(30), w - size + dp(30))
                        b.lp.y = (startY + dy).toInt().coerceIn(0, h - size)
                        b.docked = false
                        applyVisual(b)
                        runCatching { wm.updateViewLayout(b.view, b.lp) }
                        setTrashHot(overTrash(b))
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val over = overTrash(b) && e.actionMasked == MotionEvent.ACTION_UP
                        hideTrash()
                        if (over) removeBubble(b.pkg) else settle(b)
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        openApp(b.pkg)
                        if (b.docked) undock(b)
                    }
                }
            }
            true
        }
    }

    /** Chekkaga yaqinlashgan sari kichrayadi va xiralashadi. */
    private fun applyVisual(b: Bubble) {
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        val d = minOf(b.lp.x, w - (b.lp.x + size))
        val far = dp(110)
        val near = dp(40)
        val (s, a) = when {
            d >= far -> 1f to 1f
            d >= near -> {
                val t = (d - near).toFloat() / (far - near)
                (0.75f + 0.25f * t) to (0.9f + 0.1f * t)
            }
            else -> 0.5f to 0.5f
        }
        b.view.scaleX = s
        b.view.scaleY = s
        b.view.alpha = a
    }

    /** Qo'yib yuborilganda: juda chekkada bo'lsa ekran chetiga yopishadi. */
    private fun settle(b: Bubble) {
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        val left = b.lp.x
        val right = w - (b.lp.x + size)
        if (minOf(left, right) < dp(40)) {
            b.docked = true
            val target = if (left <= right) -dp(20) else w - size + dp(20)
            animateX(b, target)
            b.view.animate().scaleX(0.5f).scaleY(0.5f).alpha(0.5f).setDuration(180).start()
        } else {
            b.docked = false
            applyVisual(b)
        }
    }

    private fun undock(b: Bubble) {
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        val target = if (b.lp.x < w / 2) dp(8) else w - size - dp(8)
        b.docked = false
        animateX(b, target)
        b.view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start()
    }

    private fun animateX(b: Bubble, target: Int) {
        b.anim?.cancel()
        b.anim = ValueAnimator.ofInt(b.lp.x, target).apply {
            duration = 180
            addUpdateListener {
                b.lp.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(b.view, b.lp) }
            }
            start()
        }
    }

    private fun openApp(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val (w, h) = screenSize()
        val opts = ActivityOptions.makeBasic()
        // Erkin oynalar yoqilgan telefonlarda kichik oynada ochiladi, boshqalarda e'tiborga olinmaydi
        runCatching { opts.setLaunchBounds(Rect(w * 8 / 100, h * 12 / 100, w * 92 / 100, h * 85 / 100)) }
        runCatching { startActivity(intent, opts.toBundle()) }
    }

    // ------------------------------------------------------------------
    //  "✕" (olib tashlash) nishoni
    // ------------------------------------------------------------------
    private fun showTrash() {
        if (trash != null) return
        val size = dp(64)
        val (w, h) = screenSize()
        val v = FrameLayout(this)
        v.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(220, 50, 50, 50))
            setStroke(dp(1), Color.argb(90, 255, 255, 255))
        }
        v.addView(
            TextView(this).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 22f
                gravity = Gravity.CENTER
            },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        val lp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (w - size) / 2
            y = h - size - dp(70)
        }
        if (runCatching { wm.addView(v, lp) }.isSuccess) {
            trash = v
            trashLp = lp
            trashHot = false
        }
    }

    private fun hideTrash() {
        trash?.let { runCatching { wm.removeView(it) } }
        trash = null
        trashLp = null
        trashHot = false
    }

    private fun overTrash(b: Bubble): Boolean {
        val t = trashLp ?: return false
        val bs = dp(BASE_DP)
        val ts = dp(64)
        val bx = b.lp.x + bs / 2
        val by = b.lp.y + bs / 2
        val tx = t.x + ts / 2
        val ty = t.y + ts / 2
        return hypot((bx - tx).toFloat(), (by - ty).toFloat()) < dp(80)
    }

    private fun setTrashHot(hot: Boolean) {
        if (hot == trashHot) return
        trashHot = hot
        val s = if (hot) 1.3f else 1f
        trash?.animate()?.scaleX(s)?.scaleY(s)?.setDuration(100)?.start()
    }
}
