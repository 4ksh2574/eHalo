package com.example.domain

import androidx.annotation.DrawableRes
import com.example.R

enum class WatchFaceCategory(val label: String) {
    ALL("All"),
    MINIMAL("Minimal"),
    ANALOG("Analog"),
    ATMOSPHERIC("Atmospheric"),
    CUSTOM("Custom"),
}

data class BuiltInWatchFace(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: WatchFaceCategory,
    @DrawableRes val previewRes: Int?,
    val accentHex: String,
    val styleTag: String,
    val resolutionSpec: String = "466 × 466 px · Round AMOLED",
    val isBuiltInCanvas: Boolean = false,
)

object WatchFaceCatalog {
    val builtInFaces: List<BuiltInWatchFace> = listOf(
        BuiltInWatchFace(
            id = "obsidian_chrono",
            name = "Obsidian Chrono",
            subtitle = "Precision graphite indices with teal baton hands",
            category = WatchFaceCategory.ANALOG,
            previewRes = R.drawable.img_face_obsidian,
            accentHex = "#2DD4BF",
            styleTag = "High-contrast analog",
        ),
        BuiltInWatchFace(
            id = "aurora_wave",
            name = "Aurora Borealis",
            subtitle = "Flowing emerald ribbons blended into true black",
            category = WatchFaceCategory.ATMOSPHERIC,
            previewRes = R.drawable.img_face_aurora,
            accentHex = "#34D399",
            styleTag = "AMOLED gradient",
        ),
        BuiltInWatchFace(
            id = "topo_pulse",
            name = "Topo Contour",
            subtitle = "Fine cyan-teal elevation lines on matte obsidian",
            category = WatchFaceCategory.MINIMAL,
            previewRes = R.drawable.img_face_topo,
            accentHex = "#14B8A6",
            styleTag = "Minimal terrain",
        ),
        BuiltInWatchFace(
            id = "halo_ring_minimal",
            name = "Halo Ring",
            subtitle = "Single-ring minimalist digital dial tuned for battery life",
            category = WatchFaceCategory.MINIMAL,
            previewRes = null,
            accentHex = "#2DD4BF",
            styleTag = "Low-power digital",
            isBuiltInCanvas = true,
        ),
    )
}
