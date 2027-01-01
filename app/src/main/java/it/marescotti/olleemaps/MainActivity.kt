package it.marescotti.olleemaps

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

@SuppressLint("MissingPermission")
class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var log: TextView
    private var link: WatchLink? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        log = findViewById(R.id.log)

        askBluetoothPermission()

        findViewById<Button>(R.id.btnNotifAccess).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnPickWatch).setOnClickListener { pickWatch() }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            Diary.add(this, "prova manuale")
            watchLink().send("NL|250|12")
            refresh()
        }
        findViewById<Button>(R.id.btnClearWatch).setOnClickListener {
            watchLink().send("X")
            refresh()
        }
        log.setOnLongClickListener {
            Diary.clear(this)
            refresh()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun watchLink(): WatchLink {
        val existing = link
        if (existing != null) return existing
        val created = WatchLink(applicationContext)
        link = created
        return created
    }

    private fun askBluetoothPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val needed = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun notificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.contains(packageName)
    }

    private fun pickWatch() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            AlertDialog.Builder(this)
                .setMessage("Accendi il Bluetooth del telefono, poi riprova.")
                .setPositiveButton("Va bene", null)
                .show()
            return
        }
        val devices = adapter.bondedDevices.toList()
        if (devices.isEmpty()) {
            AlertDialog.Builder(this)
                .setMessage("Nessun dispositivo accoppiato. Accoppia prima l'orologio dalle impostazioni Bluetooth del telefono.")
                .setPositiveButton("Va bene", null)
                .show()
            return
        }
        val labels = devices.map { "${it.name ?: "senza nome"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Quale è l'orologio?")
            .setItems(labels) { _, which ->
                val chosen = devices[which]
                WatchLink.saveMac(this, chosen.address)
                Diary.add(this, "orologio scelto: ${chosen.name ?: chosen.address}")
                link = null
                refresh()
            }
            .show()
    }

    private fun refresh() {
        val notif = if (notificationAccessGranted()) "attiva" else "DA AUTORIZZARE"
        val mac = WatchLink.savedMac(this) ?: "nessuno"
        status.text = "Lettura notifiche: $notif\nOrologio: $mac\n\n" +
            "Tieni premuto il diario per svuotarlo."
        log.text = Diary.read(this).ifBlank { "(vuoto)" }
    }
}
