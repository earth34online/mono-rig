package com.monorig.app.domain.compatibility

import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CompatibilityIssue
import com.monorig.app.domain.model.CompatibilityReport
import com.monorig.app.domain.model.IssueSeverity
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.PowerSummary
import kotlin.math.ceil

class CompatibilityEngine {

    private val formFactorOrder = mapOf(
        "ITX" to 1,
        "MATX" to 2,
        "ATX" to 3,
        "EATX" to 4
    )

    fun evaluate(parts: List<BuildPart>): CompatibilityReport {
        val issues = mutableListOf<CompatibilityIssue>()

        val bundle = parts.firstOrNull { it.category == PartCategory.CPU_MB_BUNDLE }
        val cpu = bundle ?: parts.firstOrNull { it.category == PartCategory.CPU }
        val mb = bundle ?: parts.firstOrNull { it.category == PartCategory.MOTHERBOARD }
        val rams = parts.filter { it.category == PartCategory.RAM }
        val gpu = parts.firstOrNull { it.category == PartCategory.GPU }
        val psu = parts.firstOrNull { it.category == PartCategory.PSU }
        val pcCase = parts.firstOrNull { it.category == PartCategory.CASE }
        val cooler = parts.firstOrNull { it.category == PartCategory.COOLER }
        val ssds = parts.filter { it.category == PartCategory.SSD }
        val storageCount = parts.filter { it.category == PartCategory.SSD || it.category == PartCategory.HDD }
            .sumOf { it.quantity.coerceAtLeast(1) }

        // 1. CPU <-> Motherboard Socket & VRM
        if (cpu != null && mb != null && bundle == null) {
            val cpuSocket = cpu.specs.cpuSocket
            val mbSocket = mb.specs.mbSocket
            if (cpuSocket != null && mbSocket != null && cpuSocket != mbSocket) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "SOCKET_MISMATCH",
                    title = "CPU 与主板插槽不匹配",
                    detail = "CPU 为 $cpuSocket，主板为 $mbSocket，无法安装。"
                )
            }
            if ((cpu.specs.cpuTier == "HIGH" || cpu.specs.cpuTier == "FLAGSHIP") && mb.specs.mbVrmTier == "ENTRY") {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.WARNING,
                    code = "VRM_UNDERPOWERED",
                    title = "主板供电偏弱",
                    detail = "高功耗处理器搭配入门级 ${mb.specs.chipset ?: "主板"}，满载可能降频。"
                )
            }
        }

        // 2. Motherboard / CPU <-> RAM Generation & Slot count
        val mbMem = mb?.specs?.mbMemoryType
        val totalRamSticks = rams.sumOf { (it.specs.ramStickCount ?: 1) * it.quantity.coerceAtLeast(1) }
        for (ram in rams) {
            val ramType = ram.specs.ramType
            if (ramType != null && mbMem != null && ramType != mbMem) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "RAM_MB_MISMATCH",
                    title = "内存与主板代际冲突",
                    detail = "主板仅支持 $mbMem，当前所选内存为 $ramType。"
                )
            } else if (ramType != null && cpu != null && cpu.specs.cpuSupportedMemory.isNotEmpty() &&
                ramType !in cpu.specs.cpuSupportedMemory
            ) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "RAM_CPU_MISMATCH",
                    title = "内存与处理器不兼容",
                    detail = "${cpu.specs.cpuModel ?: "当前CPU"} 仅支持 ${cpu.specs.cpuSupportedMemory.joinToString("/")}，与 $ramType 冲突。"
                )
            }
        }
        val mbSlots = mb?.specs?.mbRamSlots
        if (mbSlots != null && totalRamSticks > mbSlots) {
            issues += CompatibilityIssue(
                severity = IssueSeverity.WARNING,
                code = "RAM_SLOT_EXCEEDED",
                title = "内存条数超出常见插槽数",
                detail = "当前共 $totalRamSticks 根内存，主板预计为 $mbSlots 槽，请核对主板规格。"
            )
        }

        // 3. Motherboard <-> Case Form Factor
        if (mb != null && pcCase != null) {
            val mbForm = mb.specs.mbFormFactor
            val supported = pcCase.specs.caseSupportedFormFactors
            if (mbForm != null && supported.isNotEmpty()) {
                val mbRank = formFactorOrder[mbForm] ?: 0
                val maxCaseRank = supported.maxOfOrNull { formFactorOrder[it] ?: 0 } ?: 0
                if (mbRank > maxCaseRank) {
                    issues += CompatibilityIssue(
                        severity = IssueSeverity.ERROR,
                        code = "CASE_MB_TOO_LARGE",
                        title = "主板尺寸超出机箱限制",
                        detail = "主板为 $mbForm，机箱仅支持 ${supported.joinToString("/")}。"
                    )
                }
            } else if (mbForm == "ATX" && supported.isEmpty()) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.WARNING,
                    code = "CASE_FORM_UNKNOWN",
                    title = "请核对机箱主板版型支持",
                    detail = "机箱标题未标注支持版型，需确认可装下 ATX 大板。"
                )
            }
        }

        // 4. GPU Length <-> Case
        if (gpu != null && pcCase != null) {
            val gpuLen = gpu.specs.gpuLengthMm
            val maxGpuLen = pcCase.specs.caseMaxGpuLengthMm
            if (gpuLen != null && maxGpuLen != null && gpuLen > maxGpuLen) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "GPU_TOO_LONG",
                    title = "显卡长度超出机箱限长",
                    detail = "显卡约 ${gpuLen}mm，机箱限长 ${maxGpuLen}mm。"
                )
            } else if (gpuLen != null && gpuLen >= 320 && maxGpuLen == null) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.WARNING,
                    code = "GPU_LENGTH_CHECK",
                    title = "长显卡需核对机箱限长",
                    detail = "${gpu.specs.gpuModel ?: "所选显卡"} 典型长度约 ${gpuLen}mm，机箱未标限长。"
                )
            }
        }

        // 5. Cooler <-> Case & CPU
        if (cooler != null && pcCase != null) {
            val rad = cooler.specs.coolerRadiatorMm
            val maxRad = pcCase.specs.caseMaxRadiatorMm
            if (rad != null && maxRad != null && rad > maxRad) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "RADIATOR_TOO_LARGE",
                    title = "水冷冷排超出机箱支持",
                    detail = "所选为 ${rad}mm 水冷，机箱仅支持至多 ${maxRad}mm。"
                )
            }
            val airH = cooler.specs.coolerHeightMm
            val maxAirH = pcCase.specs.caseMaxCoolerHeightMm
            if (airH != null && maxAirH != null && airH > maxAirH) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "COOLER_TOO_TALL",
                    title = "风冷高度超出机箱限高",
                    detail = "散热器高 ${airH}mm，机箱限高 ${maxAirH}mm。"
                )
            }
        }
        if (cpu != null && cooler != null && cpu.specs.cpuNeedsStrongCooler && !cooler.specs.coolerIsHighCapacity) {
            issues += CompatibilityIssue(
                severity = IssueSeverity.WARNING,
                code = "COOLER_CAPACITY_LOW",
                title = "散热规格可能偏弱",
                detail = "${cpu.specs.cpuModel ?: "当前CPU"} 发热量较高，建议搭配双塔风冷或 240/360 水冷。"
            )
        }

        // 6. SSD PCIe Gen <-> Motherboard
        val mbPcie = mb?.specs?.mbPcieGen
        if (mbPcie != null) {
            for (ssd in ssds) {
                val ssdGen = ssd.specs.ssdPcieGen
                if (ssdGen != null && ssdGen > mbPcie) {
                    issues += CompatibilityIssue(
                        severity = IssueSeverity.WARNING,
                        code = "SSD_PCIE_DOWNGRADE",
                        title = "固态硬盘将降速运行",
                        detail = "PCIe $ssdGen.0 固态插在 PCIe $mbPcie.0 主板可兼容使用，但速率受限。"
                    )
                }
            }
        }

        // 7. Power Estimation & PSU Validation
        val cpuWatts = cpu?.specs?.cpuPeakWatts ?: if (cpu != null) 110 else 0
        val gpuWatts = gpu?.specs?.gpuPeakWatts ?: if (gpu != null) 180 else 0
        val baseWatts = if (parts.isEmpty()) 0 else 70 + storageCount * 10
        val peakWatts = cpuWatts + gpuWatts + baseWatts
        val marginWatts = if (peakWatts == 0) 0 else (ceil((peakWatts * 1.25) / 50.0).toInt() * 50)
        val recommendedPsu = maxOf(marginWatts, gpu?.specs?.gpuRecommendedPsuWatts ?: 0)
        val selectedPsu = psu?.specs?.psuWatts

        if (psu != null && selectedPsu != null && peakWatts > 0) {
            if (selectedPsu < peakWatts) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.ERROR,
                    code = "PSU_INSUFFICIENT",
                    title = "电源额定功率不足",
                    detail = "整机估算峰值 ${peakWatts}W，当前电源仅 ${selectedPsu}W，建议至少 ${recommendedPsu}W。"
                )
            } else if (selectedPsu < recommendedPsu) {
                issues += CompatibilityIssue(
                    severity = IssueSeverity.WARNING,
                    code = "PSU_TIGHT_MARGIN",
                    title = "电源余量偏紧",
                    detail = "当前 ${selectedPsu}W 可点亮，但建议 ${recommendedPsu}W 以上以留足峰值余量。"
                )
            }
        }
        if (gpu != null && gpu.specs.gpuPrefersAtx3 && psu != null && !psu.specs.psuIsAtx3) {
            issues += CompatibilityIssue(
                severity = IssueSeverity.WARNING,
                code = "PSU_ATX3_RECOMMENDED",
                title = "建议选用 ATX 3.0/3.1 电源",
                detail = "${gpu.specs.gpuModel ?: "所选显卡"} 建议原生 12VHPWR/12V-2x6 接口以减少转接线隐患。"
            )
        }

        val sortedIssues = issues
            .distinctBy { it.code + it.detail }
            .sortedBy { if (it.severity == IssueSeverity.ERROR) 0 else 1 }

        return CompatibilityReport(
            issues = sortedIssues,
            power = PowerSummary(
                cpuWatts = cpuWatts,
                gpuWatts = gpuWatts,
                baseWatts = baseWatts,
                estimatedPeakWatts = peakWatts,
                recommendedPsuWatts = recommendedPsu,
                selectedPsuWatts = selectedPsu
            )
        )
    }
}
