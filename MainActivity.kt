package com.rankx.thimbletracker

import android.app.Activity
import android.content.Context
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
    private val requestCapture = 41
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
        }
        val title = TextView(this).apply { text = "THIMBLE TRACKER"; textSize = 25f; gravity = Gravity.CENTER }
        status = TextView(this).apply {
            text = "Red-object live tracking\n\n1. Allow display over other apps.\n2. Start screen capture.\n3. Open King Thimbles."
            textSize = 16f; gravity = Gravity.CENTER; setPadding(0, 28, 0, 28)
        }
        val start = Button(this).apply { text = "START LIVE TRACKING"; setOnClickListener { begin() } }
        val stop = Button(this).apply { text = "STOP TRACKING"; setOnClickListener { stopService(Intent(this@MainActivity, TrackerService::class.java)); status.text = "Tracking stopped." } }
        layout.addView(title); layout.addView(status); layout.addView(start); layout.addView(stop)
        setContentView(layout)
    }

    private fun begin() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            status.text = "Allow 'Display over other apps', then press START again."
            return
        }
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), requestCapture)
    }

    @Deprecated("Deprecated by Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestCapture && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, TrackerService::class.java).apply {
                putExtra("resultCode", resultCode); putExtra("captureData", data)
            }
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            status.text = "Live tracking is running. Open your game. The red marker appears when a red ball is visible."
        }
    }
}
