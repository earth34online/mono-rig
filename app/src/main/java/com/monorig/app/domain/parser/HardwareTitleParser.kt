package com.monorig.app.domain.parser

import com.monorig.app.domain.model.ParsedHardwareSpecs
import com.monorig.app.domain.model.PartCategory

class HardwareTitleParser(private val catalog: HardwareSpecCatalog) {

    private val sortedCpuAliases: List<Pair<String, CpuSpecEntry>> = catalog.cpus
        .flatMap { entry -> entry.aliases.map { it.lowercase() to entry } }
        .sortedByDescending { it.first.length }

    private val sortedChipsets: List<ChipsetSpecEntry> = catalog.chipsets
        .sortedByDescending { it.code.length }

    private val sortedGpuAliases: List<Pair<String, GpuSpecEntry>> = catalog.gpus
        .flatMap { entry -> entry.aliases.map { it.lowercase() to entry } }
        .sortedByDescending { it.first.length }

    fun parse(category: PartCategory, title: String): ParsedHardwareSpecs {
        val norm = title.lowercase()
        return when (category) {
            PartCategory.CPU -> parseCpu(norm)
            PartCategory.MOTHERBOARD -> parseMotherboard(norm)
            PartCategory.CPU_MB_BUNDLE -> mergeBundle(parseCpu(norm), parseMotherboard(norm))
            PartCategory.RAM -> parseRam(norm)
            PartCategory.GPU -> parseGpu(norm)
            PartCategory.PSU -> parsePsu(norm)
            PartCategory.CASE -> parseCase(norm)
            PartCategory.COOLER -> parseCooler(norm)
            PartCategory.SSD -> parseSsd(norm)
            else -> ParsedHardwareSpecs()
        }
    }

    private fun parseCpu(norm: String): ParsedHardwareSpecs {
        val matched = sortedCpuAliases.firstOrNull { (alias, _) ->
            matchesModelToken(norm, alias)
        }?.second
        return if (matched != null) {
            ParsedHardwareSpecs(
                cpuModel = matched.model,
                cpuSocket = matched.socket,
                cpuSupportedMemory = matched.supportedMemory,
                cpuPeakWatts = matched.peakWatts,
                cpuTier = matched.tier,
                cpuNeedsStrongCooler = matched.needsStrongCooler
            )
        } else {
            val socket = when {
                norm.contains("lga1851") || norm.contains("1851") -> "LGA1851"
                norm.contains("lga1700") || norm.contains("1700") -> "LGA1700"
                norm.contains("am5") -> "AM5"
                norm.contains("am4") -> "AM4"
                else -> null
            }
            ParsedHardwareSpecs(cpuSocket = socket)
        }
    }

    private fun parseMotherboard(norm: String): ParsedHardwareSpecs {
        val chipset = sortedChipsets.firstOrNull { entry ->
            matchesChipsetToken(norm, entry.code.lowercase())
        }
        val explicitMem = detectMemoryType(norm)
        val memType = explicitMem ?: chipset?.defaultMemory?.takeUnless { it == "BOTH" }

        val formFactor = when {
            Regex("""\be-?atx\b""").containsMatchIn(norm) -> "EATX"
            Regex("""\b(?:m-?atx|micro-?atx)\b""").containsMatchIn(norm) ||
                Regex("""[a-z]\d{3}m(?![a-z0-9])""").containsMatchIn(norm) ||
                norm.contains("小板") -> "MATX"
            Regex("""\b(?:mini-?itx|itx)\b""").containsMatchIn(norm) ||
                Regex("""[a-z]\d{3}i(?![a-z0-9])""").containsMatchIn(norm) -> "ITX"
            Regex("""\batx\b""").containsMatchIn(norm) || norm.contains("大板") -> "ATX"
            else -> null
        }

        val ramSlots = when {
            formFactor == "ITX" || chipset?.code == "H610" || chipset?.code == "A520" -> 2
            else -> 4
        }

        val socket = chipset?.socket ?: when {
            norm.contains("lga1851") -> "LGA1851"
            norm.contains("lga1700") -> "LGA1700"
            norm.contains("am5") -> "AM5"
            norm.contains("am4") -> "AM4"
            else -> null
        }

        return ParsedHardwareSpecs(
            chipset = chipset?.code,
            mbSocket = socket,
            mbMemoryType = memType,
            mbFormFactor = formFactor,
            mbVrmTier = chipset?.vrmTier,
            mbPcieGen = chipset?.pcieGen,
            mbRamSlots = ramSlots
        )
    }

