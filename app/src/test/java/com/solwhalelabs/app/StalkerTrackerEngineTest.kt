package com.solwhalelabs.app

import com.solwhalelabs.app.tools.tracker.ProximityBand
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.tools.tracker.TrackerBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StalkerTrackerEngineTest {

    private val feaaUuid = "0000feaa-0000-1000-8000-00805f9b34fb"

    @Test
    fun googleFmdnNormalMode0x40IsIgnored() {
        val normalAndroidFrame = "40" + "ab".repeat(20) + "00"
        assertFalse(StalkerTrackerClassifier.isFmdnEidFrame(normalAndroidFrame))
        val hit = StalkerTrackerClassifier.classify(
            name = null,
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf(feaaUuid),
            rssi = -58,
            deviceId = "AA:BB:CC:DD:EE:01",
            serviceDataHex = mapOf(feaaUuid to normalAndroidFrame),
        )
        assertNull(hit)
    }

    @Test
    fun googleFmdnSeparated0x41FrameIsDetectedAndDeduplicatedAcrossRotatingMacs() {
        val eid = "1234567890abcdef1234567890abcdef12345678"
        val utpFrame = "41" + eid + "00"
        assertTrue(StalkerTrackerClassifier.isFmdnEidFrame(utpFrame))

        val first = StalkerTrackerClassifier.classify(
            name = null,
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf(feaaUuid),
            rssi = -62,
            deviceId = "11:22:33:44:A4:3F",
            serviceDataHex = mapOf(feaaUuid to utpFrame),
        )
        val second = StalkerTrackerClassifier.classify(
            name = null,
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf(feaaUuid),
            rssi = -54,
            deviceId = "99:88:77:66:B2:10",
            serviceDataHex = mapOf(feaaUuid to utpFrame),
        )
        assertNotNull(first)
        assertNotNull(second)
        assertEquals(TrackerBrand.GOOGLE_FMDN, first!!.brand)
        assertEquals(first.dedupKey, second!!.dedupKey)
        assertEquals("11:22:33:44:A4:3F", first.bleAddress)
        assertEquals("99:88:77:66:B2:10", second.bleAddress)
        assertEquals("MEDIUM", first.proximity.shortTag)
        assertEquals("NEAR", second.proximity.shortTag)
    }

    @Test
    fun shortFmdn0x41FrameUnder22BytesIsIgnored() {
        val tooShort = "41" + "ab".repeat(15)
        assertFalse(StalkerTrackerClassifier.isFmdnEidFrame(tooShort))
        assertNull(
            StalkerTrackerClassifier.classify(
                name = null,
                manufacturerId = null,
                payloadHex = null,
                serviceUuids = listOf(feaaUuid),
                rssi = -60,
                deviceId = "AA:BB:CC:DD:EE:02",
                serviceDataHex = mapOf(feaaUuid to tooShort),
            ),
        )
    }

    @Test
    fun shortMacFormatsHardwareAddressCleanly() {
        assertEquals("··:A4:3F", StalkerTrackerClassifier.shortMac("11:22:33:44:a4:3f"))
        assertEquals("FAR", ProximityBand.FAR.shortTag)
    }
}
