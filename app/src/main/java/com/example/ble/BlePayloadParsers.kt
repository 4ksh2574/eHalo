package com.example.ble

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.pow

data class ParsedHeartRate(
    val bpm: Int,
    val sensorContactDetected: Boolean?,
    val energyExpendedKj: Int?,
)

data class ParsedSpO2(
    val spO2Percent: Int,
    val pulseRateBpm: Int?,
)

object BlePayloadParsers {

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { b -> "%02X".format(b.toInt() and 0xFF) }

    fun parseUtf8String(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val cleaned = bytes.takeWhile { it != 0.toByte() }.toByteArray()
        val text = String(cleaned, Charsets.UTF_8).trim()
        return text.ifEmpty { null }
    }

    /** Standard Bluetooth SIG Battery Level (0x2A19): single uint8 percentage 0..100 */
    fun parseBatteryLevel(bytes: ByteArray): Int? {
        if (bytes.isEmpty()) return null
        val value = bytes[0].toInt() and 0xFF
        return value.takeIf { it in 0..100 }
    }

    /**
     * Standard Bluetooth SIG Heart Rate Measurement (0x2A37).
     * Parses format flag, optional sensor contact bits, and optional energy expended.
     */
    fun parseHeartRateMeasurement(bytes: ByteArray): ParsedHeartRate? {
        if (bytes.size < 2) return null
        val flags = bytes[0].toInt() and 0xFF
        val isUint16 = (flags and 0x01) != 0
        val contactSupported = (flags and 0x04) != 0
        val contactDetected = if (contactSupported) (flags and 0x02) != 0 else null
        val hasEnergyExpended = (flags and 0x08) != 0

        var offset = 1
        val bpm = if (isUint16) {
            if (bytes.size < offset + 2) return null
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            v
        } else {
            val v = bytes[offset].toInt() and 0xFF
            offset += 1
            v
        }

        if (bpm !in 25..250) return null

        val energyKj = if (hasEnergyExpended && bytes.size >= offset + 2) {
            (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        } else {
            null
        }

        return ParsedHeartRate(
            bpm = bpm,
            sensorContactDetected = contactDetected,
            energyExpendedKj = energyKj,
        )
    }

    /**
     * Standard Bluetooth SIG Pulse Oximeter Spot-Check / Continuous (0x2A5E / 0x2A5F).
     * Layout: [Flags:1][SpO2 SFLOAT:2][PR SFLOAT:2][...]
     */
    fun parsePulseOximeter(bytes: ByteArray): ParsedSpO2? {
        if (bytes.size < 5) return null
        val spo2Raw = (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        val prRaw = (bytes[3].toInt() and 0xFF) or ((bytes[4].toInt() and 0xFF) shl 8)
        val spo2 = decodeSFloat(spo2Raw)?.toInt() ?: return null
        if (spo2 !in 50..100) return null
        val pr = decodeSFloat(prRaw)?.toInt()?.takeIf { it in 25..250 }
        return ParsedSpO2(spO2Percent = spo2, pulseRateBpm = pr)
    }

    /** IEEE-11073 16-bit SFLOAT decoder (used by Bluetooth Health Profiles). */
    fun decodeSFloat(raw: Int): Double? {
        // Special reserved values (NaN, NRes, +INF, -INF, RFU)
        if (raw == 0x07FF || raw == 0x0800 || raw == 0x07FE || raw == 0x0802 || raw == 0x0801) {
            return null
        }
        var mantissa = raw and 0x0FFF
        if (mantissa >= 0x0800) mantissa -= 0x1000
        var exponent = (raw shr 12) and 0x000F
        if (exponent >= 0x0008) exponent -= 0x0010
        return mantissa * 10.0.pow(exponent.toDouble())
    }

    /**
     * Encodes the current local wall-clock time as Bluetooth SIG Current Time (0x2A2B, 10 bytes).
     */
    fun encodeCurrentTime(
        epochMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): ByteArray {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val day = cal.get(Calendar.DAY_OF_MONTH) // 1..31
        val hour = cal.get(Calendar.HOUR_OF_DAY) // 0..23
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 0
        }
        val fractions256 = ((cal.get(Calendar.MILLISECOND) * 256) / 1000).coerceIn(0, 255)
        val adjustReason = 0x01 // Manual time update

        return ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(year.toShort())
            put(month.toByte())
            put(day.toByte())
            put(hour.toByte())
            put(minute.toByte())
            put(second.toByte())
            put(dow.toByte())
            put(fractions256.toByte())
            put(adjustReason.toByte())
        }.array()
    }

    fun parseCurrentTime(bytes: ByteArray): String? {
        if (bytes.size < 7) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val year = buf.short.toInt() and 0xFFFF
        val month = buf.get().toInt() and 0xFF
        val day = buf.get().toInt() and 0xFF
        val hour = buf.get().toInt() and 0xFF
        val minute = buf.get().toInt() and 0xFF
        val second = buf.get().toInt() and 0xFF
        if (year < 2000 || month !in 1..12 || day !in 1..31) return null
        return "%04d-%02d-%02d %02d:%02d:%02d".format(year, month, day, hour, minute, second)
    }

    fun decodeKnownCharacteristic(uuid: java.util.UUID, bytes: ByteArray): String? = when (uuid) {
        GattUuidRegistry.CHAR_BATTERY_LEVEL -> parseBatteryLevel(bytes)?.let { "$it%" }
        GattUuidRegistry.CHAR_HEART_RATE_MEASUREMENT -> parseHeartRateMeasurement(bytes)?.let {
            val contact = when (it.sensorContactDetected) {
                true -> " (on wrist)"
                false -> " (no contact)"
                null -> ""
            }
            "${it.bpm} bpm$contact"
        }
        GattUuidRegistry.CHAR_PLX_SPOT_CHECK,
        GattUuidRegistry.CHAR_PLX_CONTINUOUS,
        -> parsePulseOximeter(bytes)?.let { "${it.spO2Percent}% SpO2" }
        GattUuidRegistry.CHAR_CURRENT_TIME -> parseCurrentTime(bytes)
        GattUuidRegistry.CHAR_DEVICE_NAME,
        GattUuidRegistry.CHAR_MANUFACTURER_NAME,
        GattUuidRegistry.CHAR_MODEL_NUMBER,
        GattUuidRegistry.CHAR_SERIAL_NUMBER,
        GattUuidRegistry.CHAR_FIRMWARE_REV,
        GattUuidRegistry.CHAR_HARDWARE_REV,
        GattUuidRegistry.CHAR_SOFTWARE_REV,
        -> parseUtf8String(bytes)
        else -> {
            val ascii = parseUtf8String(bytes)
            if (ascii != null && ascii.all { it.code in 32..126 }) ascii else null
        }
    }
}
