package com.virtualmonitor.app

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.DataInputStream
import java.net.Socket
import kotlin.concurrent.thread

class StreamActivity : AppCompatActivity() {

    @Volatile
    private var isRunning = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stream)

        hideSystemUI()

        val ivScreen = findViewById<ImageView>(R.id.ivScreen)
        val tvOverlayStatus = findViewById<TextView>(R.id.tvOverlayStatus)
        val btnStop = findViewById<Button>(R.id.btnStop)

        val serverIp = intent.getStringExtra("SERVER_IP") ?: "192.168.1.100"

        btnStop.setOnClickListener {
            isRunning = false
            finish()
        }

        thread {
            while (isRunning) {
                try {
                    runOnUiThread { tvOverlayStatus.text = "Подключение к $serverIp:5909..." }
                    val socket = Socket(serverIp, 5909)
                    socket.tcpNoDelay = true
                    val input = DataInputStream(socket.getInputStream())

                    runOnUiThread {
                        tvOverlayStatus.text = "Монитор активен • $serverIp"
                        tvOverlayStatus.postDelayed({ tvOverlayStatus.visibility = View.GONE }, 3000)
                    }

                    while (isRunning && !socket.isClosed) {
                        val length = input.readInt()
                        if (length in 1..15_000_000) {
                            val bytes = ByteArray(length)
                            input.readFully(bytes)
                            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, length)
                            if (bitmap != null) {
                                runOnUiThread {
                                    ivScreen.setImageBitmap(bitmap)
                                }
                            }
                        }
                    }
                    socket.close()
                } catch (e: Exception) {
                    runOnUiThread {
                        tvOverlayStatus.visibility = View.VISIBLE
                        tvOverlayStatus.text = "Ожидание сигнала от Windows ($serverIp)..."
                    }
                    Thread.sleep(1500)
                }
            }
        }
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_FULLSCREEN
        )
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }
}
