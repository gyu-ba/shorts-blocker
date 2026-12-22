package com.gyuba.shortsblocker

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/** 하단 탭 위에 덮는 조각. 터치를 대신 받아서 아래 탭이 눌리지 않게 한다. */
class TabCover(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var shown: Pair<Rect, Int>? = null

    val isShown get() = view != null

    fun show(bounds: Rect, color: Int) {
        if (shown == bounds to color) return
        val params = params(bounds)
        val current = view
        if (current != null) {
            current.setBackgroundColor(color)
            windows.updateViewLayout(current, params)
        } else {
            val created = View(service).apply {
                setBackgroundColor(color)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setOnTouchListener { _, _ -> true }
            }
            windows.addView(created, params)
            view = created
        }
        shown = Rect(bounds) to color
    }

    fun hide() {
        view?.let(windows::removeViewImmediate)
        view = null
        shown = null
    }

    fun colorFor(pkg: String, mode: CoverColor): Int {
        val night = service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val dark = when (mode) {
            CoverColor.AUTO -> night == Configuration.UI_MODE_NIGHT_YES
            CoverColor.LIGHT -> false
            CoverColor.DARK -> true
        }
        return when {
            !dark -> 0xFFFFFFFF.toInt()
            pkg == ScreenIds.YOUTUBE -> 0xFF0F0F0F.toInt()
            else -> 0xFF0C1014.toInt()
        }
    }

    private fun params(bounds: Rect) = WindowManager.LayoutParams(
        bounds.width(),
        bounds.height(),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.OPAQUE,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        x = bounds.left
        y = bounds.top
        windowAnimations = 0
        if (Build.VERSION.SDK_INT >= 30) {
            // 화면 좌표를 그대로 쓰도록 상태 표시줄과 내비게이션 바 여백을 무시한다.
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}
