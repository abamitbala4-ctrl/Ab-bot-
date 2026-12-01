package com.abbot.screenreader

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

object OverlayWindow {
    private var view: TextView? = null
    fun show(context: Context) {
        if (view != null) return
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val v = TextView(context).apply { text = "AB BOT\nWAIT\nScreen reader preview"; textSize=16f; setTextColor(0xffffffff.toInt()); setBackgroundColor(0xff263238.toInt()); setPadding(24,18,24,18) }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START; x=40; y=160 }
        try { wm.addView(v,params); view=v } catch (_: Exception) {}
    }
}
