package com.solwhalelabs.app.tools.tracker

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.UUID

enum class SoundProtocol {
    DULT,
    APPLE_FIND_MY,
}

enum class TrackerSoundError(val label: String) {
    PERMISSION_DENIED("Allow Bluetooth"),
    BLUETOOTH_OFF("Turn on Bluetooth"),
    INVALID_ADDRESS("Cannot reach tag"),
    TIMEOUT("Move closer"),
    CONNECTION_FAILED("Move closer"),
    APP_ONLY("App-only ring"),
    UNSUPPORTED("Tag refused sound"),
    WRITE_REJECTED("Tag refused sound"),
}

sealed class TrackerSoundState {
    data object Idle : TrackerSoundState()
    data object Connecting : TrackerSoundState()
    data class Beeping(val protocol: SoundProtocol) : TrackerSoundState()
    data class Error(val error: TrackerSoundError) : TrackerSoundState() {
        val label: String get() = error.label
    }
}

/**
 * Pure-Kotlin constants, protocol priority ordering, and state transition helpers
 * for standards-based BLE GATT tracker sound commands (DULT + Apple Find My).
 */
object TrackerSoundProtocol {
    /** IETF DULT (Detecting Unwanted Location Trackers) non-owner service & control point. */
    val DULT_SERVICE_UUID: UUID = UUID.fromString("15190001-12F4-C226-88ED-2AC5579F2A85")
    val DULT_CHARACTERISTIC_UUID: UUID = UUID.fromString("8E0C0001-1D68-FB92-BF61-48377421680E")

    /** Little-endian uint16 opcodes: Sound Start = 0x0300, Sound Stop = 0x0301. */
    val DULT_SOUND_START_PAYLOAD: ByteArray = byteArrayOf(0x00, 0x03)
    val DULT_SOUND_STOP_PAYLOAD: ByteArray = byteArrayOf(0x01, 0x03)

    /** Apple AirTag / Find My separated accessory sound service & characteristic. */
    val APPLE_SOUND_SERVICE_UUID: UUID = UUID.fromString("7DFC9000-7D1C-4951-86AA-8D9728F8D66C")
    val APPLE_SOUND_CHARACTERISTIC_UUID: UUID = UUID.fromString("7DFC9001-7D1C-4951-86AA-8D9728F8D66C")
    val APPLE_SOUND_START_PAYLOAD: ByteArray = byteArrayOf(0xAF.toByte())

    const val GATT_TIMEOUT_MS: Long = 10_000L
    const val BEEP_AUTO_CLOSE_MS: Long = 25_000L
    const val STOP_DISCONNECT_DELAY_MS: Long = 350L

    private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

    fun isValidBleMac(address: String?): Boolean {
        val clean = address?.trim() ?: return false
        return MAC_REGEX.matches(clean)
    }

    fun normalizeMac(address: String): String = address.trim().uppercase(Locale.ROOT)

    /** Orders GATT sound protocols to probe based on detected tracker brand. */
    fun protocolsForBrand(brand: TrackerBrand): List<SoundProtocol> = when (brand) {
        TrackerBrand.APPLE_FIND_MY -> listOf(SoundProtocol.APPLE_FIND_MY, SoundProtocol.DULT)
        TrackerBrand.GOOGLE_FMDN,
        TrackerBrand.CHIPOLO,
        TrackerBrand.PEBBLEBEE,
        TrackerBrand.SAMSUNG_SMARTTAG,
        TrackerBrand.TILE,
        TrackerBrand.UNKNOWN_TRACKER,
        -> listOf(SoundProtocol.DULT, SoundProtocol.APPLE_FIND_MY)
    }

    fun serviceUuid(protocol: SoundProtocol): UUID = when (protocol) {
        SoundProtocol.DULT -> DULT_SERVICE_UUID
        SoundProtocol.APPLE_FIND_MY -> APPLE_SOUND_SERVICE_UUID
    }

    fun characteristicUuid(protocol: SoundProtocol): UUID = when (protocol) {
        SoundProtocol.DULT -> DULT_CHARACTERISTIC_UUID
        SoundProtocol.APPLE_FIND_MY -> APPLE_SOUND_CHARACTERISTIC_UUID
    }

