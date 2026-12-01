package cl.puerta.automatica

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.UUID

/** BLE client for the classroom ESP32 firmware in docs/PuertaESP32_BLE.ino. */
class BleDoorClient(
    context: Context,
    private val onConnectionChanged: (Boolean, String) -> Unit,
    private val onStatusReceived: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter = bluetoothManager.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private var scanner: BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private var commandCharacteristic: BluetoothGattCharacteristic? = null
    private var statusCharacteristic: BluetoothGattCharacteristic? = null
    private var scanCallback: ScanCallback? = null

    private val timeoutRunnable = Runnable {
        stopScanInternal()
        if (gatt == null) onConnectionChanged(false, "No se encontró PuertaESP32. Revisa que el ESP32 esté encendido.")
    }

    @SuppressLint("MissingPermission")
    fun connect() {
        if (adapter == null) {
            onConnectionChanged(false, "Este teléfono no tiene Bluetooth.")
            return
        }
        if (!adapter.isEnabled) {
            onConnectionChanged(false, "Activa Bluetooth en el teléfono y vuelve a intentarlo.")
            return
        }
        disconnect(closeOnly = true)
        scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onConnectionChanged(false, "No se pudo iniciar el escáner BLE.")
            return
        }

        onConnectionChanged(false, "Buscando PuertaESP32...")
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val advertisedName = result.scanRecord?.deviceName
                val deviceName = advertisedName ?: runCatching { result.device.name }.getOrNull()
                if (deviceName == DEVICE_NAME) {
                    stopScanInternal()
                    onConnectionChanged(false, "Dispositivo encontrado. Conectando...")
                    gatt = result.device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                stopScanInternal()
                onConnectionChanged(false, "Falló el escaneo BLE (código $errorCode).")
            }
        }
        scanCallback = callback
        scanner?.startScan(
            null,
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
            callback
        )
        mainHandler.removeCallbacks(timeoutRunnable)
        mainHandler.postDelayed(timeoutRunnable, 12_000)
    }

    @SuppressLint("MissingPermission")
    fun disconnect(closeOnly: Boolean = false) {
        mainHandler.removeCallbacks(timeoutRunnable)
        stopScanInternal()
        val current = gatt
        gatt = null
        commandCharacteristic = null
        statusCharacteristic = null
        if (current != null) {
            runCatching { current.disconnect() }
            runCatching { current.close() }
        }
        if (!closeOnly) onConnectionChanged(false, "Desconectado.")
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        val callback = scanCallback
        if (callback != null) runCatching { scanner?.stopScan(callback) }
        scanCallback = null
        scanner = null
    }

    @SuppressLint("MissingPermission")
    fun send(command: String): Boolean {
        val currentGatt = gatt ?: return false
        val characteristic = commandCharacteristic ?: return false
        val bytes = command.toByteArray(Charsets.UTF_8)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            currentGatt.writeCharacteristic(
                characteristic,
                bytes,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            ) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            characteristic.value = bytes
            @Suppress("DEPRECATION")
            currentGatt.writeCharacteristic(characteristic)
        }
    }

    @SuppressLint("MissingPermission")
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post { onConnectionChanged(false, "Conexión BLE fallida (código $status).") }
                runCatching { gatt.close() }
                if (this@BleDoorClient.gatt === gatt) this@BleDoorClient.gatt = null
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED) {
                mainHandler.post { onConnectionChanged(false, "BLE conectado; leyendo servicios...") }
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (this@BleDoorClient.gatt === gatt) {
                    this@BleDoorClient.gatt = null
                    commandCharacteristic = null
                    statusCharacteristic = null
                }
                mainHandler.post { onConnectionChanged(false, "Conexión BLE perdida.") }
                runCatching { gatt.close() }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post { onConnectionChanged(false, "No se pudieron leer los servicios BLE.") }
                return
            }
            val service = gatt.getService(SERVICE_UUID)
            val command = service?.getCharacteristic(COMMAND_UUID)
            val state = service?.getCharacteristic(STATUS_UUID)
            if (command == null || state == null) {
                mainHandler.post { onConnectionChanged(false, "El ESP32 no ofrece el servicio de puerta esperado.") }
                return
            }
            this@BleDoorClient.gatt = gatt
            commandCharacteristic = command
            statusCharacteristic = state

            @SuppressLint("MissingPermission")
            val notificationsEnabled = gatt.setCharacteristicNotification(state, true)
            val descriptor = state.getDescriptor(CCCD_UUID)
            if (notificationsEnabled && descriptor != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(descriptor)
                }
            } else {
                mainHandler.post { onConnectionChanged(true, "Conectado a PuertaESP32. El control está disponible.") }
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (descriptor.uuid == CCCD_UUID) {
                val ok = status == BluetoothGatt.GATT_SUCCESS
                mainHandler.post {
                    onConnectionChanged(ok, if (ok) "Conectado a PuertaESP32. Recibiendo sensor." else "Conectado, pero no se activó la telemetría BLE.")
                }
            }
        }

        @Deprecated("Android 13 uses the overload with value")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: byteArrayOf()
            deliverStatus(characteristic, bytes)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            deliverStatus(characteristic, value)
        }
    }

    private fun deliverStatus(characteristic: BluetoothGattCharacteristic, bytes: ByteArray) {
        if (characteristic.uuid == STATUS_UUID) {
            val message = String(bytes, Charsets.UTF_8)
            mainHandler.post { onStatusReceived(message) }
        }
    }

    companion object {
        const val DEVICE_NAME = "PuertaESP32"
        val SERVICE_UUID: UUID = UUID.fromString("12345678-1234-1234-1234-1234567890ab")
        val COMMAND_UUID: UUID = UUID.fromString("12345678-1234-1234-1234-1234567890ac")
        val STATUS_UUID: UUID = UUID.fromString("12345678-1234-1234-1234-1234567890ad")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
