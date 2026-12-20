package com.darkwtheme.launcher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Boshqa ilova ichida turganda ekran pastidagi kichik chiziqchadan ushlab, ekranning chap yoki
 * o'ng chetiga olib borib qo'yib yuborilsa, shu ilova suzuvchi pufakchaga aylanadi.
 *
 * Qaysi ilova ochiqligini bilish va boshqa ilovalar ustida chiziqcha ko'rsatish uchun
 * "Maxsus imkoniyatlar" (Accessibility) xizmati kerak. U faqat ochilgan oyna nomini o'qiydi.
 */
class EdgeGestureService : AccessibilityService() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: LauncherPrefs

    private var current: String? = null
    private var strip: FrameLayout? = null
    private var drag: FrameLayout? = null
    private var dragIcon: ImageView? = null
    private var barLeft: View? = null
    private var barRight: View? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = LauncherPrefs(this)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        hideDrag()
        hideStrip()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideDrag()
        hideStrip()
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Pufakchalar tizim tomonidan o'chirib yuborilgan bo'lsa, qayta tiklaymiz
        BubbleService.ensureRunning(this)
        val pkg = e.packageName?.toString() ?: return
        val cls = e.className?.toString() ?: return

        if (pkg == packageName) { // o'zimizning launcher: chiziqcha kerak emas
            current = null
            hideStrip()
            return
        }
        if (pkg == "com.android.systemui") return
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
        if (pkg == ime) return
        // Toast, dialog kabi oynalarni emas, faqat haqiqiy ilova ekranlarini hisobga olamiz
        val isActivity = runCatching { packageManager.getActivityInfo(ComponentName(pkg, cls), 0) }.isSuccess
        if (!isActivity) return
        if (packageManager.getLaunchIntentForPackage(pkg) == null) {
            current = null
            hideStrip()
            return
        }
        current = pkg
        if (prefs.edgeGesture) showStrip() else hideStrip()
    }

    // ------------------------------------------------------------------
    //  Pastdagi ushlash chizig'i
    // ------------------------------------------------------------------
    private fun showStrip() {
        if (strip != null) return
        val root = FrameLayout(this)
        val pill = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(Color.argb(110, 255, 255, 255))
            }
        }
        root.addView(pill, FrameLayout.LayoutParams(dp(56), dp(4), Gravity.CENTER))

        val lp = WindowManager.LayoutParams(
            dp(150), dp(30),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(22) // tizimning pastki ishora zonasidan yuqoriroqda
        }

        root.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (current == null) return@setOnTouchListener false
                    showDrag()
                    moveDrag(ev.rawX, ev.rawY)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    moveDrag(ev.rawX, ev.rawY)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val atEdge = nearEdge(ev.rawX) != 0
                    hideDrag()
                    if (atEdge) commit()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    hideDrag()
                    true
                }
                else -> true
            }
        }

        if (runCatching { wm.addView(root, lp) }.isSuccess) strip = root
    }

    private fun hideStrip() {
        strip?.let { runCatching { wm.removeView(it) } }
        strip = null
    }

    // ------------------------------------------------------------------
    //  Sudrash paytidagi ko'rinish: chetlardagi chiziqlar + ilova ikonkasi
    // ------------------------------------------------------------------
    private fun nearEdge(x: Float): Int {
        val w = resources.displayMetrics.widthPixels
        return when {
            x < dp(72) -> -1
            x > w - dp(72) -> 1
            else -> 0
        }
    }

    private fun showDrag() {
        if (drag != null) return
        val pkg = current ?: return
        val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return
        val root = FrameLayout(this)

        fun bar(gravity: Int): View = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(Color.WHITE)
            }
            alpha = 0.25f
        }.also { root.addView(it, FrameLayout.LayoutParams(dp(8), dp(220), gravity or Gravity.CENTER_VERTICAL)) }

        barLeft = bar(Gravity.START)
        barRight = bar(Gravity.END)

        val size = dp(64)
        val iv = ImageView(this).apply {
            setImageDrawable(icon)
            val p = dp(12)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(235, 21, 21, 21))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
            elevation = dp(8).toFloat()
        }
        root.addView(iv, FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.START))
        dragIcon = iv

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        if (runCatching { wm.addView(root, lp) }.isSuccess) drag = root else dragIcon = null
    }

    private fun moveDrag(x: Float, y: Float) {
        val iv = dragIcon ?: return
        val half = dp(64) / 2f
        iv.x = x - half
        iv.y = y - half
        val edge = nearEdge(x)
        val s = if (edge != 0) 0.75f else 1f
        iv.scaleX = s
        iv.scaleY = s
        barLeft?.alpha = if (edge < 0) 0.9f else 0.25f
        barRight?.alpha = if (edge > 0) 0.9f else 0.25f
    }

    private fun hideDrag() {
        drag?.let { runCatching { wm.removeView(it) } }
        drag = null
        dragIcon = null
        barLeft = null
        barRight = null
    }

    // ------------------------------------------------------------------
    private fun commit() {
        val pkg = current ?: return
        val list = prefs.bubbles
        if (pkg !in list && list.size >= BubbleService.MAX) {
            Toast.makeText(this, "Eng ko'pi bilan ${BubbleService.MAX} ta pufakcha", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Avval \"Boshqa ilovalar ustida ko'rsatish\" ruxsatini bering", Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        ContextCompat.startForegroundService(
            this,
            Intent(this, BubbleService::class.java)
                .setAction(BubbleService.ACTION_ADD)
                .putExtra(BubbleService.EXTRA_PKG, pkg),
        )
        // Ilova pufakchaga aylandi: bosh ekranga qaytamiz
        performGlobalAction(GLOBAL_ACTION_HOME)
    }
}
