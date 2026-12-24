package com.monorig.app.domain.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CpuSpecEntry(
    val model: String,
    val aliases: List<String>,
    val socket: String,
    val supportedMemory: List<String>,
    val peakWatts: Int,
    val tier: String,
    val needsStrongCooler: Boolean = false
)

@Serializable
data class ChipsetSpecEntry(
    val code: String,
    val socket: String,
    val defaultMemory: String,
    val vrmTier: String,
    val pcieGen: Int
)

@Serializable
data class GpuSpecEntry(
    val model: String,
    val aliases: List<String>,
    val peakWatts: Int,
    val recommendedPsuWatts: Int,
    val typicalLengthMm: Int,
    val prefersAtx3: Boolean = false
)

@Serializable
data class HardwareSpecCatalog(
    val version: String = "1.0",
    val cpus: List<CpuSpecEntry> = emptyList(),
    val chipsets: List<ChipsetSpecEntry> = emptyList(),
    val gpus: List<GpuSpecEntry> = emptyList()
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(rawJson: String): HardwareSpecCatalog =
            json.decodeFromString(serializer(), rawJson)
    }
}
