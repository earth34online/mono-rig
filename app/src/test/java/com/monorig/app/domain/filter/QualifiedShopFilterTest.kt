package com.monorig.app.domain.filter

import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.RawJdCandidate
import com.monorig.app.domain.model.SearchSortMode
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ShopTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualifiedShopFilterTest {

    private val filter = QualifiedShopFilter()

    @Test
    fun filtersOutAccessoriesOutliersAndUnverifiedShops() {
        val raw = listOf(
            RawJdCandidate("1001", "RTX 4070 Super 显卡支架 铝合金", 2900, shopName = "京东自营", isSelfOperated = true),
            RawJdCandidate("1002", "RTX 4070 Super 显卡 定金专拍", 10000, shopName = "七彩虹官方旗舰店"),
            RawJdCandidate("1003", "七彩虹 RTX 4070 Super 12G 显卡", 489900, shopName = "七彩虹京东自营旗舰店", isSelfOperated = true, goodRatePercent = 99.0, commentCount = 50000),
            RawJdCandidate("1004", "微星 RTX 4070 Super 万图师 12G 显卡", 479900, shopName = "微星官方旗舰店", goodRatePercent = 98.5, commentCount = 8000),
            RawJdCandidate("1005", "映众 RTX 4070 Super 曜夜 12G 显卡", 469900, shopName = "老牌装机装配件数码店", goodRatePercent = 99.1, commentCount = 1200),
            RawJdCandidate("1006", "影驰 RTX 4070 Super 显卡", 449900, shopName = "三无新开数码小店", goodRatePercent = 92.0, commentCount = 15),
            RawJdCandidate("1007", "华硕 RTX 4070 Super 显卡 二手99新", 399900, shopName = "某高分老店", goodRatePercent = 99.0, commentCount = 900),
            RawJdCandidate("1008", "技嘉 RTX 4070 Super 显卡 附赠支架", 474900, shopName = "技嘉授权专卖店", goodRatePercent = 98.0, commentCount = 600)
        )

        val result = filter.filter(PartCategory.GPU, raw, ShopFilterConfig(sortMode = SearchSortMode.LOWEST_QUALIFIED))

        assertEquals(4, result.qualified.size)
        assertEquals("1005", result.qualified.first().skuId)
        assertEquals(ShopTier.TRUSTED_VETERAN, result.qualified.first().shopTier)
        assertTrue(result.qualified.any { it.skuId == "1008" }) // "附赠支架" must NOT be false-blocked
        assertEquals(4, result.rejected.size)
        assertTrue(result.rejected.any { it.skuId == "1001" })
        assertTrue(result.rejected.any { it.skuId == "1002" })
        assertTrue(result.rejected.any { it.skuId == "1006" })
        assertTrue(result.rejected.any { it.skuId == "1007" })
    }

    @Test
    fun jdSelfFirstModePrioritizesJdSelfOverCheaperOfficialStore() {
        val raw = listOf(
            RawJdCandidate("2001", "Intel i5-14600KF 盒装", 162900, shopName = "英特尔官方旗舰店", goodRatePercent = 99.0, commentCount = 5000),
            RawJdCandidate("2002", "Intel i5-14600KF 盒装", 169900, shopName = "Intel京东自营旗舰店", isSelfOperated = true, goodRatePercent = 99.0, commentCount = 100000)
        )

        val res = filter.filter(PartCategory.CPU, raw, ShopFilterConfig(sortMode = SearchSortMode.JD_SELF_FIRST))
        assertEquals("2002", res.qualified.first().skuId)
        assertEquals(ShopTier.JD_SELF, res.qualified.first().shopTier)
    }

    @Test
    fun outlierFilterCatchesSuspiciouslyCheapFakeListing() {
        val raw = listOf(
            RawJdCandidate("3001", "RTX 5070 12G 显卡", 499900, shopName = "华硕京东自营旗舰店", isSelfOperated = true),
            RawJdCandidate("3002", "RTX 5070 12G 显卡", 489900, shopName = "微星京东自营旗舰店", isSelfOperated = true),
            RawJdCandidate("3003", "RTX 5070 12G 显卡", 479900, shopName = "七彩虹官方旗舰店"),
            RawJdCandidate("3004", "RTX 5070 12G 显卡", 469900, shopName = "技嘉官方旗舰店"),
            RawJdCandidate("3005", "RTX 5070 12G 显卡", 59900, shopName = "某品牌专卖店") // outlier < 35% median
        )

        val res = filter.filter(PartCategory.GPU, raw, ShopFilterConfig())
        assertEquals(4, res.qualified.size)
        assertTrue(res.rejected.any { it.skuId == "3005" && it.rejectReason!!.contains("中位价") })
    }

    @Test
    fun bulkCpuFilterCanBeToggled() {
        val raw = listOf(
            RawJdCandidate("4001", "Intel i5-14600KF 散片 CPU", 139900, shopName = "老牌装机店", goodRatePercent = 99.2, commentCount = 5000)
        )
        val blocked = filter.filter(PartCategory.CPU, raw, ShopFilterConfig(allowBulkCpu = false))
        assertEquals(0, blocked.qualified.size)

        val allowed = filter.filter(PartCategory.CPU, raw, ShopFilterConfig(allowBulkCpu = true))
        assertEquals(1, allowed.qualified.size)
    }
}
