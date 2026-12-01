package com.abamitbala.abbot

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView

class OverlayWindow : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = TextView(this).apply {
            text = "AB BOT\nWAIT\n×"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(28, 20, 28, 20)
            setBackgroundColor(0xDD263238.toInt())
            gravity = Gravity.CENTER
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 180 }
        view.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0; var startY = 0; var downX = 0f; var downY = 0f
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { startX = params.x; startY = params.y; downX = event.rawX; downY = event.rawY; return true }
                    MotionEvent.ACTION_MOVE -> { params.x = startX + (event.rawX - downX).toInt(); params.y = startY + (event.rawY - downY).toInt(); wm.updateViewLayout(v, params); return true }
                    MotionEvent.ACTION_UP -> { if (event.rawX - downX < 8 && event.rawY - downY < 8) stopSelf(); return true }
                }
                return false
            }
        })
        wm.addView(view, params)
        panel = view
    }
    override fun onDestroy() { panel?.let { wm.removeView(it) }; panel = null; super.onDestroy() }
}
