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
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

/**
 * Suzuvchi ilova pufakchalari (bir vaqtda 15 tagacha, 5 tadan qatorlab).
 *
 * - Yig'ilgan holat: ekranda faqat BITTA "bosh" pufakcha turadi (ustida pufakchalar soni).
 * - Bosh pufakcha bosilsa, ilovalar VERTIKAL ustunda ochiladi (ekranga sig'masa, yonma-yon ustunlarga bo'linadi).
 *   Ustunning yuqorisida yig'ish uchun strelka (‹ / ›) bor.
 * - Qatordagi ilova bosilsa ochiladi (erkin oynalar yoqilgan telefonlarda kichik oynada),
 *   bosib turilsa pufakchalardan olib tashlanadi, qator o'zi surilsa joyi o'zgaradi.
 * - Bosh pufakcha qo'yib yuborilsa, eng yaqin ekran chetiga yopishadi va biroz vaqtdan keyin xiralashadi;
 *   tegilsa yana to'liq ko'rinadi.
 * - Bosh pufakcha pastdagi "✕" ga tashlansa hamma pufakchalar yopiladi.
 */
class BubbleService : Service() {

    companion object {
        const val ACTION_ADD = "com.darkwtheme.launcher.BUBBLE_ADD"
        const val ACTION_REMOVE = "com.darkwtheme.launcher.BUBBLE_REMOVE"
        const val ACTION_CLEAR = "com.darkwtheme.launcher.BUBBLE_CLEAR"
        const val EXTRA_PKG = "pkg"
        const val MAX = 15
        const val COLS = 5
        /** Pufakcha oynalari ekranda turganda true; xizmat o'ldirilsa avtomatik false bo'ladi. */
        @Volatile var alive = false
        private var lastCheck = 0L

        /** Pufakchalar bor-u, xizmat tizim tomonidan o'ldirilgan bo'lsa, uni qayta ishga tushiradi. */
        fun ensureRunning(ctx: android.content.Context) {
            if (alive) return
            val now = System.currentTimeMillis()
            if (now - lastCheck < 2500) return
            lastCheck = now
            runCatching {
                if (!Settings.canDrawOverlays(ctx)) return
                if (LauncherPrefs(ctx).bubbles.isEmpty()) return
                androidx.core.content.ContextCompat.startForegroundService(ctx, Intent(ctx, BubbleService::class.java))
            }
        }
        private const val BASE_DP = 56
        /** Chetga yopishgan pufakchaning xira holatdagi shaffofligi. */
        private const val DOCK_ALPHA = 0.4f
        private const val CHANNEL = "bubbles2"
        private const val NOTIF_ID = 41
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: LauncherPrefs

    // ---- yig'ilgan bosh pufakcha ----
    private var head: FrameLayout? = null
    private var headLp: WindowManager.LayoutParams? = null
    private var headBadge: TextView? = null
    private var headIcon: ImageView? = null
    private var headDocked = false
    private var headAnim: ValueAnimator? = null

    // ---- ochilgan vertikal ustun ----
    private var bar: FrameLayout? = null
    private var barLp: WindowManager.LayoutParams? = null
    private var barPkgs: List<String> = emptyList()
    private var expanded = false
    private var onRight = true
    private var lastY = -1

    // ---- "✕" nishoni ----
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
            NotificationChannel(CHANNEL, "Suzuvchi pufakchalar", NotificationManager.IMPORTANCE_LOW)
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

    private fun icon(pkg: String) = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()

    private fun circleBg(alpha: Int = 235) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.argb(alpha, 21, 21, 21))
        setStroke(dp(1), Color.argb(60, 255, 255, 255))
    }

    // ------------------------------------------------------------------
    //  Holatni ro'yxat bilan moslashtirish
    // ------------------------------------------------------------------
    private fun sync() {
        val want = prefs.bubbles.filter { icon(it) != null }
        if (want.isEmpty()) {
            removeAllViews()
            stopSelf()
            return
        }
        if (expanded) {
            if (want != barPkgs) rebuildBar()
        } else {
            ensureHead()
            updateHead()
        }
    }

    private fun removeBubble(pkg: String) {
        prefs.bubbles = prefs.bubbles - pkg
        if (prefs.bubbles.isEmpty()) {
            removeAllViews()
            stopSelf()
        } else {
            rebuildBar()
        }
    }

    private fun removeAllViews() {
        alive = false
        removeHead()
        removeBar()
        hideTrash()
        expanded = false
    }

    // ------------------------------------------------------------------
    //  YIG'ILGAN HOLAT: bitta bosh pufakcha
    // ------------------------------------------------------------------
    private fun ensureHead() {
        if (head != null) return
        val size = dp(BASE_DP)
        val root = FrameLayout(this)
        root.background = circleBg()
        root.elevation = dp(6).toFloat()

        val iv = ImageView(this).apply {
            val p = dp(10)
            setPadding(p, p, p, p)
        }
        root.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val badge = TextView(this).apply {
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
        }
        root.addView(
            badge,
            FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM or Gravity.END),
        )

        val (w, h) = screenSize()
        val startRight = onRight
        val lp = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (startRight) w - size else 0
            y = (if (lastY >= 0) lastY else dp(160)).coerceIn(0, h - size)
        }
        headIcon = iv
        headBadge = badge
        headLp = lp
        head = root
        headDocked = false
        attachHeadTouch(root, lp)
        if (runCatching { wm.addView(root, lp) }.isFailure) {
            head = null
            headLp = null
        } else {
            alive = true
            // Chetga yopishgan holat: biroz kichrayib, xiralashadi
            headDocked = true
            root.scaleX = 0.88f
            root.scaleY = 0.88f
            root.animate().alpha(DOCK_ALPHA).setStartDelay(900).setDuration(350).start()
        }
    }

    private fun updateHead() {
        val list = prefs.bubbles
        headIcon?.setImageDrawable(list.firstNotNullOfOrNull { icon(it) })
        headBadge?.text = list.size.toString()
    }

    private fun removeHead() {
        headAnim?.cancel()
        head?.let { runCatching { wm.removeView(it) } }
        head = null
        headLp = null
        headBadge = null
        headIcon = null
    }

    private fun attachHeadTouch(view: View, lp: WindowManager.LayoutParams) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val size = dp(BASE_DP)

        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y
                    moved = false
                    headAnim?.cancel()
                    view.animate().cancel()
                    view.alpha = 1f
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
                        lp.x = (startX + dx).toInt().coerceIn(0, w - size)
                        lp.y = (startY + dy).toInt().coerceIn(0, h - size)
                        headDocked = false
                        applyHeadVisual(view, lp)
                        runCatching { wm.updateViewLayout(view, lp) }
                        setTrashHot(overTrash(lp))
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val over = overTrash(lp) && e.actionMasked == MotionEvent.ACTION_UP
                        hideTrash()
                        if (over) {
                            prefs.bubbles = emptyList()
                            removeAllViews()
                            stopSelf()
                        } else {
                            settleHead(view, lp)
                        }
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        expand()
                    }
                }
            }
            true
        }
    }

    /** Sudralayotganda chekkaga yaqinlashgan sari kichrayadi (xiralashish qo'yib yuborilgandan keyin). */
    private fun applyHeadVisual(view: View, lp: WindowManager.LayoutParams) {
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        val d = minOf(lp.x, w - (lp.x + size))
        val far = dp(110)
        val near = dp(40)
        val s: Float
        val a: Float
        when {
            d >= far -> { s = 1f; a = 1f }
            d >= near -> {
                val t = (d - near).toFloat() / (far - near)
                s = 0.88f + 0.12f * t
                a = 1f
            }
            else -> { s = 0.88f; a = 1f }
        }
        view.scaleX = s
        view.scaleY = s
        view.alpha = a
    }

    /** Qo'yib yuborilganda eng yaqin ekran chetiga yopishadi va biroz turib xiralashadi. */
    private fun settleHead(view: View, lp: WindowManager.LayoutParams) {
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        val left = lp.x
        val right = w - (lp.x + size)
        lastY = lp.y
        onRight = left > right
        headDocked = true
        val target = if (left <= right) 0 else w - size
        animateHeadX(view, lp, target)
        view.animate().cancel()
        view.animate().scaleX(0.88f).scaleY(0.88f).alpha(DOCK_ALPHA)
            .setStartDelay(900).setDuration(350).start()
    }

    private fun animateHeadX(view: View, lp: WindowManager.LayoutParams, target: Int) {
        headAnim?.cancel()
        headAnim = ValueAnimator.ofInt(lp.x, target).apply {
            duration = 180
            addUpdateListener {
                lp.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(view, lp) }
            }
            start()
        }
    }

    // ------------------------------------------------------------------
    //  OCHILGAN HOLAT: vertikal ustun + yig'ish strelkasi
    // ------------------------------------------------------------------
    private fun expand() {
        val lp = headLp ?: return
        val (w, _) = screenSize()
        val size = dp(BASE_DP)
        onRight = (lp.x + size / 2) > w / 2
        lastY = lp.y
        removeHead()
        expanded = true
        buildBar()
    }

    private fun collapse() {
        barLp?.let { lastY = it.y }
        removeBar()
        expanded = false
        ensureHead()
        updateHead()
    }

    private fun rebuildBar() {
        barLp?.let { lastY = it.y }
        removeBar()
        buildBar()
    }

    private fun removeBar() {
        bar?.let { runCatching { wm.removeView(it) } }
        bar = null
        barLp = null
        barPkgs = emptyList()
    }

    private fun buildBar() {
        val pkgs = prefs.bubbles.filter { icon(it) != null }
        if (pkgs.isEmpty()) {
            removeAllViews()
            stopSelf()
            return
        }
        val (w, h) = screenSize()
        val gap = dp(6)
        val pad = dp(6)
        val margin = dp(6)
        val count = pkgs.size + 1 // + strelka tugmasi
        val item = dp(52)
        // VERTIKAL ustun: ekran balandligiga sig'masa, qo'shimcha ustunlarga o'tadi
        val availH = h - dp(96)
        val maxRows = ((availH - pad * 2 + gap) / (item + gap)).coerceAtLeast(1)
        val rows = minOf(count, maxRows)
        val cols = (count + rows - 1) / rows
        val barW = pad * 2 + item * cols + gap * (cols - 1)
        val barH = pad * 2 + item * rows + gap * (rows - 1)

        val row = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = minOf(barW / 2f, dp(30).toFloat())
                setColor(Color.argb(235, 21, 21, 21))
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
            elevation = dp(6).toFloat()
        }

        // Katak tartibi (ustunlab, yuqoridan pastga): strelka chekka tomondagi ustunning tepasida
        val arrowSlot = if (onRight) (cols - 1) * rows else 0
        val slotPkgs = ArrayList<String?>()
        var next = 0
        val arrow = makeArrow(onRight)
        for (i in 0 until count) {
            val v: View
            if (i == arrowSlot) {
                slotPkgs.add(null)
                v = arrow
            } else {
                val pkg = pkgs[next++]
                slotPkgs.add(pkg)
                v = makeItem(pkg)
            }
            val p = FrameLayout.LayoutParams(item, item, Gravity.TOP or Gravity.START)
            p.leftMargin = pad + (i / rows) * (item + gap)
            p.topMargin = pad + (i % rows) * (item + gap)
            row.addView(v, p)
        }

        val lp = WindowManager.LayoutParams(
            barW, barH, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (onRight) w - barW - margin else margin
            y = (if (lastY >= 0) lastY else dp(160)).coerceIn(0, h - barH)
        }

        bar = row
        barLp = lp
        barPkgs = pkgs
        attachBarTouch(row, lp, slotPkgs, arrow)
        if (runCatching { wm.addView(row, lp) }.isFailure) {
            bar = null
            barLp = null
            barPkgs = emptyList()
        } else {
            alive = true
        }
    }

    private fun makeItem(pkg: String): View {
        val root = FrameLayout(this)
        root.background = circleBg()
        val iv = ImageView(this).apply {
            setImageDrawable(icon(pkg))
            val p = dp(8)
            setPadding(p, p, p, p)
        }
        root.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun makeArrow(right: Boolean): View {
        val root = FrameLayout(this)
        root.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(255, 55, 55, 55))
            setStroke(dp(1), Color.argb(90, 255, 255, 255))
        }
        val tv = TextView(this).apply {
            text = if (right) "›" else "‹"
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        root.addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun attachBarTouch(row: FrameLayout, lp: WindowManager.LayoutParams, slotPkgs: List<String?>, arrow: View) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longFired = false
        var pressedPkg: String? = null
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val tol = dp(3)

        fun hit(x: Float, y: Float): View? {
            for (i in 0 until row.childCount) {
                val c = row.getChildAt(i)
                if (x >= c.left - tol && x <= c.right + tol && y >= c.top - tol && y <= c.bottom + tol) return c
            }
            return null
        }

        fun pkgOf(v: View?): String? {
            if (v == null || v === arrow) return null
            return slotPkgs.getOrNull(row.indexOfChild(v))
        }

        val longPress = Runnable {
            val p = pressedPkg ?: return@Runnable
            if (!moved) {
                longFired = true
                Toast.makeText(this, "Pufakcha olib tashlandi", Toast.LENGTH_SHORT).show()
                removeBubble(p)
            }
        }

        row.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y
                    moved = false
                    longFired = false
                    pressedPkg = pkgOf(hit(e.x, e.y))
                    if (pressedPkg != null) row.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong() + 200L)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && hypot(dx, dy) > slop) {
                        moved = true
                        row.removeCallbacks(longPress)
                    }
                    if (moved && !longFired) {
                        val (w, h) = screenSize()
                        lp.x = (startX + dx).toInt().coerceIn(0, (w - lp.width).coerceAtLeast(0))
                        lp.y = (startY + dy).toInt().coerceIn(0, (h - lp.height).coerceAtLeast(0))
                        runCatching { wm.updateViewLayout(row, lp) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    row.removeCallbacks(longPress)
                    if (moved) {
                        // Qator qaysi tomonga yaqin bo'lsa, strelka va yig'ilish tomoni shu bo'ladi
                        val (w, _) = screenSize()
                        val newRight = (lp.x + lp.width / 2) > w / 2
                        lastY = lp.y
                        if (newRight != onRight) {
                            onRight = newRight
                            rebuildBar()
                        }
                    } else if (!longFired) {
                        val v = hit(e.x, e.y)
                        when {
                            v == null -> Unit
                            v === arrow -> collapse()
                            else -> pkgOf(v)?.let { openApp(it) }
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> row.removeCallbacks(longPress)
            }
            true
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
    //  "✕" (hammasini yopish) nishoni — faqat bosh pufakcha uchun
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

    private fun overTrash(lp: WindowManager.LayoutParams): Boolean {
        val t = trashLp ?: return false
        val bs = dp(BASE_DP)
        val ts = dp(64)
        val bx = lp.x + bs / 2
        val by = lp.y + bs / 2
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
