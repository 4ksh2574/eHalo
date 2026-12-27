package com.example.ble

import java.util.UUID

object NoiseHaloClassifier {

    private val strongNameKeywords = listOf("noisefit halo", "colorfit halo", "halo_")
    private val moderateNameKeywords = listOf("halo", "noisefit", "colorfit", "noise ", "rtl8763")

    fun classify(
        deviceName: String?,
        advertisedServices: List<UUID> = emptyList(),
        hasManufacturerRealtek: Boolean = false,
    ): Pair<HaloMatchConfidence, String> {
        val normalized = deviceName.orEmpty().trim().lowercase()

        if (advertisedServices.contains(GattUuidRegistry.SERVICE_HALO_REPORTED_VENDOR)) {
            return HaloMatchConfidence.LIKELY_HALO to "Advertises reported Halo vendor UUID"
        }

        if (strongNameKeywords.any { normalized.contains(it) }) {
            return HaloMatchConfidence.LIKELY_HALO to "Name matches NoiseFit Halo"
        }

        if (normalized == "halo" || normalized.startsWith("halo-") || normalized.startsWith("halo ")) {
            return HaloMatchConfidence.LIKELY_HALO to "Broadcast name starts with Halo"
        }

        if (moderateNameKeywords.any { normalized.contains(it) }) {
            return HaloMatchConfidence.POSSIBLE_WEARABLE to "Possible Noise / wearable match"
        }

        if (hasManufacturerRealtek) {
            return HaloMatchConfidence.POSSIBLE_WEARABLE to "Realtek chipset advertisement"
        }

        if (advertisedServices.contains(GattUuidRegistry.SERVICE_HEART_RATE) ||
            advertisedServices.contains(GattUuidRegistry.SERVICE_BATTERY)
        ) {
            return HaloMatchConfidence.POSSIBLE_WEARABLE to "Standard wearable GATT service"
        }

        return HaloMatchConfidence.OTHER_DEVICE to "No NoiseFit Halo signature detected"
    }
}