    private fun mergeBundle(cpu: ParsedHardwareSpecs, mb: ParsedHardwareSpecs): ParsedHardwareSpecs {
        return mb.copy(
            cpuModel = cpu.cpuModel,
            cpuSocket = cpu.cpuSocket ?: mb.mbSocket,
            cpuSupportedMemory = cpu.cpuSupportedMemory,
            cpuPeakWatts = cpu.cpuPeakWatts,
            cpuTier = cpu.cpuTier,
            cpuNeedsStrongCooler = cpu.cpuNeedsStrongCooler
        )
    }

    private fun parseRam(norm: String): ParsedHardwareSpecs {
        val ramType = detectMemoryType(norm)
        val kitRegex = Regex("""(\d+)\s*g[b]?\s*[*x×]\s*(\d)""")
        val kitMatch = kitRegex.find(norm)
        val (sticks, capGb) = if (kitMatch != null) {
            val perStick = kitMatch.groupValues[1].toIntOrNull()
            val count = kitMatch.groupValues[2].toIntOrNull()
            count to if (perStick != null && count != null) perStick * count else null
        } else {
            val count = when {
                norm.contains("套条") || norm.contains("2根") || norm.contains("两根") -> 2
                norm.contains("4根") -> 4
                else -> 1
            }
            val cap = Regex("""(\d{1,3})\s*g[b]?\b""").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            count to cap
        }
        return ParsedHardwareSpecs(
            ramType = ramType,
            ramStickCount = sticks,
            ramCapacityGb = capGb
        )
    }

    private fun parseGpu(norm: String): ParsedHardwareSpecs {
        val matched = sortedGpuAliases.firstOrNull { (alias, _) ->
            matchesModelToken(norm, alias)
        }?.second

        val explicitLen = Regex("""(?:显卡长|长度|长约?|len)\s*[:：]?\s*(\d{3})\s*mm""").find(norm)
            ?.groupValues?.get(1)?.toIntOrNull()

        return ParsedHardwareSpecs(
            gpuModel = matched?.model,
            gpuPeakWatts = matched?.peakWatts,
            gpuLengthMm = explicitLen ?: matched?.typicalLengthMm,
            gpuRecommendedPsuWatts = matched?.recommendedPsuWatts,
            gpuPrefersAtx3 = matched?.prefersAtx3 ?: false
        )
    }

