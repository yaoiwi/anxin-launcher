package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast

/**
 * v0.15.50：从 WeChatCallAccessibilityService 拆出的「无障碍悬浮步骤提示条」。
 * 行为与原实现完全一致：不拦触摸、不聚焦，创建失败回落 Toast；销毁时移除视图。
 */
internal class WxHintOverlay(
    private val context: Context,
    private val handler: Handler,
) {
    private var hintView: TextView? = null
    private var hintWm: WindowManager? = null
    private val hideHintRunnable = Runnable {
        try { hintView?.visibility = View.GONE } catch (_: Throwable) {}
    }

    /** 在微信/支付宝界面上方显示一条不拦触摸的状态提示；失败时回退到 Toast */
    fun show(text: String, durationMs: Long = 3_200L) {
        handler.removeCallbacks(hideHintRunnable)
        val tv = try {
            hintView ?: createHintView()?.also { hintView = it }
        } catch (_: Throwable) { null }
        if (tv == null) {
            try { Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show() } catch (_: Throwable) {}
            return
        }
        try {
            tv.text = text
            tv.visibility = View.VISIBLE
            handler.postDelayed(hideHintRunnable, durationMs)
        } catch (_: Throwable) {}
    }

    private fun createHintView(): TextView? {
        val wm = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return null
        val density = context.resources.displayMetrics.density
        val tv = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            maxLines = 3
            setPadding((18 * density).toInt(), (10 * density).toInt(), (18 * density).toInt(), (10 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 22 * density
                setColor(0xE62B333A.toInt())
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (52 * density).toInt()
        }
        return try {
            wm.addView(tv, params)
            hintWm = wm
            tv
        } catch (_: Throwable) {
            null
        }
    }

    /** 服务销毁时移除悬浮视图并清掉延时隐藏任务 */
    fun destroy() {
        handler.removeCallbacks(hideHintRunnable)
        try {
            hintView?.let { v -> hintWm?.removeView(v) }
        } catch (_: Throwable) {}
        hintView = null
        hintWm = null
    }
}