    fun startPayload(protocol: SoundProtocol): ByteArray = when (protocol) {
        SoundProtocol.DULT -> DULT_SOUND_START_PAYLOAD.copyOf()
        SoundProtocol.APPLE_FIND_MY -> APPLE_SOUND_START_PAYLOAD.copyOf()
    }

    fun stopPayload(protocol: SoundProtocol): ByteArray? = when (protocol) {
        SoundProtocol.DULT -> DULT_SOUND_STOP_PAYLOAD.copyOf()
        SoundProtocol.APPLE_FIND_MY -> null
    }

    /** Honest error when neither DULT nor Apple Find My sound service is exposed. */
    fun errorForMissingService(brand: TrackerBrand): TrackerSoundError = when (brand) {
        TrackerBrand.TILE,
        TrackerBrand.SAMSUNG_SMARTTAG,
        -> TrackerSoundError.APP_ONLY
        else -> TrackerSoundError.UNSUPPORTED
    }

    /** Pure state transition helper for unit-testable GATT lifecycle verification. */
    fun nextState(current: TrackerSoundState, event: SoundEvent): TrackerSoundState = when (event) {
        SoundEvent.StartRequested -> TrackerSoundState.Connecting
        is SoundEvent.WriteConfirmed -> when (current) {
            is TrackerSoundState.Connecting -> TrackerSoundState.Beeping(event.protocol)
            else -> current
        }
        SoundEvent.StopRequested -> TrackerSoundState.Idle
        SoundEvent.Disconnected -> when (current) {
            is TrackerSoundState.Connecting -> TrackerSoundState.Error(TrackerSoundError.CONNECTION_FAILED)
            is TrackerSoundState.Beeping -> TrackerSoundState.Idle
            else -> current
        }
        is SoundEvent.Failed -> TrackerSoundState.Error(event.error)
    }
}

sealed class SoundEvent {
    data object StartRequested : SoundEvent()
    data class WriteConfirmed(val protocol: SoundProtocol) : SoundEvent()
    data object StopRequested : SoundEvent()
    data object Disconnected : SoundEvent()
    data class Failed(val error: TrackerSoundError) : SoundEvent()
}

/**
 * Manages one active BLE GATT sound session at a time with strict Android 14-16
 * (targetSdk 36) permission checks, 10-second timeout, and leak-free GATT teardown.
 */
