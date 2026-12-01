package com.abbot.screenreader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val captureRequest = 501
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,48,32,32) }
        layout.addView(TextView(this).apply { text = "AB BOT\nScreen Reader Preview\n\nThis first build only reads visible text and displays WAIT. It does not generate trading signals."; textSize = 20f })
        layout.addView(Button(this).apply { text = "Allow floating window"; setOnClickListener { if (!Settings.canDrawOverlays(this@MainActivity)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) else showOverlay() } })
        layout.addView(Button(this).apply { text = "Start screen capture"; setOnClickListener { val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager; startActivityForResult(mpm.createScreenCaptureIntent(), captureRequest) } })
        setContentView(layout)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) { super.onActivityResult(requestCode,resultCode,data); if(requestCode==captureRequest && resultCode==RESULT_OK && data!=null) { if(Settings.canDrawOverlays(this)) showOverlay() } }
    private fun showOverlay() { if (!Settings.canDrawOverlays(this)) return; OverlayWindow.show(this) }
}
