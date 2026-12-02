package com.virtualmonitor.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pManager
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private var p2pManager: WifiP2pManager? = null
    private var p2pChannel: WifiP2pManager.Channel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rgMode = findViewById<RadioGroup>(R.id.rgMode)
        val etServerIp = findViewById<EditText>(R.id.etServerIp)
        val spResolution = findViewById<Spinner>(R.id.spResolution)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val btnStart = findViewById<Button>(R.id.btnStart)

        val resolutions = arrayOf("1920 x 1080 (Full HD)", "1280 x 720 (HD)", "2220 x 1080 (Galaxy S9 Native)")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, resolutions)
        spResolution.adapter = adapter

        requestPermissionsIfNeeded()
        initWifiP2pBroadcast(tvStatus)

        rgMode.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.rbWired) {
                etServerIp.setText("127.0.0.1")
                tvStatus.text = "● Режим USB / HDMI Эмуляции (Порт 5555 / ADB)"
            } else {
                etServerIp.setText("192.168.1.100")
                tvStatus.text = "● Готов к работе (Wi-Fi Direct / P2P активен)"
            }
        }

        btnStart.setOnClickListener {
            val ip = etServerIp.text.toString().trim()
            if (ip.isEmpty()) {
                Toast.makeText(this, "Введите IP-адрес ПК", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, StreamActivity::class.java).apply {
                putExtra("SERVER_IP", ip)
                putExtra("RESOLUTION", spResolution.selectedItem.toString())
            }
            startActivity(intent)
        }
    }

    private fun requestPermissionsIfNeeded() {
        val perms = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, perms, 101)
        }
    }

    private fun initWifiP2pBroadcast(tvStatus: TextView) {
        try {
            p2pManager = getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
            p2pChannel = p2pManager?.initialize(this, mainLooper, null)
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                p2pManager?.discoverPeers(p2pChannel, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        tvStatus.text = "● Устройство видимо как беспроводной монитор"
                    }
                    override fun onFailure(reason: Int) {
                        tvStatus.text = "● Готов к приёму видеопотока по локальной сети"
                    }
                })
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
