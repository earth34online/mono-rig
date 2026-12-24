package com.monorig.app.domain.compatibility

import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CandidateCacheBundle
import com.monorig.app.domain.model.IssueSeverity
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.ShopTier
import com.monorig.app.domain.parser.HardwareSpecCatalog
import com.monorig.app.domain.parser.HardwareTitleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CompatibilityEngineTest {

    private val catalog = HardwareSpecCatalog.fromJson(File("src/main/assets/hardware_specs.json").readText())
    private val parser = HardwareTitleParser(catalog)
    private val engine = CompatibilityEngine()

    private fun part(category: PartCategory, title: String, qty: Int = 1): BuildPart = BuildPart(
        id = 1L,
        buildId = 1L,
        category = category,
        quantity = qty,
        isCustomLocked = false,
        skuId = "100001",
        title = title,
        imageUrl = null,
        priceCents = 100000,
        previousPriceCents = null,
        shopName = "京东自营",
        shopTier = ShopTier.JD_SELF,
        goodRatePercent = 99.0,
        commentCount = 10000,
        productUrl = null,
        specs = parser.parse(category, title),
        candidateCache = CandidateCacheBundle(),
        updatedAt = 0L
    )

    @Test
    fun detectsSocketMemoryCaseAndPowerConflicts() {
        val parts = listOf(
            part(PartCategory.CPU, "Intel i5-14600KF 盒装"),
            part(PartCategory.MOTHERBOARD, "华硕 TUF GAMING B650-PLUS WIFI ATX 主板"),
            part(PartCategory.RAM, "金百达 32G(16G*2) DDR4 3200"),
            part(PartCategory.GPU, "微星 RTX 4080 Super 魔龙 16G 显卡"),
            part(PartCategory.CASE, "乔思伯 D31 MATX 机箱 显卡限长320mm 支持240水冷"),
            part(PartCategory.COOLER, "瓦尔基里 A360 360水冷散热器"),
            part(PartCategory.PSU, "长城 500W 电源")
        )

        val report = engine.evaluate(parts)
        val errorCodes = report.issues.filter { it.severity == IssueSeverity.ERROR }.map { it.code }.toSet()

        assertTrue("SOCKET_MISMATCH" in errorCodes)
        assertTrue("RAM_MB_MISMATCH" in errorCodes)
        assertTrue("CASE_MB_TOO_LARGE" in errorCodes)
        assertTrue("GPU_TOO_LONG" in errorCodes)
        assertTrue("RADIATOR_TOO_LARGE" in errorCodes)
        assertTrue("PSU_INSUFFICIENT" in errorCodes)
    }

    @Test
    fun cleanCompatibleBundlePassesWithZeroErrors() {
        val parts = listOf(
            part(PartCategory.CPU_MB_BUNDLE, "AMD R7 7800X3D 搭 微星 B650M 迫击炮 WIFI 板U套装"),
            part(PartCategory.RAM, "宏碁掠夺者 32G(16G*2) DDR5 6000"),
            part(PartCategory.GPU, "七彩虹 RTX 4070 Super 12G 显卡"),
            part(PartCategory.SSD, "致态 TiPlus7100 2TB PCIe 4.0 固态硬盘"),
            part(PartCategory.CASE, "先马 MATX 机箱 显卡限长350mm 支持360水冷"),
            part(PartCategory.COOLER, "利民 PA120 SE 双塔风冷"),
            part(PartCategory.PSU, "海韵 750W 金牌全模组 ATX3.1 电源")
        )

        val report = engine.evaluate(parts)
        assertEquals(0, report.errorCount)
        assertTrue(report.power.estimatedPeakWatts in 350..450)
        assertTrue(report.power.recommendedPsuWatts >= 500)
    }
}
