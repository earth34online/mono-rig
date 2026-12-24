package com.monorig.app.domain.filter

import com.monorig.app.domain.model.CandidateCacheBundle
import com.monorig.app.domain.model.FilteredCandidate
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.RawJdCandidate
import com.monorig.app.domain.model.SearchSortMode
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ShopTier

class QualifiedShopFilter {

    private val universalBlockKeywords = listOf(
        "定金", "订金", "补差价", "补运费", "专拍", "运费险", "邮费",
        "空盒", "包装盒", "彩盒", "维修", "代修", "代装", "装机费", "租用", "租赁",
        "二手", "99新", "95新", "9成新", "准新", "官翻", "翻新", "盲盒", "夺宝", "抽奖", "样品"
    )

    private val categoryBlockKeywords: Map<PartCategory, List<String>> = mapOf(
        PartCategory.GPU to listOf(
            "支架", "支撑架", "延长线", "转接线", "竖装", "显卡坞", "扩展坞",
            "散热垫", "导热垫", "硅脂", "替换风扇", "散热风扇", "背板", "保护膜", "贴纸", "供电线"
        ),
        PartCategory.CPU to listOf(
            "开盖器", "防压", "扣具", "支架", "保护盖", "模型", "钥匙扣", "挂件", "散热膏", "硅脂", "主板电池"
        ),
        PartCategory.MOTHERBOARD to listOf(
            "挡板", "后挡板", "主板电池", "铜柱", "螺丝包", "诊断卡", "测试卡", "延长线", "开关线"
        ),
        PartCategory.CPU_MB_BUNDLE to listOf(
            "挡板", "防压", "扣具", "铜柱", "螺丝", "硅脂", "保护盖"
        ),
        PartCategory.RAM to listOf(
            "散热马甲", "导热垫", "测试卡", "保护壳", "假条", "发光条"
        ),
        PartCategory.SSD to listOf(
            "硬盘盒", "外置盒", "转接卡", "扩展卡", "散热片", "散热马甲", "导热垫", "螺丝", "收纳盒"
        ),
        PartCategory.PSU to listOf(
            "模组线", "延长线", "定制线", "电源线", "转接线", "测试仪", "防尘网"
        ),
        PartCategory.CASE to listOf(
            "防尘网", "螺丝", "束线带", "灯条", "贴纸", "手办", "显卡支架"
        ),
        PartCategory.COOLER to listOf(
            "扣具单独", "硅脂", "导热膏", "防尘网", "一分二", "集线器"
        )
    )

    private val officialShopTokens = listOf("官方旗舰店", "旗舰店", "授权专卖店", "品牌专卖店", "专卖店")
    private val suspiciousShopTokens = listOf("二手", "回收", "闲置", "维修", "个人", "代购")

    fun filter(
        category: PartCategory,
        rawCandidates: List<RawJdCandidate>,
        config: ShopFilterConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): CandidateCacheBundle {
        val preliminaryQualified = mutableListOf<FilteredCandidate>()
        val rejected = mutableListOf<FilteredCandidate>()

        for (raw in rawCandidates) {
            if (raw.priceCents <= 0L) {
                rejected += raw.toFiltered(ShopTier.REJECTED, nowMillis, "价格无效")
                continue
            }

            if (config.filterAccessoriesAndOutliers) {
                val blockedKeyword = findBlockedKeyword(category, raw.title, config.allowBulkCpu)
                if (blockedKeyword != null) {
                    rejected += raw.toFiltered(ShopTier.REJECTED, nowMillis, "命中过滤词：$blockedKeyword")
                    continue
                }
            }

            val (tier, reason) = classifyShop(raw, config)
            if (tier == ShopTier.REJECTED) {
                rejected += raw.toFiltered(ShopTier.REJECTED, nowMillis, reason)
            } else {
                preliminaryQualified += raw.toFiltered(tier, nowMillis, null)
            }
        }

        val medianPrice = computeMedianPrice(preliminaryQualified.map { it.priceCents })
        val finalQualified = mutableListOf<FilteredCandidate>()

        if (config.filterAccessoriesAndOutliers && preliminaryQualified.size >= 4 && medianPrice != null && medianPrice > 0) {
            val minAllowed = (medianPrice * 0.35).toLong()
            for (item in preliminaryQualified) {
                if (item.priceCents < minAllowed) {
                    rejected += item.copy(
                        shopTier = ShopTier.REJECTED,
                        rejectReason = "疑似非本体或定金（低于中位价35%）"
                    )
                } else {
                    finalQualified += item
                }
            }
        } else {
            finalQualified += preliminaryQualified
        }

        val sortedQualified = sortQualified(finalQualified, config.sortMode)
        return CandidateCacheBundle(
            qualified = sortedQualified,
            rejected = rejected.sortedBy { it.priceCents },
            medianPriceCents = medianPrice
        )
    }