class TrackerSoundEngine(
    private val context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    private val lock = Any()
    private var activeTrackerId: String? = null
    private var activeGatt: BluetoothGatt? = null
    private var activeProtocol: SoundProtocol? = null
    private var activeCharacteristic: BluetoothGattCharacteristic? = null
    private var state: TrackerSoundState = TrackerSoundState.Idle
    private var stopping: Boolean = false
    private var timeoutRunnable: Runnable? = null
    private var autoCloseRunnable: Runnable? = null
    private var listener: ((trackerId: String, state: TrackerSoundState) -> Unit)? = null

    fun setStateListener(cb: ((trackerId: String, state: TrackerSoundState) -> Unit)?) {
        synchronized(lock) {
            listener = cb
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun playSound(tracker: DetectedTracker) {
        val stateKey = tracker.dedupKey
        val targetAddress = tracker.bleAddress.ifBlank { stateKey }
        if (!hasConnectPermission()) {
            emitFor(stateKey, TrackerSoundState.Error(TrackerSoundError.PERMISSION_DENIED))
            return
        }
        if (!TrackerSoundProtocol.isValidBleMac(targetAddress)) {
            emitFor(stateKey, TrackerSoundState.Error(TrackerSoundError.INVALID_ADDRESS))
            return
        }

        val bm = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        if (adapter == null || !adapter.isEnabled) {
            emitFor(stateKey, TrackerSoundState.Error(TrackerSoundError.BLUETOOTH_OFF))
            return
        }

        // Cleanly close any existing GATT session before opening a new one.
        closeActiveGatt(resetToIdle = true)

        val mac = TrackerSoundProtocol.normalizeMac(targetAddress)
        val device = try {
            adapter.getRemoteDevice(mac)
        } catch (_: IllegalArgumentException) {
            emitFor(stateKey, TrackerSoundState.Error(TrackerSoundError.INVALID_ADDRESS))
            return
        } catch (_: SecurityException) {
            emitFor(stateKey, TrackerSoundState.Error(TrackerSoundError.PERMISSION_DENIED))
            return
        }

        val protocolOrder = TrackerSoundProtocol.protocolsForBrand(tracker.brand)

        synchronized(lock) {
            activeTrackerId = stateKey
            activeProtocol = null
            activeCharacteristic = null
            stopping = false
            state = TrackerSoundProtocol.nextState(TrackerSoundState.Idle, SoundEvent.StartRequested)
        }
        emitFor(stateKey, TrackerSoundState.Connecting)

        val timeoutTask = Runnable {
            val shouldFail = synchronized(lock) {
                activeTrackerId == stateKey && state is TrackerSoundState.Connecting
            }
            if (shouldFail) {
                failActive(stateKey, TrackerSoundError.TIMEOUT)
            }
        }
        synchronized(lock) {
            timeoutRunnable = timeoutTask
        }
        mainHandler.postDelayed(timeoutTask, TrackerSoundProtocol.GATT_TIMEOUT_MS)

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (!isCurrentGatt(gatt)) {
                    safeClose(gatt)
                    return
                }
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    val discovered = try {
                        gatt.discoverServices()
                    } catch (_: SecurityException) {
                        failActive(stateKey, TrackerSoundError.PERMISSION_DENIED)
                        return
                    } catch (_: Throwable) {
                        false
                    }
                    if (!discovered) {
                        failActive(stateKey, TrackerSoundError.CONNECTION_FAILED)
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    val wasStopping = synchronized(lock) { stopping }
                    val currentState = synchronized(lock) { state }
                    val next = if (wasStopping) {
                        TrackerSoundState.Idle
                    } else {
                        TrackerSoundProtocol.nextState(currentState, SoundEvent.Disconnected)
                    }
                    closeActiveGatt(resetToIdle = false)
                    synchronized(lock) { state = next }
                    emitFor(stateKey, next)
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (!isCurrentGatt(gatt)) {
                    safeClose(gatt)
                    return
                }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    failActive(stateKey, TrackerSoundError.CONNECTION_FAILED)
                    return
                }

                var matchedProtocol: SoundProtocol? = null
                var matchedChar: BluetoothGattCharacteristic? = null
                for (proto in protocolOrder) {
                    val svc = gatt.getService(TrackerSoundProtocol.serviceUuid(proto))
                    val ch = svc?.getCharacteristic(TrackerSoundProtocol.characteristicUuid(proto))
                    if (ch != null) {
                        matchedProtocol = proto
                        matchedChar = ch
                        break
                    }
                }

                if (matchedProtocol == null || matchedChar == null) {
                    failActive(stateKey, TrackerSoundProtocol.errorForMissingService(tracker.brand))
                    return
                }

                synchronized(lock) {
                    activeProtocol = matchedProtocol
                    activeCharacteristic = matchedChar
                }

                val payload = TrackerSoundProtocol.startPayload(matchedProtocol)
                val started = writeGattCharacteristic(gatt, matchedChar, payload)
                if (!started) {
                    failActive(stateKey, TrackerSoundError.WRITE_REJECTED)
                }
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int,
            ) {
                if (!isCurrentGatt(gatt)) {
                    safeClose(gatt)
                    return
                }
                val isStopWrite = synchronized(lock) { stopping }
                if (isStopWrite) {
                    closeActiveGatt(resetToIdle = true)
                    return
                }
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    cancelTimeout()
                    val proto = synchronized(lock) { activeProtocol } ?: SoundProtocol.DULT
                    val next = synchronized(lock) {
                        state = TrackerSoundProtocol.nextState(state, SoundEvent.WriteConfirmed(proto))
                        state
                    }
                    emitFor(stateKey, next)
                    scheduleAutoClose(stateKey)
                } else {
                    failActive(stateKey, TrackerSoundError.WRITE_REJECTED)
                }
            }
        }

        val gatt = try {
            device.connectGatt(
                context.applicationContext,
                false,
                callback,
                BluetoothDevice.TRANSPORT_LE,
            )
        } catch (_: SecurityException) {
            failActive(stateKey, TrackerSoundError.PERMISSION_DENIED)
            return
        } catch (_: Throwable) {
            failActive(stateKey, TrackerSoundError.CONNECTION_FAILED)
            return
        }

        if (gatt == null) {
            failActive(stateKey, TrackerSoundError.CONNECTION_FAILED)
            return
        }

        synchronized(lock) {
            activeGatt = gatt
        }
    }

    @SuppressLint("MissingPermission")
    fun stopSound() {
        val gatt: BluetoothGatt?
        val proto: SoundProtocol?
        val ch: BluetoothGattCharacteristic?
        val trackerId: String?
        synchronized(lock) {
            gatt = activeGatt
            proto = activeProtocol
            ch = activeCharacteristic
            trackerId = activeTrackerId
            stopping = true
        }
        cancelTimeout()
        cancelAutoClose()

        val stopBytes = proto?.let { TrackerSoundProtocol.stopPayload(it) }
        if (gatt != null && ch != null && stopBytes != null && hasConnectPermission()) {
            val wrote = writeGattCharacteristic(gatt, ch, stopBytes)
            if (wrote) {
                // Close shortly even if the tag disconnects before sending a write ack.
                mainHandler.postDelayed({
                    val stillSame = synchronized(lock) { activeGatt === gatt }
                    if (stillSame) {
                        closeActiveGatt(resetToIdle = true)
                    }
                }, TrackerSoundProtocol.STOP_DISCONNECT_DELAY_MS)
                return
            }
        }

        closeActiveGatt(resetToIdle = true)
        if (trackerId != null) {
            emitFor(trackerId, TrackerSoundState.Idle)
        }
    }

    /** Releases any active GATT connection and pending timers (call in DisposableEffect.onDispose). */
    fun release() {
        setStateListener(null)
        closeActiveGatt(resetToIdle = false)
    }

    @SuppressLint("MissingPermission")
    private fun writeGattCharacteristic(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        payload: ByteArray,
    ): Boolean {
        val props = characteristic.properties
        val writeType = if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(characteristic, payload, writeType) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                characteristic.writeType = writeType
                @Suppress("DEPRECATION")
                characteristic.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(characteristic)
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun scheduleAutoClose(trackerId: String) {
        cancelAutoClose()
        val task = Runnable {
            val shouldClose = synchronized(lock) {
                activeTrackerId == trackerId && state is TrackerSoundState.Beeping
            }
            if (shouldClose) {
                closeActiveGatt(resetToIdle = true)
            }
        }
        synchronized(lock) {
            autoCloseRunnable = task
        }
        mainHandler.postDelayed(task, TrackerSoundProtocol.BEEP_AUTO_CLOSE_MS)
    }

    private fun cancelTimeout() {
        val r = synchronized(lock) {
            val prev = timeoutRunnable
            timeoutRunnable = null
            prev
        }
        if (r != null) mainHandler.removeCallbacks(r)
    }

    private fun cancelAutoClose() {
        val r = synchronized(lock) {
            val prev = autoCloseRunnable
            autoCloseRunnable = null
            prev
        }
        if (r != null) mainHandler.removeCallbacks(r)
    }

    private fun isCurrentGatt(gatt: BluetoothGatt): Boolean = synchronized(lock) {
        activeGatt === gatt
    }

    private fun failActive(trackerId: String, error: TrackerSoundError) {
        closeActiveGatt(resetToIdle = false)
        val errState = TrackerSoundState.Error(error)
        synchronized(lock) {
            state = errState
        }
        emitFor(trackerId, errState)
    }

    private fun closeActiveGatt(resetToIdle: Boolean) {
        cancelTimeout()
        cancelAutoClose()
        val gattToClose: BluetoothGatt?
        val prevId: String?
        synchronized(lock) {
            gattToClose = activeGatt
            prevId = activeTrackerId
            activeGatt = null
            activeProtocol = null
            activeCharacteristic = null
            activeTrackerId = null
            stopping = false
            if (resetToIdle) {
                state = TrackerSoundState.Idle
            }
        }
        if (gattToClose != null) {
            safeClose(gattToClose)
        }
        if (resetToIdle && prevId != null) {
            emitFor(prevId, TrackerSoundState.Idle)
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeClose(gatt: BluetoothGatt) {
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }

    private fun emitFor(trackerId: String, newState: TrackerSoundState) {
        val cb = synchronized(lock) { listener } ?: return
        mainHandler.post { cb(trackerId, newState) }
    }
}
