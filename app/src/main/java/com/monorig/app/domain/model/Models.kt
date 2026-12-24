package com.monorig.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class PartCategory(
    val shortCode: String,
    val displayName: String,
    val isCore: Boolean
) {
    CPU("CPU", "处理器", true),
    MOTHERBOARD("MB", "主板", true),
    CPU_MB_BUNDLE("板U", "板U套装", false),
    RAM("RAM", "内存", true),
    GPU("GPU", "显卡", true),
    SSD("SSD", "固态硬盘", true),
    PSU("PSU", "电源", true),
    CASE("CASE", "机箱", true),
    COOLER("COOL", "散热器", true),
    HDD("HDD", "机械硬盘", false),
    FAN("FAN", "风扇", false),
    MONITOR("MON", "显示器", false),
    PERIPHERAL("EXT", "外设", false);

    companion object {
        fun coreSlots(useBundle: Boolean): List<PartCategory> = if (useBundle) {
            listOf(CPU_MB_BUNDLE, RAM, GPU, SSD, PSU, CASE, COOLER)
        } else {
            listOf(CPU, MOTHERBOARD, RAM, GPU, SSD, PSU, CASE, COOLER)
        }

        val optionalCategories: List<PartCategory> = listOf(HDD, FAN, MONITOR, PERIPHERAL)
    }
}

@Serializable
enum class ShopTier(val label: String) {
    JD_SELF("京东自营"),
    BRAND_OFFICIAL("品牌官方"),
    TRUSTED_VETERAN("口碑老店"),
    CUSTOM("自备"),
    REJECTED("已拦截")
}

@Serializable
enum class SearchSortMode(val label: String) {
    LOWEST_QUALIFIED("最低价"),
    JD_SELF_FIRST("自营优先")
}

@Serializable
data class RawJdCandidate(
    val skuId: String,
    val title: String,
    val priceCents: Long,
    val imageUrl: String = "",
    val shopName: String = "",
    val isSelfOperated: Boolean = false,
    val goodRatePercent: Double? = null,
    val commentCount: Int? = null,
    val productUrl: String = ""
)

@Serializable
data class FilteredCandidate(
    val skuId: String,
    val title: String,
    val priceCents: Long,
    val imageUrl: String = "",
    val shopName: String = "",
    val shopTier: ShopTier,
    val goodRatePercent: Double? = null,
    val commentCount: Int? = null,
    val productUrl: String = "",
    val fetchedAt: Long = 0L,
    val rejectReason: String? = null
)

@Serializable
data class CandidateCacheBundle(
    val qualified: List<FilteredCandidate> = emptyList(),
    val rejected: List<FilteredCandidate> = emptyList(),
    val medianPriceCents: Long? = null
)

@Serializable
data class ShopFilterConfig(
    val allowJdSelf: Boolean = true,
    val allowBrandOfficial: Boolean = true,
    val allowTrustedVeteran: Boolean = true,
    val minGoodRatePercent: Double = 98.0,
    val minCommentCount: Int = 200,
    val filterAccessoriesAndOutliers: Boolean = true,
    val allowBulkCpu: Boolean = false,
    val sortMode: SearchSortMode = SearchSortMode.LOWEST_QUALIFIED
)

@Serializable
data class ParsedHardwareSpecs(
    val cpuModel: String? = null,
    val cpuSocket: String? = null,
    val cpuSupportedMemory: List<String> = emptyList(),
    val cpuPeakWatts: Int? = null,
    val cpuTier: String? = null,
    val cpuNeedsStrongCooler: Boolean = false,

    val chipset: String? = null,
    val mbSocket: String? = null,
    val mbMemoryType: String? = null,
    val mbFormFactor: String? = null,
    val mbVrmTier: String? = null,
    val mbPcieGen: Int? = null,
    val mbRamSlots: Int? = null,

    val ramType: String? = null,
    val ramStickCount: Int? = null,
    val ramCapacityGb: Int? = null,

    val gpuModel: String? = null,
    val gpuPeakWatts: Int? = null,
    val gpuLengthMm: Int? = null,
    val gpuRecommendedPsuWatts: Int? = null,
    val gpuPrefersAtx3: Boolean = false,

    val psuWatts: Int? = null,
    val psuIsAtx3: Boolean = false,

    val caseSupportedFormFactors: List<String> = emptyList(),
    val caseMaxGpuLengthMm: Int? = null,
    val caseMaxCoolerHeightMm: Int? = null,
    val caseMaxRadiatorMm: Int? = null,

    val coolerType: String? = null,
    val coolerHeightMm: Int? = null,
    val coolerRadiatorMm: Int? = null,
    val coolerIsHighCapacity: Boolean = false,

    val ssdPcieGen: Int? = null
)

enum class IssueSeverity {
    ERROR,
    WARNING
}

data class CompatibilityIssue(
    val severity: IssueSeverity,
    val code: String,
    val title: String,
    val detail: String
)

data class PowerSummary(
    val cpuWatts: Int,
    val gpuWatts: Int,
    val baseWatts: Int,
    val estimatedPeakWatts: Int,
    val recommendedPsuWatts: Int,
    val selectedPsuWatts: Int?
)

data class CompatibilityReport(
    val issues: List<CompatibilityIssue>,
    val power: PowerSummary
) {
    val errorCount: Int get() = issues.count { it.severity == IssueSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == IssueSeverity.WARNING }
}

data class PcBuild(
    val id: Long,
    val name: String,
    val budgetCents: Long?,
    val useCpuMbBundle: Boolean,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class BuildPart(
    val id: Long,
    val buildId: Long,
    val category: PartCategory,
    val quantity: Int,
    val isCustomLocked: Boolean,
    val skuId: String?,
    val title: String,
    val imageUrl: String?,
    val priceCents: Long,
    val previousPriceCents: Long?,
    val shopName: String,
    val shopTier: ShopTier,
    val goodRatePercent: Double?,
    val commentCount: Int?,
    val productUrl: String?,
    val specs: ParsedHardwareSpecs,
    val candidateCache: CandidateCacheBundle,
    val updatedAt: Long
) {
    val lineTotalCents: Long get() = priceCents * quantity.coerceAtLeast(1)
    val deltaCents: Long? get() = previousPriceCents?.let { priceCents - it }
}

data class PricePoint(
    val skuId: String,
    val priceCents: Long,
    val shopName: String,
    val recordedAt: Long
)

enum class ThemeMode(val label: String) {
    LIGHT("纯白"),
    DARK("纯黑"),
    SYSTEM("跟随系统")
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val strictMonochrome: Boolean = false,
    val shopFilter: ShopFilterConfig = ShopFilterConfig()
)