    private fun findBlockedKeyword(category: PartCategory, title: String, allowBulkCpu: Boolean): String? {
        val lower = title.lowercase()
        for (kw in universalBlockKeywords) {
            if (lower.contains(kw)) return kw
        }
        if ((category == PartCategory.CPU || category == PartCategory.CPU_MB_BUNDLE) && !allowBulkCpu) {
            if (lower.contains("散片") || lower.contains("工包")) {
                return "散片/工包"
            }
        }
        val catKeywords = categoryBlockKeywords[category].orEmpty()
        for (kw in catKeywords) {
            if (lower.contains(kw)) {
                // Avoid false-blocking "送支架" or "含散热马甲" on genuine main parts
                if (kw == "支架" && (lower.contains("送支架") || lower.contains("附赠支架") || lower.contains("带支架"))) {
                    continue
                }
                if (kw == "散热马甲" && (lower.contains("马甲条") || lower.contains("带散热马甲"))) {
                    continue
                }
                if (kw == "散热片" && (lower.contains("带散热片") || lower.contains("含散热片") || lower.contains("散热片版"))) {
                    continue
                }
                return kw
            }
        }
        return null
    }

    private fun classifyShop(raw: RawJdCandidate, config: ShopFilterConfig): Pair<ShopTier, String?> {
        val shop = raw.shopName.trim()
        val shopLower = shop.lowercase()

        for (bad in suspiciousShopTokens) {
            if (shopLower.contains(bad)) {
                return ShopTier.REJECTED to "店铺风险词：$bad"
            }
        }

        val isJdSelf = raw.isSelfOperated || shop.contains("自营")
        if (isJdSelf) {
            return if (config.allowJdSelf) {
                ShopTier.JD_SELF to null
            } else {
                ShopTier.REJECTED to "已关闭京东自营筛选"
            }
        }

        val isOfficial = officialShopTokens.any { shop.contains(it) }
        if (isOfficial) {
            if (!config.allowBrandOfficial) {
                return ShopTier.REJECTED to "已关闭品牌官方/专卖筛选"
            }
            if (raw.goodRatePercent != null && raw.goodRatePercent < 97.0) {
                return ShopTier.REJECTED to "官方店好评率偏低（${raw.goodRatePercent}%）"
            }
            return ShopTier.BRAND_OFFICIAL to null
        }

        if (!config.allowTrustedVeteran) {
            return ShopTier.REJECTED to "已关闭第三方口碑老店"
        }

        val rate = raw.goodRatePercent
        val comments = raw.commentCount
        if (rate == null && comments == null) {
            return ShopTier.REJECTED to "第三方店铺缺少好评与销量数据"
        }
        if (rate != null && rate < config.minGoodRatePercent) {
            return ShopTier.REJECTED to "好评率低于 ${config.minGoodRatePercent}%"
        }
        if (comments == null || comments < config.minCommentCount) {
            return ShopTier.REJECTED to "评价数不足 ${config.minCommentCount}"
        }
        return ShopTier.TRUSTED_VETERAN to null
    }

    private fun sortQualified(items: List<FilteredCandidate>, mode: SearchSortMode): List<FilteredCandidate> {
        return when (mode) {
            SearchSortMode.LOWEST_QUALIFIED -> items.sortedWith(
                compareBy<FilteredCandidate> { it.priceCents }
                    .thenBy { tierRank(it.shopTier) }
            )
            SearchSortMode.JD_SELF_FIRST -> items.sortedWith(
                compareBy<FilteredCandidate> { it.shopTier != ShopTier.JD_SELF }
                    .thenBy { it.priceCents }
                    .thenBy { tierRank(it.shopTier) }
            )
        }
    }

    private fun tierRank(tier: ShopTier): Int = when (tier) {
        ShopTier.JD_SELF -> 0
        ShopTier.BRAND_OFFICIAL -> 1
        ShopTier.TRUSTED_VETERAN -> 2
        ShopTier.CUSTOM -> 3
        ShopTier.REJECTED -> 9
    }

    private fun computeMedianPrice(prices: List<Long>): Long? {
        if (prices.isEmpty()) return null
        val sorted = prices.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2L
        }
    }

    private fun RawJdCandidate.toFiltered(
        tier: ShopTier,
        nowMillis: Long,
        reason: String?
    ): FilteredCandidate = FilteredCandidate(
        skuId = skuId,
        title = title,
        priceCents = priceCents,
        imageUrl = imageUrl,
        shopName = shopName,
        shopTier = tier,
        goodRatePercent = goodRatePercent,
        commentCount = commentCount,
        productUrl = productUrl,
        fetchedAt = nowMillis,
        rejectReason = reason
    )
}
