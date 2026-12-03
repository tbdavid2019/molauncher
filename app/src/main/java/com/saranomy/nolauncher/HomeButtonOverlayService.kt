package com.saranomy.nolauncher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Places a transparent clickable overlay directly over the top-left StatusBar Home icon
 * on BooksPad so tapping it returns to the default Launcher (NoLauncher) instead of
 * launching the hardcoded Books.com.tw app.
 */
class HomeButtonOverlayService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        attachOverlay()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        detachOverlay()
        attachOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed; interception is handled directly by the transparent overlay view.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        super.onDestroy()
        detachOverlay()
    }

    private fun attachOverlay() {
        val wm = windowManager ?: return
        if (overlayView != null) return

        val density = resources.displayMetrics.density
        val statusBarHeight = getStatusBarHeightPx().coerceAtLeast((38f * density).toInt())
        // BooksPad top-left Home icon sits at x≈0..136px (72dp @ 300dpi), Back icon starts at ~165px
        val overlayWidth = (72f * density).toInt().coerceAtMost(140)

        val view = View(this).apply {
            isClickable = true
            isFocusable = false
            contentDescription = "Launcher Home"
            setOnClickListener {
                launchHome()
            }
        }

        val params = WindowManager.LayoutParams(
            overlayWidth,
            statusBarHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            wm.addView(view, params)
            overlayView = view
        } catch (_: Exception) {
        }
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        overlayView = null
    }

    private fun getStatusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 72
    }

    private fun launchHome() {
        val performed = performGlobalAction(GLOBAL_ACTION_HOME)
        if (!performed) {
            try {
                val intent = Intent(this, NoLauncher::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }
}
