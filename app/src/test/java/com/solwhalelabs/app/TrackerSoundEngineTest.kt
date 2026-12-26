package com.solwhalelabs.app

import com.solwhalelabs.app.tools.tracker.SoundEvent
import com.solwhalelabs.app.tools.tracker.SoundProtocol
import com.solwhalelabs.app.tools.tracker.TrackerBrand
import com.solwhalelabs.app.tools.tracker.TrackerSoundError
import com.solwhalelabs.app.tools.tracker.TrackerSoundProtocol
import com.solwhalelabs.app.tools.tracker.TrackerSoundState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class TrackerSoundEngineTest {

    @Test
    fun dultUuidsMatchIetfSpecification() {
        assertEquals(
            UUID.fromString("15190001-12F4-C226-88ED-2AC5579F2A85"),
            TrackerSoundProtocol.DULT_SERVICE_UUID,
        )
        assertEquals(
            UUID.fromString("8E0C0001-1D68-FB92-BF61-48377421680E"),
            TrackerSoundProtocol.DULT_CHARACTERISTIC_UUID,
        )
        assertEquals(
            TrackerSoundProtocol.DULT_SERVICE_UUID,
            TrackerSoundProtocol.serviceUuid(SoundProtocol.DULT),
        )
        assertEquals(
            TrackerSoundProtocol.DULT_CHARACTERISTIC_UUID,
            TrackerSoundProtocol.characteristicUuid(SoundProtocol.DULT),
        )
    }

    @Test
    fun dultSoundStartAndStopPayloadsAreLittleEndianOpcodes() {
        // Sound Start = 0x0300 -> little-endian [0x00, 0x03]
        assertArrayEquals(
            byteArrayOf(0x00, 0x03),
            TrackerSoundProtocol.startPayload(SoundProtocol.DULT),
        )
        // Sound Stop = 0x0301 -> little-endian [0x01, 0x03]
        assertArrayEquals(
            byteArrayOf(0x01, 0x03),
            TrackerSoundProtocol.stopPayload(SoundProtocol.DULT),
        )
    }

    @Test
    fun appleFindMySoundUuidsAndPayloadMatchSpec() {
        assertEquals(
            UUID.fromString("7DFC9000-7D1C-4951-86AA-8D9728F8D66C"),
            TrackerSoundProtocol.APPLE_SOUND_SERVICE_UUID,
        )
        assertEquals(
            UUID.fromString("7DFC9001-7D1C-4951-86AA-8D9728F8D66C"),
            TrackerSoundProtocol.APPLE_SOUND_CHARACTERISTIC_UUID,
        )
        assertEquals(
            TrackerSoundProtocol.APPLE_SOUND_SERVICE_UUID,
            TrackerSoundProtocol.serviceUuid(SoundProtocol.APPLE_FIND_MY),
        )
        assertEquals(
            TrackerSoundProtocol.APPLE_SOUND_CHARACTERISTIC_UUID,
            TrackerSoundProtocol.characteristicUuid(SoundProtocol.APPLE_FIND_MY),
        )
        assertArrayEquals(
            byteArrayOf(0xAF.toByte()),
            TrackerSoundProtocol.startPayload(SoundProtocol.APPLE_FIND_MY),
        )
        assertNull(TrackerSoundProtocol.stopPayload(SoundProtocol.APPLE_FIND_MY))
    }

    @Test
    fun startAndStopPayloadsReturnDefensiveCopies() {
        val dultStart = TrackerSoundProtocol.startPayload(SoundProtocol.DULT)
        dultStart[0] = 0x7F
        assertArrayEquals(
            byteArrayOf(0x00, 0x03),
            TrackerSoundProtocol.startPayload(SoundProtocol.DULT),
        )

        val dultStop = TrackerSoundProtocol.stopPayload(SoundProtocol.DULT)!!
        dultStop[1] = 0x7F
        assertArrayEquals(
            byteArrayOf(0x01, 0x03),
            TrackerSoundProtocol.stopPayload(SoundProtocol.DULT),
        )
    }

    @Test
    fun protocolPriorityOrdersAppleFirstForAppleAndDultFirstForOthers() {
        assertEquals(
            listOf(SoundProtocol.APPLE_FIND_MY, SoundProtocol.DULT),
            TrackerSoundProtocol.protocolsForBrand(TrackerBrand.APPLE_FIND_MY),
        )
        for (brand in listOf(
            TrackerBrand.GOOGLE_FMDN,
            TrackerBrand.CHIPOLO,
            TrackerBrand.PEBBLEBEE,
            TrackerBrand.SAMSUNG_SMARTTAG,
            TrackerBrand.TILE,
            TrackerBrand.UNKNOWN_TRACKER,
        )) {
            assertEquals(
                "Expected DULT first for $brand",
                listOf(SoundProtocol.DULT, SoundProtocol.APPLE_FIND_MY),
                TrackerSoundProtocol.protocolsForBrand(brand),
            )
        }
    }

    @Test
    fun bleMacValidationAndNormalization() {
        assertTrue(TrackerSoundProtocol.isValidBleMac("AA:BB:CC:DD:EE:FF"))
        assertTrue(TrackerSoundProtocol.isValidBleMac("aa:12:34:56:78:ef"))
        assertEquals("AA:12:34:56:78:EF", TrackerSoundProtocol.normalizeMac(" aa:12:34:56:78:ef "))
        assertFalse(TrackerSoundProtocol.isValidBleMac("ble-123456"))
        assertFalse(TrackerSoundProtocol.isValidBleMac(""))
        assertFalse(TrackerSoundProtocol.isValidBleMac(null))
        assertFalse(TrackerSoundProtocol.isValidBleMac("GG:BB:CC:DD:EE:FF"))
    }

    @Test
    fun missingServiceErrorReportsHonestReasonPerBrand() {
        assertEquals(
            TrackerSoundError.APP_ONLY,
            TrackerSoundProtocol.errorForMissingService(TrackerBrand.TILE),
        )
        assertEquals(
            TrackerSoundError.APP_ONLY,
            TrackerSoundProtocol.errorForMissingService(TrackerBrand.SAMSUNG_SMARTTAG),
        )
        assertEquals(
            TrackerSoundError.UNSUPPORTED,
            TrackerSoundProtocol.errorForMissingService(TrackerBrand.APPLE_FIND_MY),
        )
        assertEquals(
            TrackerSoundError.UNSUPPORTED,
            TrackerSoundProtocol.errorForMissingService(TrackerBrand.GOOGLE_FMDN),
        )
    }

    @Test
    fun stateTransitionsFollowStrictGattLifecycle() {
        var st: TrackerSoundState = TrackerSoundState.Idle
        st = TrackerSoundProtocol.nextState(st, SoundEvent.StartRequested)
        assertEquals(TrackerSoundState.Connecting, st)

        st = TrackerSoundProtocol.nextState(st, SoundEvent.WriteConfirmed(SoundProtocol.DULT))
        assertEquals(TrackerSoundState.Beeping(SoundProtocol.DULT), st)

        // Disconnecting after chime finishes cleanly returns to Idle
        val afterChime = TrackerSoundProtocol.nextState(st, SoundEvent.Disconnected)
        assertEquals(TrackerSoundState.Idle, afterChime)

        // Explicit Stop returns to Idle
        val afterStop = TrackerSoundProtocol.nextState(st, SoundEvent.StopRequested)
        assertEquals(TrackerSoundState.Idle, afterStop)

        // Disconnecting while still connecting reports Move closer (CONNECTION_FAILED)
        val dropped = TrackerSoundProtocol.nextState(TrackerSoundState.Connecting, SoundEvent.Disconnected)
        assertEquals(TrackerSoundState.Error(TrackerSoundError.CONNECTION_FAILED), dropped)
        assertEquals("Move closer", (dropped as TrackerSoundState.Error).label)

        // Timeout reports Move closer
        val timedOut = TrackerSoundProtocol.nextState(
            TrackerSoundState.Connecting,
            SoundEvent.Failed(TrackerSoundError.TIMEOUT),
        )
        assertEquals("Move closer", (timedOut as TrackerSoundState.Error).label)

        // Rejected write reports Tag refused sound
        val rejected = TrackerSoundProtocol.nextState(
            TrackerSoundState.Connecting,
            SoundEvent.Failed(TrackerSoundError.WRITE_REJECTED),
        )
        assertEquals("Tag refused sound", (rejected as TrackerSoundState.Error).label)
    }

    @Test
    fun gattTimeoutIsTenSecondsAndLabelsAreConcise() {
        assertEquals(10_000L, TrackerSoundProtocol.GATT_TIMEOUT_MS)
        for (err in TrackerSoundError.entries) {
            val words = err.label.trim().split(Regex("\\s+"))
            assertTrue("Label too wordy: ${err.label}", words.size in 2..4)
        }
    }
}
