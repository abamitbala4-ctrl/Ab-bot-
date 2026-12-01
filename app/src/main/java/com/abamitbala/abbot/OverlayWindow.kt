
package com.abamitbala.abbot

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class OverlayWindow : Service() {

    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 12, 18, 12)
            setBackgroundColor(0xEE263238.toInt())
        }

        val header = TextView(this).apply {
            text = "AB BOT          ×"
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }

        val signal = TextView(this).apply {
            text = "WAIT"
            textSize = 22f
            setTextColor(0xFFFFD54F.toInt())
            gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
        }

        container.addView(header)
        container.addView(signal)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }

        header.setOnClickListener {
            stopSelf()
        }

        container.setOnTouchListener(object :
            android.view.View.OnTouchListener {

            var startX = 0
            var startY = 0
            var downX = 0f
            var downY = 0f

            override fun onTouch(
                view: android.view.View,
                event: MotionEvent
            ): Boolean {

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        downX = event.rawX
                        downY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX +
                            (event.rawX - downX).toInt()

                        params.y = startY +
                            (event.rawY - downY).toInt()

                        wm.updateViewLayout(view, params)
                        return true
                    }
                }

                return false
            }
        })

        wm.addView(container, params)
        panel = container
    }

    override fun onDestroy() {
        panel?.let {
            if (it.isAttachedToWindow) {
                wm.removeView(it)
            }
        }

        panel = null
        super.onDestroy()
    }
}
