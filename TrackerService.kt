package com.rankx.thimbletracker

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.nio.ByteOrder
import kotlin.math.max

class TrackerService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var overlay: MarkerView? = null
    private var wm: WindowManager? = null
    private var lastScan = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotification()
        val code = intent?.getIntExtra("resultCode", Activity.RESULT_CANCELED) ?: return START_NOT_STICKY
        val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra("captureData", Intent::class.java) else @Suppress("DEPRECATION") (intent.getParcelableExtra("captureData") as? Intent)
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        val pm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = pm.getMediaProjection(code, data)
        startOverlay()
        startCapture()
        return START_NOT_STICKY
    }

    private fun createNotification() {
        val channel = "thimble_tracker"
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(channel, "Thimble Tracker", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
        val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        startForeground(7, n.setContentTitle("Thimble Tracker").setContentText("Live screen tracking is active").setSmallIcon(android.R.drawable.ic_menu_search).build())
    }

    private fun startOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        overlay = MarkerView(this)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        wm?.addView(overlay, p)
    }

    private fun startCapture() {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels; val h = metrics.heightPixels; val dpi = metrics.densityDpi
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader?.setOnImageAvailableListener({ r ->
            val now = System.currentTimeMillis()
            if (now - lastScan < 120) { r.acquireLatestImage()?.close(); return@setOnImageAvailableListener }
            lastScan = now
            val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try { findRedBall(image) } finally { image.close() }
        }, null)
        display = projection?.createVirtualDisplay("ThimbleTracker", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null)
    }

    private fun findRedBall(image: Image) {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride; val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val bitmap = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        buffer.rewind(); bitmap.copyPixelsFromBuffer(buffer)
        val crop = Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
        bitmap.recycle()
        // Ignore top status/navigation areas and scan the central game area.
        val x0 = (crop.width * 0.08f).toInt(); val x1 = (crop.width * 0.92f).toInt()
        val y0 = (crop.height * 0.12f).toInt(); val y1 = (crop.height * 0.82f).toInt()
        var sx = 0L; var sy = 0L; var count = 0; var bestX = -1; var bestY = -1; var bestScore = 0
        val step = max(2, crop.width / 180)
        var y = y0
        while (y < y1) {
            var x = x0
            while (x < x1) {
                val c = crop.getPixel(x, y)
                val rr = Color.red(c); val gg = Color.green(c); val bb = Color.blue(c)
                if (rr > 165 && rr > gg * 1.65 && rr > bb * 1.45 && gg < 115) {
                    sx += x; sy += y; count++
                }
                x += step
            }
            y += step
        }
        if (count >= 2) {
            val cx = (sx / count).toFloat() / crop.width
            val cy = (sy / count).toFloat() / crop.height
            overlay?.setMarker(cx, cy, true)
        } else overlay?.setMarker(0f, 0f, false)
        crop.recycle()
    }

    override fun onDestroy() {
        try { display?.release(); reader?.close(); projection?.stop(); overlay?.let { wm?.removeView(it) } } catch (_: Exception) {}
        super.onDestroy()
    }
}

class MarkerView(context: Context) : android.view.View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 6f }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 0, 0); style = Paint.Style.FILL }
    @Volatile private var nx = 0f; @Volatile private var ny = 0f; @Volatile private var visibleMarker = false
    fun setMarker(x: Float, y: Float, visible: Boolean) { nx = x; ny = y; visibleMarker = visible; postInvalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!visibleMarker) return
        val x = nx * width; val y = ny * height; val radius = 30f
        canvas.drawCircle(x, y, radius, fill); canvas.drawCircle(x, y, radius, paint)
        canvas.drawLine(x - 42, y, x + 42, y, paint); canvas.drawLine(x, y - 42, x, y + 42, paint)
    }
}
