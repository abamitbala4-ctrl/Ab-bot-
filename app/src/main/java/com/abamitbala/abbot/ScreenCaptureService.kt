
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
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder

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
    private var lastOcrTime = 0L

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
                    EXTRA_RESULT_CODE, 0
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

                if (resultCode != Activity.RESULT_OK ||
                    resultData == null
                ) {
                    stopCapture()
                    return START_NOT_STICKY
                }

                try {
                    startScreenCapture(resultCode, resultData)
                } catch (e: Exception) {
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

        handlerThread = HandlerThread(
            "ABBotCapture"
        ).apply { start() }

        captureHandler = Handler(handlerThread!!.looper)

        imageReader = ImageReader.newInstance(
            width,
            height,
            android.graphics.PixelFormat.RGBA_8888,
            2
        )

        imageReader?.setOnImageAvailableListener(
            { reader -> processScreenFrame(reader) },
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
        val image = try {
            reader.acquireLatestImage()
        } catch (e: Exception) {
            null
        } ?: return

        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            val width = image.width
            val height = image.height
            val paddedWidth =
                width + (rowStride - pixelStride * width) / pixelStride

            val fullBitmap = Bitmap.createBitmap(
                paddedWidth,
                height,
                Bitmap.Config.ARGB_8888
            )

            buffer.rewind()
            fullBitmap.copyPixelsFromBuffer(buffer)

            val croppedBitmap = Bitmap.createBitmap(
                fullBitmap,
                0,
                0,
                width,
                height
            )

            if (croppedBitmap !== fullBitmap) {
                fullBitmap.recycle()
            }

            val oldBitmap = ScreenFrameStore.latestBitmap
            ScreenFrameStore.latestBitmap = croppedBitmap
            ScreenFrameStore.lastFrameTime =
                System.currentTimeMillis()

            if (oldBitmap != null &&
                oldBitmap !== croppedBitmap &&
                !oldBitmap.isRecycled
            ) {
                oldBitmap.recycle()
            }

            runOcr(croppedBitmap)

        } catch (e: Exception) {
            // Wait for the next screen frame.
        } finally {
            image.close()
        }
    }

    private fun runOcr(bitmap: Bitmap) {
        val now = System.currentTimeMillis()

        if (now - lastOcrTime < 1000 ||
            ScreenTextRecognizer.isProcessing
        ) {
            return
        }

        lastOcrTime = now

        val ocrBitmap = try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            null
        } ?: return

        try {
            ScreenTextRecognizer.analyze(
                ocrBitmap,
                onSuccess = { text ->
                    android.util.Log.d(
                        "AB_BOT_OCR",
                        text
                    )
                    if (!ocrBitmap.isRecycled) {
                        ocrBitmap.recycle()
                    }
                },
                onError = {
                    if (!ocrBitmap.isRecycled) {
                        ocrBitmap.recycle()
                    }
                }
            )
        } catch (e: Exception) {
            if (!ocrBitmap.isRecycled) {
                ocrBitmap.recycle()
            }
        }
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(
            NotificationManager::class.java
        )

        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "AB BOT Screen Capture",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }

        val notification =
            if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }.setContentTitle("AB BOT")
                .setContentText("Screen analysis is running")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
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

        ScreenFrameStore.latestBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }

        ScreenFrameStore.latestBitmap = null
        ScreenFrameStore.lastFrameTime = 0L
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
