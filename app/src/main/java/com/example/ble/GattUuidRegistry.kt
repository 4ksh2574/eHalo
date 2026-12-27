package com.example.ble

import java.util.UUID

enum class ProtocolTier {
    STANDARD_SIG,
    COMMUNITY_UNVERIFIED,
    UNKNOWN_VENDOR,
}

object GattUuidRegistry {

    // Client Characteristic Configuration Descriptor (standard Bluetooth SIG)
    val CCCD_DESCRIPTOR: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // Standard Bluetooth SIG Services
    val SERVICE_GENERIC_ACCESS: UUID = sig("1800")
    val SERVICE_GENERIC_ATTRIBUTE: UUID = sig("1801")
    val SERVICE_IMMEDIATE_ALERT: UUID = sig("1802")
    val SERVICE_CURRENT_TIME: UUID = sig("1805")
    val SERVICE_DEVICE_INFO: UUID = sig("180a")
    val SERVICE_HEART_RATE: UUID = sig("180d")
    val SERVICE_BATTERY: UUID = sig("180f")
    val SERVICE_RSC: UUID = sig("1814")
    val SERVICE_PULSE_OXIMETER: UUID = sig("1822")

    // Standard Bluetooth SIG Characteristics
    val CHAR_DEVICE_NAME: UUID = sig("2a00")
    val CHAR_ALERT_LEVEL: UUID = sig("2a06")
    val CHAR_BATTERY_LEVEL: UUID = sig("2a19")
    val CHAR_MODEL_NUMBER: UUID = sig("2a24")
    val CHAR_SERIAL_NUMBER: UUID = sig("2a25")
    val CHAR_FIRMWARE_REV: UUID = sig("2a26")
    val CHAR_HARDWARE_REV: UUID = sig("2a27")
    val CHAR_SOFTWARE_REV: UUID = sig("2a28")
    val CHAR_MANUFACTURER_NAME: UUID = sig("2a29")
    val CHAR_CURRENT_TIME: UUID = sig("2a2b")
    val CHAR_HEART_RATE_MEASUREMENT: UUID = sig("2a37")
    val CHAR_RSC_MEASUREMENT: UUID = sig("2a53")
    val CHAR_PLX_SPOT_CHECK: UUID = sig("2a5e")
    val CHAR_PLX_CONTINUOUS: UUID = sig("2a5f")

    // Community-reported NoiseFit Halo custom GATT UUIDs (UNVERIFIED against live firmware;
    // discovered read-only without guessing proprietary opcodes or watch-face transfer frames).
    val SERVICE_HALO_REPORTED_VENDOR: UUID =
        UUID.fromString("16186f00-0000-1000-8000-00807f9b34fb")
    val CHAR_HALO_REPORTED_DATA_STREAM: UUID =
        UUID.fromString("16186f01-0000-1000-8000-00807f9b34fb")
    val CHAR_HALO_REPORTED_COMMAND: UUID =
        UUID.fromString("16186f02-0000-1000-8000-00807f9b34fb")

    // Alternate Realtek / vendor base prefix checks for classification hints only
    val REALTEK_OTA_PREFIX = "0000d0ff"
    val REALTEK_VENDOR_PREFIX = "00006287"

    private val serviceNames = mapOf(
        SERVICE_GENERIC_ACCESS to "Generic Access",
        SERVICE_GENERIC_ATTRIBUTE to "Generic Attribute",
        SERVICE_IMMEDIATE_ALERT to "Immediate Alert",
        SERVICE_CURRENT_TIME to "Current Time Service",
        SERVICE_DEVICE_INFO to "Device Information",
        SERVICE_HEART_RATE to "Heart Rate Service",
        SERVICE_BATTERY to "Battery Service",
        SERVICE_RSC to "Running Speed & Cadence",
        SERVICE_PULSE_OXIMETER to "Pulse Oximeter (SpO2)",
        SERVICE_HALO_REPORTED_VENDOR to "NoiseFit Halo Vendor (Unverified)",
    )

    private val characteristicNames = mapOf(
        CHAR_DEVICE_NAME to "Device Name",
        CHAR_ALERT_LEVEL to "Alert Level",
        CHAR_BATTERY_LEVEL to "Battery Level",
        CHAR_MODEL_NUMBER to "Model Number",
        CHAR_SERIAL_NUMBER to "Serial Number",
        CHAR_FIRMWARE_REV to "Firmware Revision",
        CHAR_HARDWARE_REV to "Hardware Revision",
        CHAR_SOFTWARE_REV to "Software Revision",
        CHAR_MANUFACTURER_NAME to "Manufacturer Name",
        CHAR_CURRENT_TIME to "Current Time",
        CHAR_HEART_RATE_MEASUREMENT to "Heart Rate Measurement",
        CHAR_RSC_MEASUREMENT to "RSC Measurement",
        CHAR_PLX_SPOT_CHECK to "PLX Spot-Check (SpO2)",
        CHAR_PLX_CONTINUOUS to "PLX Continuous (SpO2)",
        CHAR_HALO_REPORTED_DATA_STREAM to "Vendor Data Stream (Unverified)",
        CHAR_HALO_REPORTED_COMMAND to "Vendor Command Channel (Unverified)",
    )

    private fun sig(shortHex: String): UUID =
        UUID.fromString("0000${shortHex.lowercase()}-0000-1000-8000-00805f9b34fb")

    fun serviceName(uuid: UUID): String = serviceNames[uuid] ?: "Custom Service"

    fun characteristicName(uuid: UUID): String =
        characteristicNames[uuid] ?: "Custom Characteristic"

    fun classifyUuid(uuid: UUID): ProtocolTier {
        val text = uuid.toString().lowercase()
        return when {
            uuid == SERVICE_HALO_REPORTED_VENDOR ||
                uuid == CHAR_HALO_REPORTED_DATA_STREAM ||
                uuid == CHAR_HALO_REPORTED_COMMAND -> ProtocolTier.COMMUNITY_UNVERIFIED
            text.endsWith("-0000-1000-8000-00805f9b34fb") -> ProtocolTier.STANDARD_SIG
            else -> ProtocolTier.UNKNOWN_VENDOR
        }
    }

    fun shortLabel(uuid: UUID): String {
        val text = uuid.toString().lowercase()
        return if (text.endsWith("-0000-1000-8000-00805f9b34fb") && text.startsWith("0000")) {
            "0x${text.substring(4, 8).uppercase()}"
        } else {
            text.take(8).uppercase() + "…"
        }
    }
}