    private fun parsePsu(norm: String): ParsedHardwareSpecs {
        val watts = Regex("""(\d{3,4})\s*[w瓦]""").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 250..2200 }
        val isAtx3 = norm.contains("atx3.0") || norm.contains("atx 3.0") ||
            norm.contains("atx3.1") || norm.contains("atx 3.1") ||
            norm.contains("pcie5") || norm.contains("pcie 5") ||
            norm.contains("12vhpwr") || norm.contains("12v-2x6")
        return ParsedHardwareSpecs(
            psuWatts = watts,
            psuIsAtx3 = isAtx3
        )
    }

    private fun parseCase(norm: String): ParsedHardwareSpecs {
        val forms = mutableListOf<String>()
        if (Regex("""\be-?atx\b""").containsMatchIn(norm)) {
            forms += listOf("EATX", "ATX", "MATX", "ITX")
        } else if (Regex("""\batx\b""").containsMatchIn(norm) && !Regex("""仅支持\s*m-?atx""").containsMatchIn(norm)) {
            forms += listOf("ATX", "MATX", "ITX")
        } else if (Regex("""\b(?:m-?atx|micro-?atx)\b""").containsMatchIn(norm) || norm.contains("海景房小机箱")) {
            forms += listOf("MATX", "ITX")
        } else if (Regex("""\b(?:mini-?itx|itx)\b""").containsMatchIn(norm)) {
            forms += listOf("ITX")
        }

        val maxGpu = Regex("""(?:显卡限长|支持显卡|限长)\s*[:：]?\s*(\d{3})\s*mm?""").find(norm)
            ?.groupValues?.get(1)?.toIntOrNull()
        val maxCooler = Regex("""(?:散热限高|风冷限高|限高)\s*[:：]?\s*(\d{3})\s*mm?""").find(norm)
            ?.groupValues?.get(1)?.toIntOrNull()
        val maxRad = when {
            norm.contains("420水冷") || norm.contains("支持420") -> 420
            norm.contains("360水冷") || norm.contains("支持360") || norm.contains("360冷排") -> 360
            norm.contains("280水冷") || norm.contains("支持280") -> 280
            norm.contains("240水冷") || norm.contains("支持240") || norm.contains("240冷排") -> 240
            norm.contains("120水冷") -> 120
            else -> null
        }

        return ParsedHardwareSpecs(
            caseSupportedFormFactors = forms.distinct(),
            caseMaxGpuLengthMm = maxGpu,
            caseMaxCoolerHeightMm = maxCooler,
            caseMaxRadiatorMm = maxRad
        )
    }

    private fun parseCooler(norm: String): ParsedHardwareSpecs {
        val isAio = norm.contains("水冷") || norm.contains("一体式") || norm.contains("冷排")
        val radiator = when {
            isAio && norm.contains("420") -> 420
            isAio && norm.contains("360") -> 360
            isAio && norm.contains("280") -> 280
            isAio && norm.contains("240") -> 240
            isAio && norm.contains("120") -> 120
            else -> null
        }
        val height = if (!isAio) {
            Regex("""(?:高度|高)\s*[:：]?\s*(\d{2,3})\s*mm""").find(norm)
                ?.groupValues?.get(1)?.toIntOrNull()
        } else null

        val highCapacity = (radiator != null && radiator >= 240) ||
            norm.contains("双塔") || norm.contains("6热管") || norm.contains("7热管") ||
            norm.contains("8热管") || norm.contains("霜塔") || norm.contains("阿萨辛") || norm.contains("fc140") ||
            norm.contains("pa120") || norm.contains("ps120")

        return ParsedHardwareSpecs(
            coolerType = if (isAio) "AIO" else "AIR",
            coolerHeightMm = height,
            coolerRadiatorMm = radiator,
            coolerIsHighCapacity = highCapacity
        )
    }

    private fun parseSsd(norm: String): ParsedHardwareSpecs {
        val gen = when {
            norm.contains("pcie 5.0") || norm.contains("pcie5.0") || norm.contains("gen5") -> 5
            norm.contains("pcie 4.0") || norm.contains("pcie4.0") || norm.contains("gen4") -> 4
            norm.contains("pcie 3.0") || norm.contains("pcie3.0") || norm.contains("gen3") -> 3
            else -> null
        }
        return ParsedHardwareSpecs(ssdPcieGen = gen)
    }

    private fun detectMemoryType(norm: String): String? {
        return when {
            norm.contains("ddr5") || Regex("""(?:^|[\s/\-+_(])d5(?:$|[\s/\-+_)])""").containsMatchIn(norm) -> "DDR5"
            norm.contains("ddr4") || Regex("""(?:^|[\s/\-+_(])d4(?:$|[\s/\-+_)])""").containsMatchIn(norm) -> "DDR4"
            else -> null
        }
    }

    private fun matchesChipsetToken(text: String, code: String): Boolean {
        val escaped = Regex.escape(code)
        val pattern = Regex("""(?<![a-z0-9])$escaped(?:[mi](?![a-z0-9])|(?![a-z0-9]))""")
        return pattern.containsMatchIn(text)
    }

    private fun matchesModelToken(text: String, alias: String): Boolean {
        val escaped = Regex.escape(alias)
        // Ensure we do not match inside another alphanumeric token (e.g. 5600 inside 5600MHz or 14600)
        val pattern = Regex("""(?<![a-z0-9])$escaped(?![a-z0-9])""")
        return pattern.containsMatchIn(text)
    }
}
