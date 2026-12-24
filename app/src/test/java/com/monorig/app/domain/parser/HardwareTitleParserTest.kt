package com.monorig.app.domain.parser

import com.monorig.app.domain.model.PartCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HardwareTitleParserTest {

    private fun loadCatalog(): HardwareSpecCatalog {
        val file = File("src/main/assets/hardware_specs.json")
        return HardwareSpecCatalog.fromJson(file.readText())
    }

    @Test
    fun parsesCpuMotherboardBundleBothSides() {
        val parser = HardwareTitleParser(loadCatalog())
        val specs = parser.parse(
            PartCategory.CPU_MB_BUNDLE,
            "Intel 酷睿 i5-14600KF 搭 微星 MAG B760M MORTAR WIFI II D5 迫击炮 板U套装"
        )
        assertEquals("Intel i5-14600KF", specs.cpuModel)
        assertEquals("LGA1700", specs.cpuSocket)
        assertEquals(185, specs.cpuPeakWatts)
        assertEquals("B760", specs.chipset)
        assertEquals("DDR5", specs.mbMemoryType)
        assertEquals("MATX", specs.mbFormFactor)
    }

    @Test
    fun parsesGpuPsuCaseAndRamCorrectly() {
        val parser = HardwareTitleParser(loadCatalog())

        val gpu = parser.parse(PartCategory.GPU, "七彩虹 RTX 4070 Ti Super Ultra W OC 16G")
        assertEquals("RTX 4070 Ti Super", gpu.gpuModel)
        assertEquals(285, gpu.gpuPeakWatts)
        assertTrue(gpu.gpuPrefersAtx3)

        val psu = parser.parse(PartCategory.PSU, "振华 LEADEX VII 850W 金牌全模组 ATX3.1 电源")
        assertEquals(850, psu.psuWatts)
        assertTrue(psu.psuIsAtx3)

        val pcCase = parser.parse(PartCategory.CASE, "乔思伯 D31 MATX 海景房机箱 显卡限长335mm 散热限高168mm 支持360水冷")
        assertEquals(listOf("MATX", "ITX"), pcCase.caseSupportedFormFactors)
        assertEquals(335, pcCase.caseMaxGpuLengthMm)
        assertEquals(168, pcCase.caseMaxCoolerHeightMm)
        assertEquals(360, pcCase.caseMaxRadiatorMm)

        val ram = parser.parse(PartCategory.RAM, "宏碁掠夺者 32G(16G×2) DDR5 6000 C30 台式机内存条")
        assertEquals("DDR5", ram.ramType)
        assertEquals(2, ram.ramStickCount)
        assertEquals(32, ram.ramCapacityGb)
    }
}
