
package com.abamitbala.abbot

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayWindow : Service() {

    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null

    private lateinit var signalView: TextView
    private lateinit var marketView: TextView
    private lateinit var priceView: TextView
    private lateinit var confidenceView: TextView
    private lateinit var timeView: TextView
    private lateinit var reasonView: TextView

    private val handler = Handler(Looper.getMainLooper())

    private val updateTask = object : Runnable {
        override fun run() {
            updatePanel()
            handler.postDelayed(this, 1000)
        }
    }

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
            text = "AB BOT                 ×"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }

        signalView = createTextView("WAIT", 24f)
        marketView = createTextView("Market: UNKNOWN", 14f)
        priceView = createTextView("Price: --", 14f)
        confidenceView = createTextView("Confidence: --", 14f)
        timeView = createTextView("Updated: --", 12f)
        reasonView = createTextView("Waiting for analysis", 12f)

        container.addView(header)
        container.addView(signalView)
        container.addView(marketView)
        container.addView(priceView)
        container.addView(confidenceView)
        container.addView(timeView)
        container.addView(reasonView)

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

        container.setOnTouchListener(
            object : android.view.View.OnTouchListener {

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

                        MotionEvent.ACTION_UP -> {
                            return true
                        }
                    }

                    return false
                }
            }
        )

        wm.addView(container, params)
        panel = container

        handler.post(updateTask)
    }

    private fun createTextView(
        value: String,
        size: Float
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 6, 8, 6)
        }
    }

    private fun updatePanel() {
        val result = AnalysisController.latestResult

        if (result == null) {
            signalView.text = "WAIT"
            marketView.text = "Market: UNKNOWN"
            priceView.text = "Price: --"
            confidenceView.text = "Confidence: --"
            timeView.text = "Updated: --"
            reasonView.text = "Waiting for analysis"
            signalView.setTextColor(0xFFFFD54F.toInt())
            return
        }

        signalView.text = result.signal.name

        signalView.setTextColor(
            when (result.signal) {
                TradeSignal.BUY -> 0xFF69F0AE.toInt()
                TradeSignal.SELL -> 0xFFFF5252.toInt()
                TradeSignal.WAIT -> 0xFFFFD54F.toInt()
            }
        )

        marketView.text = "Market: ${result.market}"

        priceView.text = result.price?.let {
            "Price: $it"
        } ?: "Price: --"

        confidenceView.text =
            "Confidence: ${result.confidence}%"

        val time = SimpleDateFormat(
            "HH:mm:ss",
            Locale.getDefault()
        ).format(Date(result.updatedAt))

        timeView.text = "Updated: $time"
        reasonView.text = result.reason
    }

    override fun onDestroy() {
        handler.removeCallbacks(updateTask)

        panel?.let {
            if (it.isAttachedToWindow) {
                wm.removeView(it)
            }
        }

        panel = null
        super.onDestroy()
    }
}

