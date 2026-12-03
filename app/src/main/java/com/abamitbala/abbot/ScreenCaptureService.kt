
package com.abamitbala.abbot

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder

object ScreenFrameStore {

    private var storedBitmap: Bitmap? = null

    @Volatile
    var lastFrameTime: Long = 0L
        private set

    @Synchronized
    fun update(bitmap: Bitmap) {
        val oldBitmap = storedBitmap
        storedBitmap = bitmap
        lastFrameTime = System.currentTimeMillis()

        if (oldBitmap != null && !oldBitmap.isRecycled) {
            oldBitmap.recycle()
        }
    }

    @Synchronized
    fun getCopy(): Bitmap? {
        val bitmap = storedBitmap ?: return null

        if (bitmap.isRecycled) return null

        return try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            null
        }
    }

    @Synchronized
    fun clear() {
        storedBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }

        storedBitmap = null
        lastFrameTime = 0L
    }
}

class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_START = "AB_BOT_START_CAPTURE"
        const val ACTION_STOP = "AB_BOT_STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val CHANNEL_ID = "ab_bot_capture"
        private const val NOTIFICATION_ID = 1001
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_STOP -> {
                stopCapture()
                return START_NOT_STICKY
            }

            ACTION_START -> {

                if (mediaProjection != null) {
                    return START_NOT_STICKY
                }

                startForegroundNotification()

                val resultCode = intent.getIntExtra(
                    EXTRA_RESULT_CODE,
                    0
                )

                val resultData: Intent? =
                    if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(
                            EXTRA_RESULT_DATA,
                            Intent::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(EXTRA_RESULT_DATA)
                    }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    stopCapture()
                    return START_NOT_STICKY
                }

                try {
                    startScreenCapture(resultCode, resultData)
                } catch (e: Exception) {
                    android.util.Log.e(
                        "AB_BOT",
                        "Capture start failed",
                        e
                    )
                    stopCapture()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startScreenCapture(
        resultCode: Int,
        resultData: Intent
    ) {

        val manager = getSystemService(
            MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        val projection = manager.getMediaProjection(
            resultCode,
            resultData
        ) ?: throw IllegalStateException("Projection unavailable")

        mediaProjection = projection

        projection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    mediaProjection = null
                    releaseCaptureResources()
                    stopForeground(true)
                    stopSelf()
                }
            },
            Handler(mainLooper)
        )

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        if (width <= 0 || height <= 0) {
            throw IllegalStateException("Invalid screen size")
        }

        handlerThread = HandlerThread(
            "ABBotScreenCapture"
        ).apply {
            start()
        }

        captureHandler = Handler(handlerThread!!.looper)

        imageReader = ImageReader.newInstance(
            width,
            height,
            android.graphics.PixelFormat.RGBA_8888,
            2
        )

        imageReader?.setOnImageAvailableListener(
            { reader ->
                processScreenFrame(reader)
            },
            captureHandler
        )

        virtualDisplay = projection.createVirtualDisplay(
            "AB_BOT_SCREEN",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            captureHandler
        )
    }

    private fun processScreenFrame(reader: ImageReader) {

        var image: Image? = null
        var fullBitmap: Bitmap? = null
        var croppedBitmap: Bitmap? = null

        try {

            image = reader.acquireLatestImage() ?: return

            val plane = image.planes[0]
            val buffer = plane.buffer

            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            val width = image.width
            val height = image.height

            val rowPadding =
                rowStride - pixelStride * width

            val paddedWidth =
                width + rowPadding / pixelStride

            fullBitmap = Bitmap.createBitmap(
                paddedWidth,
                height,
                Bitmap.Config.ARGB_8888
            )

            buffer.rewind()
            fullBitmap.copyPixelsFromBuffer(buffer)

            croppedBitmap = Bitmap.createBitmap(
                fullBitmap,
                0,
                0,
                width,
                height
            )

            fullBitmap.recycle()
            fullBitmap = null

            // শুধু সর্বশেষ স্ক্রিন ছবি সংরক্ষণ করবে।
            // এখানে কোনো স্বয়ংক্রিয় বিশ্লেষণ হবে না।
            ScreenFrameStore.update(croppedBitmap)
            croppedBitmap = null

        } catch (e: Exception) {

            android.util.Log.e(
                "AB_BOT",
                "Frame storage failed",
                e
            )

        } finally {

            if (croppedBitmap != null &&
                !croppedBitmap.isRecycled
            ) {
                croppedBitmap.recycle()
            }

            if (fullBitmap != null &&
                !fullBitmap.isRecycled
            ) {
                fullBitmap.recycle()
            }

            image?.close()
        }
    }

    private fun startForegroundNotification() {

        val manager = getSystemService(
            NotificationManager::class.java
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "AB BOT Screen Capture",
                NotificationManager.IMPORTANCE_LOW
            )

            manager.createNotificationChannel(channel)
        }

        val notification =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

                Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("AB BOT")
                    .setContentText("Screen capture is active")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .build()

            } else {

                @Suppress("DEPRECATION")
                Notification.Builder(this)
                    .setContentTitle("AB BOT")
                    .setContentText("Screen capture is active")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .build()
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )

        } else {

            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun releaseCaptureResources() {

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null

        handlerThread?.quitSafely()
        handlerThread = null
        captureHandler = null

        ScreenFrameStore.clear()
    }

    private fun stopCapture() {

        val projection = mediaProjection
        mediaProjection = null

        releaseCaptureResources()

        projection?.stop()

        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {

        val projection = mediaProjection
        mediaProjection = null

        releaseCaptureResources()

        projection?.stop()

        super.onDestroy()
    }
}
