package it.marescotti.olleemaps

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Writes short text messages to the watch's Forge BLE service.
 *
 *   service : C6FB0001-A37D-40AC-89BE-887D25E1F5B3
 *   RX      : C6FB0002-...   (the phone writes, max 20 bytes per write)
 *
 * The Android BLE stack only accepts one operation at a time, so writes are
 * queued and the next one goes out when the previous one reports back.
 */
@SuppressLint("MissingPermission")
class WatchLink(private val ctx: Context) {

    companion object {
        val SERVICE: java.util.UUID = java.util.UUID.fromString("C6FB0001-A37D-40AC-89BE-887D25E1F5B3")
        val RX: java.util.UUID = java.util.UUID.fromString("C6FB0002-A37D-40AC-89BE-887D25E1F5B3")

        private const val PREFS = "ollee"
        private const val KEY_MAC = "watch_mac"

        fun savedMac(ctx: Context): String? =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MAC, null)

        fun saveMac(ctx: Context, mac: String) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MAC, mac).apply()
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<String>()
    private var gatt: BluetoothGatt? = null
    private var rx: BluetoothGattCharacteristic? = null
    private var busy = false
    private var connecting = false

    private val callback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            connecting = false
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Diary.add(ctx, "orologio connesso, cerco il servizio Forge")
                g.discoverServices()
            } else {
                Diary.add(ctx, "orologio disconnesso (stato $status)")
                rx = null
                busy = false
                gatt?.close()
                gatt = null
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val characteristic = g.getService(SERVICE)?.getCharacteristic(RX)
            if (characteristic == null) {
                Diary.add(ctx, "servizio Forge non trovato sull'orologio")
                return
            }
            rx = characteristic
            Diary.add(ctx, "servizio Forge pronto")
            pump()
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) Diary.add(ctx, "scrittura fallita (stato $status)")
            busy = false
            pump()
        }
    }

    /** Queues a message. Connects first if needed. */
    fun send(message: String) {
        main.post {
            queue.addLast(message)
            // Only the newest instruction matters; never build up a backlog.
            while (queue.size > 3) queue.removeFirst()
            if (rx == null) connect() else pump()
        }
    }

    fun disconnect() {
        main.post {
            queue.clear()
            rx = null
            busy = false
            gatt?.disconnect()
            gatt?.close()
            gatt = null
        }
    }

    private fun connect() {
        if (connecting || gatt != null) return
        val mac = savedMac(ctx)
        if (mac == null) {
            Diary.add(ctx, "nessun orologio scelto: aprire l'app e premere 'Scegli l'orologio'")
            queue.clear()
            return
        }
        val manager = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            Diary.add(ctx, "Bluetooth del telefono spento")
            queue.clear()
            return
        }
        val device = try {
            adapter.getRemoteDevice(mac)
        } catch (e: IllegalArgumentException) {
            Diary.add(ctx, "indirizzo dell'orologio non valido")
            queue.clear()
            return
        }
        connecting = true
        Diary.add(ctx, "mi collego all'orologio")
        gatt = device.connectGatt(ctx, false, callback, android.bluetooth.BluetoothDevice.TRANSPORT_LE)
    }

    private fun pump() {
        val g = gatt ?: return
        val characteristic = rx ?: return
        if (busy) return
        val message = queue.removeFirstOrNull() ?: return
        val bytes = message.toByteArray(Charsets.US_ASCII).let {
            if (it.size > 20) it.copyOf(20) else it
        }
        busy = true
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(
                characteristic, bytes,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            ) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = bytes
            @Suppress("DEPRECATION")
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            g.writeCharacteristic(characteristic)
        }
        if (!ok) {
            busy = false
            Diary.add(ctx, "la scrittura non è partita")
        }
    }
}
