
package com.abamitbala.abbot

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val SCREEN_CAPTURE_REQUEST = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "AB BOT\n\nপ্রাথমিক Floating Panel\nবর্তমান অবস্থা: WAIT"
            textSize = 22f
            gravity = Gravity.CENTER
        }
        layout.addView(title)

        val permission = Button(this).apply {
            text = "Overlay Permission"
        }
        layout.addView(permission)

        permission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val start = Button(this).apply {
            text = "Floating Panel চালু করো"
        }
        layout.addView(start)

        start.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, OverlayWindow::class.java))
            } else {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        val stop = Button(this).apply {
            text = "Floating Panel বন্ধ করো"
        }
        layout.addView(stop)

        stop.setOnClickListener {
            stopService(Intent(this, OverlayWindow::class.java))
        }

        val captureStart = Button(this).apply {
            text = "স্ক্রিন বিশ্লেষণ চালু করো"
        }
        layout.addView(captureStart)

        captureStart.setOnClickListener {
            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            startActivityForResult(
                manager.createScreenCaptureIntent(),
                SCREEN_CAPTURE_REQUEST
            )
        }

        val captureStop = Button(this).apply {
            text = "স্ক্রিন বিশ্লেষণ বন্ধ করো"
        }
        layout.addView(captureStop)

        captureStop.setOnClickListener {
            val intent = Intent(this, ScreenCaptureService::class.java)
            intent.action = ScreenCaptureService.ACTION_STOP
            startService(intent)
        }

        setContentView(layout)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == SCREEN_CAPTURE_REQUEST &&
            resultCode == RESULT_OK &&
            data != null
        ) {
            val intent = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(
                    ScreenCaptureService.EXTRA_RESULT_CODE,
                    resultCode
                )
                putExtra(
                    ScreenCaptureService.EXTRA_RESULT_DATA,
                    data
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }
}
