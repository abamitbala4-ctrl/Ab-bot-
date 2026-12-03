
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
import android.widget.Button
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
    private lateinit var analyzeButton: Button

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

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val header = createTextView("AB BOT", 18f)
        val close = createTextView("×", 22f)

        headerRow.addView(
            header,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        headerRow.addView(close)

        close.setOnClickListener {
            stopSelf()
        }

        signalView = createTextView("WAIT", 25f)
        marketView = createTextView("Market: UNKNOWN", 14f)
        priceView = createTextView("Price: --", 14f)
        confidenceView = createTextView("Confidence: --", 14f)
        timeView = createTextView("Updated: --", 12f)
        reasonView = createTextView("বিশ্লেষণের অপেক্ষায়", 12f)

        analyzeButton = Button(this).apply {
            text = "ANALYZE"
            textSize = 16f
            isAllCaps = true
        }

        analyzeButton.setOnClickListener {
            startManualAnalysis()
        }

        container.addView(headerRow)
        container.addView(signalView)
        container.addView(marketView)
        container.addView(priceView)
        container.addView(confidenceView)
        container.addView(timeView)
        container.addView(reasonView)
        container.addView(analyzeButton)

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

        header.setOnTouchListener(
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

                            wm.updateViewLayout(container, params)
                            return true
                        }

                        MotionEvent.ACTION_UP -> return true
                    }
                    return false
                }
            }
        )

        wm.addView(container, params)
        panel = container

        handler.post(updateTask)
    }

    private fun startManualAnalysis() {

        val bitmap = ScreenFrameStore.latestBitmap

        if (bitmap == null || bitmap.isRecycled) {
            reasonView.text = "স্ক্রিন ক্যাপচার চালু নেই"
            return
        }

        if (AnalysisController.isAnalyzing) {
            reasonView.text = "বিশ্লেষণ চলছে..."
            return
        }

        analyzeButton.isEnabled = false
        analyzeButton.text = "ANALYZING..."
        reasonView.text = "চার্ট বিশ্লেষণ করা হচ্ছে..."

        AnalysisController.analyze(bitmap) {
            analyzeButton.isEnabled = true
            analyzeButton.text = "ANALYZE"
            updatePanel()
        }

        handler.postDelayed({
            if (AnalysisController.isAnalyzing) {
                analyzeButton.isEnabled = true
                analyzeButton.text = "ANALYZE"
            }
        }, 3000)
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
        val result = AnalysisController.latestResult ?: return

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

        timeView.text = "Updated: " +
            SimpleDateFormat(
                "HH:mm:ss",
                Locale.getDefault()
            ).format(Date(result.updatedAt))

        reasonView.text =
            "${result.reason} | Candles: ${result.candleCount}"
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
