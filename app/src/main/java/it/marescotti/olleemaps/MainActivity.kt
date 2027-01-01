package it.marescotti.olleemaps

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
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

        findViewById<Button>(R.id.btnHelp).setOnClickListener {
            startActivity(Intent(this, HelpActivity::class.java))
        }
        findViewById<Button>(R.id.btnNotifAccess).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnPickWatch).setOnClickListener { pickWatch() }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            Diary.add(this, "prova manuale")
            watchLink().send("NL|250|12")
            refresh()
        }
        findViewById<Button>(R.id.btnAlarm).setOnClickListener {
            // X first, so the watch treats this as a brand new manoeuvre and
            // the alert fires again however many times it is pressed.
            Diary.add(this, "prova allarme")
            watchLink().send("X")
            watchLink().send("NR|50|1")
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
        val wanted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            // Before Android 12 a BLE scan needs the location permission.
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val needed = wanted.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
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

    /**
     * The watch is a BLE device and does not show up among the phone's paired
     * devices, so the list is built by scanning. Paired devices are listed
     * too, in case the watch has been paired by hand.
     */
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
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            AlertDialog.Builder(this)
                .setMessage("Questo telefono non sa fare scansioni Bluetooth LE.")
                .setPositiveButton("Va bene", null)
                .show()
            return
        }

        val macs = ArrayList<String>()
        val labels = ArrayList<String>()
        for (d in adapter.bondedDevices) {
            macs.add(d.address)
            labels.add((d.name ?: "senza nome") + "\n" + d.address + "   accoppiato")
        }

        val listAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        var scanning = true

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val mac = result.device.address
                if (macs.contains(mac)) return
                // Unnamed beacons are noise: only offer something recognisable.
                val name = result.scanRecord?.deviceName ?: result.device.name ?: return
                macs.add(mac)
                labels.add(name + "\n" + mac + "   " + result.rssi + " dBm")
                listAdapter.notifyDataSetChanged()
            }

            override fun onScanFailed(errorCode: Int) {
                Diary.add(this@MainActivity, "scansione fallita (codice $errorCode)")
            }
        }

        fun stopScan() {
            if (!scanning) return
            scanning = false
            try {
                scanner.stopScan(callback)
            } catch (e: Exception) {
                // The adapter can be switched off while the dialog is open.
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Quale è l'orologio?")
            .setAdapter(listAdapter) { _, which ->
                stopScan()
                val mac = macs[which]
                WatchLink.saveMac(this, mac)
                Diary.add(this, "orologio scelto: " + labels[which].substringBefore("\n"))
                link = null
                refresh()
            }
            .setNegativeButton("Annulla") { _, _ -> stopScan() }
            .setOnDismissListener { stopScan() }
            .create()
        dialog.show()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, callback)
        dialog.setTitle("Cerco… tieni l'orologio vicino")
        // 20 s is long enough to catch a watch that advertises slowly.
        Handler(Looper.getMainLooper()).postDelayed({
            stopScan()
            if (dialog.isShowing) {
                dialog.setTitle(
                    if (labels.isEmpty()) "Nessun dispositivo trovato"
                    else "Quale è l'orologio?"
                )
            }
        }, 20_000)
    }

    private fun version(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    private fun refresh() {
        val notif = if (notificationAccessGranted()) "attiva" else "DA AUTORIZZARE"
        val mac = WatchLink.savedMac(this) ?: "nessuno"
        status.text = "Versione ${version()}\nLettura notifiche: $notif\nOrologio: $mac\n\n" +
            "Tieni premuto il diario per svuotarlo."
        log.text = Diary.read(this).ifBlank { "(vuoto)" }
    }
}
