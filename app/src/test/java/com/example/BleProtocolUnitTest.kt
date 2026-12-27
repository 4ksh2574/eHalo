package com.example

import com.example.ble.BlePayloadParsers
import com.example.ble.GattUuidRegistry
import com.example.ble.HaloMatchConfidence
import com.example.ble.NoiseHaloClassifier
import com.example.ble.ProtocolTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import java.util.UUID

class BleProtocolUnitTest {

    @Test
    fun parseBatteryLevel_validAndInvalidBounds() {
        assertEquals(84, BlePayloadParsers.parseBatteryLevel(byteArrayOf(84)))
        assertEquals(0, BlePayloadParsers.parseBatteryLevel(byteArrayOf(0)))
        assertEquals(100, BlePayloadParsers.parseBatteryLevel(byteArrayOf(100)))
        assertNull(BlePayloadParsers.parseBatteryLevel(byteArrayOf(101.toByte())))
        assertNull(BlePayloadParsers.parseBatteryLevel(byteArrayOf()))
    }

    @Test
    fun parseHeartRate_uint8WithContactAndEnergy() {
        // flags = 0x0E => uint8 (0), contact detected & supported (0x06), energy expended (0x08)
        val payload = byteArrayOf(0x0E, 72, 0x20, 0x01)
        val hr = BlePayloadParsers.parseHeartRateMeasurement(payload)
        assertNotNull(hr)
        assertEquals(72, hr?.bpm)
        assertEquals(true, hr?.sensorContactDetected)
        assertEquals(0x0120, hr?.energyExpendedKj)
    }

    @Test
    fun parseHeartRate_uint16Format() {
        // flags = 0x01 => uint16 BPM little-endian (180 = 0xB4, 0x00)
        val payload = byteArrayOf(0x01, 0xB4.toByte(), 0x00)
        val hr = BlePayloadParsers.parseHeartRateMeasurement(payload)
        assertEquals(180, hr?.bpm)
        assertNull(hr?.sensorContactDetected)
    }

    @Test
    fun parsePulseOximeter_validAndNaN() {
        // SFLOAT 98 with exponent 0 => 0x0062, PR 70 => 0x0046
        val valid = byteArrayOf(0x00, 0x62, 0x00, 0x46, 0x00)
        val parsed = BlePayloadParsers.parsePulseOximeter(valid)
        assertEquals(98, parsed?.spO2Percent)
        assertEquals(70, parsed?.pulseRateBpm)

        // SFLOAT NaN = 0x07FF
        val nan = byteArrayOf(0x00, 0xFF.toByte(), 0x07, 0xFF.toByte(), 0x07)
        assertNull(BlePayloadParsers.parsePulseOximeter(nan))
    }

    @Test
    fun encodeAndParseCurrentTime_roundTrip() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2026-12-27 10:15:30 UTC
        val encoded = BlePayloadParsers.encodeCurrentTime(
            epochMillis = 1798366530000L,
            timeZone = utc,
        )
        assertEquals(10, encoded.size)
        val formatted = BlePayloadParsers.parseCurrentTime(encoded)
        assertEquals("2026-12-27 10:15:30", formatted)
    }

    @Test
    fun noiseHaloClassifier_doesNotMisidentifyRandomDevices() {
        val (haloMatch, _) = NoiseHaloClassifier.classify("NoiseFit Halo")
        assertEquals(HaloMatchConfidence.LIKELY_HALO, haloMatch)

        val (haloAlt, _) = NoiseHaloClassifier.classify("Halo_2F8A")
        assertEquals(HaloMatchConfidence.LIKELY_HALO, haloAlt)

        val (vendorMatch, _) = NoiseHaloClassifier.classify(
            deviceName = "Unknown",
            advertisedServices = listOf(GattUuidRegistry.SERVICE_HALO_REPORTED_VENDOR),
        )
        assertEquals(HaloMatchConfidence.LIKELY_HALO, vendorMatch)

        val (tvMatch, _) = NoiseHaloClassifier.classify("Samsung Smart TV")
        assertEquals(HaloMatchConfidence.OTHER_DEVICE, tvMatch)

        val (speakerMatch, _) = NoiseHaloClassifier.classify("JBL Flip 6")
        assertEquals(HaloMatchConfidence.OTHER_DEVICE, speakerMatch)
    }

    @Test
    fun gattRegistry_classifiesProtocolTiersProperly() {
        assertEquals(ProtocolTier.STANDARD_SIG, GattUuidRegistry.classifyUuid(GattUuidRegistry.SERVICE_BATTERY))
        assertEquals(ProtocolTier.STANDARD_SIG, GattUuidRegistry.classifyUuid(GattUuidRegistry.CHAR_HEART_RATE_MEASUREMENT))
        assertEquals(ProtocolTier.COMMUNITY_UNVERIFIED, GattUuidRegistry.classifyUuid(GattUuidRegistry.SERVICE_HALO_REPORTED_VENDOR))
        assertEquals(
            ProtocolTier.UNKNOWN_VENDOR,
            GattUuidRegistry.classifyUuid(UUID.fromString("abcdef01-1234-5678-90ab-abcdef012345")),
        )
        assertTrue(GattUuidRegistry.shortLabel(GattUuidRegistry.SERVICE_BATTERY) == "0x180F")
    }
}
