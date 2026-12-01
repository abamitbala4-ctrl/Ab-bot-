package com.abamitbala.abbot

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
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
        val permission = Button(this).apply { text = "Overlay Permission" }
        layout.addView(permission)
        permission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        val start = Button(this).apply { text = "Floating Panel চালু করো" }
        layout.addView(start)
        start.setOnClickListener {
            if (Settings.canDrawOverlays(this)) startService(Intent(this, OverlayWindow::class.java))
            else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        val stop = Button(this).apply { text = "Floating Panel বন্ধ করো" }
        layout.addView(stop)
        stop.setOnClickListener { stopService(Intent(this, OverlayWindow::class.java)) }
        setContentView(layout)
    }
}
