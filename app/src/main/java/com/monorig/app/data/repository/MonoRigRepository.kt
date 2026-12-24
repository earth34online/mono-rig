package com.monorig.app.data.repository

import com.monorig.app.data.jd.JdDetailSnapshot
import com.monorig.app.data.jd.JdScraperController
import com.monorig.app.data.jd.JdSearchResult
import com.monorig.app.data.local.MonoRigDatabase
import com.monorig.app.data.local.PreferencesStore
import com.monorig.app.domain.compatibility.CompatibilityEngine
import com.monorig.app.domain.filter.QualifiedShopFilter
import com.monorig.app.domain.model.AppPreferences
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CandidateCacheBundle
import com.monorig.app.domain.model.CompatibilityReport
import com.monorig.app.domain.model.FilteredCandidate
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.PcBuild
import com.monorig.app.domain.model.PricePoint
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ShopTier
import com.monorig.app.domain.parser.HardwareTitleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.random.Random

data class BuildStateSnapshot(
    val builds: List<PcBuild> = emptyList(),
    val activeBuild: PcBuild? = null,
    val activeParts: List<BuildPart> = emptyList(),
    val allPartsByBuild: Map<Long, List<BuildPart>> = emptyMap(),
    val compatibilityReport: CompatibilityReport = CompatibilityEngine().evaluate(emptyList())
)

sealed interface QuickSearchOutcome {
    data class AutoFilled(val part: BuildPart, val bundle: CandidateCacheBundle) : QuickSearchOutcome
    data class NoQualifiedFound(val bundle: CandidateCacheBundle) : QuickSearchOutcome
    data class Failed(val message: String) : QuickSearchOutcome
}

data class RefreshAllProgress(
    val running: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentTitle: String = "",
    val totalDeltaCents: Long = 0L
)

class MonoRigRepository(
    private val db: MonoRigDatabase,
    private val prefsStore: PreferencesStore,
    private val scraper: JdScraperController,
    private val shopFilter: QualifiedShopFilter,
    private val titleParser: HardwareTitleParser,
    private val compatibilityEngine: CompatibilityEngine
) {
    val preferences: StateFlow<AppPreferences> = prefsStore.preferences

    private val _state = MutableStateFlow(BuildStateSnapshot())
    val state: StateFlow<BuildStateSnapshot> = _state.asStateFlow()

    private val _refreshProgress = MutableStateFlow(RefreshAllProgress())
    val refreshProgress: StateFlow<RefreshAllProgress> = _refreshProgress.asStateFlow()

    suspend fun reload() = withContext(Dispatchers.IO) {
        var builds = db.getAllBuilds()
        if (builds.isEmpty()) {
            db.insertBuild("默认配置", null, false)
            builds = db.getAllBuilds()
        }
        val savedActiveId = prefsStore.getActiveBuildId()
        val active = builds.firstOrNull { it.id == savedActiveId } ?: builds.first()
        if (active.id != savedActiveId) {
            prefsStore.setActiveBuildId(active.id)
        }
        val allParts = db.getAllPartsMap()
        val activeParts = allParts[active.id].orEmpty()
        val report = compatibilityEngine.evaluate(activeParts)
        _state.value = BuildStateSnapshot(
            builds = builds,
            activeBuild = active,
            activeParts = activeParts,
            allPartsByBuild = allParts,
            compatibilityReport = report
        )
    }

    suspend fun selectBuild(buildId: Long) {
        prefsStore.setActiveBuildId(buildId)
        reload()
    }

    suspend fun createBuild(name: String, budgetCents: Long?): Long {
        val id = withContext(Dispatchers.IO) {
            db.insertBuild(name.trim().ifBlank { "新配置" }, budgetCents, false)
        }
        prefsStore.setActiveBuildId(id)
        reload()
        return id
    }

    suspend fun renameBuild(buildId: Long, newName: String) {
        withContext(Dispatchers.IO) { db.updateBuild(buildId, name = newName.trim()) }
        reload()
    }

    suspend fun updateBudget(buildId: Long, budgetCents: Long?) {
        withContext(Dispatchers.IO) {
            db.updateBuild(buildId, budgetCents = budgetCents, clearBudget = budgetCents == null)
        }
        reload()
    }

    suspend fun toggleCpuMbBundle(buildId: Long, useBundle: Boolean) {
        withContext(Dispatchers.IO) {
            db.updateBuild(buildId, useBundle = useBundle)
        }
        reload()
    }

    suspend fun duplicateBuild(sourceId: Long, newName: String) {
        val id = withContext(Dispatchers.IO) { db.duplicateBuild(sourceId, newName) }
        if (id > 0) prefsStore.setActiveBuildId(id)
        reload()
    }

    suspend fun deleteBuild(buildId: Long) {
        withContext(Dispatchers.IO) { db.deleteBuild(buildId) }
        reload()
    }

    suspend fun quickSearchAndFill(
        buildId: Long,
        category: PartCategory,
        keyword: String,
        filterConfig: ShopFilterConfig,
        existingPartId: Long = 0L
    ): QuickSearchOutcome {
        return when (val res = scraper.search(keyword)) {
            is JdSearchResult.Error -> QuickSearchOutcome.Failed(res.message)
            is JdSearchResult.Success -> {
                val bundle = shopFilter.filter(category, res.candidates, filterConfig)
                val best = bundle.qualified.firstOrNull()
                    ?: return QuickSearchOutcome.NoQualifiedFound(bundle)
                val savedPart = applyCandidate(buildId, category, best, bundle, existingPartId)
                QuickSearchOutcome.AutoFilled(savedPart, bundle)
            }
        }
    }

    suspend fun applyCandidate(
        buildId: Long,
        category: PartCategory,
        candidate: FilteredCandidate,
        cacheBundle: CandidateCacheBundle,
        existingPartId: Long = 0L
    ): BuildPart {
        val specs = titleParser.parse(category, candidate.title)
        val replaceSingle = existingPartId == 0L && isSingleSlot(category)
        val now = System.currentTimeMillis()
        val prevPrice = withContext(Dispatchers.IO) {
            db.getPriceHistory(candidate.skuId).lastOrNull()?.priceCents
        }
        val part = BuildPart(
            id = existingPartId,
            buildId = buildId,
            category = category,
            quantity = 1,
            isCustomLocked = false,
            skuId = candidate.skuId,
            title = candidate.title,
            imageUrl = candidate.imageUrl.ifBlank { null },
            priceCents = candidate.priceCents,
            previousPriceCents = prevPrice,
            shopName = candidate.shopName,
            shopTier = candidate.shopTier,
            goodRatePercent = candidate.goodRatePercent,
            commentCount = candidate.commentCount,
            productUrl = candidate.productUrl.ifBlank { null },
            specs = specs,
            candidateCache = cacheBundle,
            updatedAt = now
        )
        val id = withContext(Dispatchers.IO) {
            val insertedId = db.upsertPart(part, replaceSingleSlot = replaceSingle)
            db.recordPricePoint(candidate.skuId, candidate.priceCents, candidate.shopName, now)
            insertedId
        }
        reload()
        return part.copy(id = id)
    }

    suspend fun switchCachedCandidate(part: BuildPart, candidate: FilteredCandidate) {
        val specs = titleParser.parse(part.category, candidate.title)
        val now = System.currentTimeMillis()
        val updated = part.copy(
            skuId = candidate.skuId,
            title = candidate.title,
            imageUrl = candidate.imageUrl.ifBlank { null },
            previousPriceCents = part.priceCents,
            priceCents = candidate.priceCents,
            shopName = candidate.shopName,
            shopTier = candidate.shopTier,
            goodRatePercent = candidate.goodRatePercent,
            commentCount = candidate.commentCount,
            productUrl = candidate.productUrl.ifBlank { null },
            specs = specs,
            isCustomLocked = false,
            updatedAt = now
        )
        withContext(Dispatchers.IO) {
            db.upsertPart(updated, replaceSingleSlot = false)
            db.recordPricePoint(candidate.skuId, candidate.priceCents, candidate.shopName, now)
        }
        reload()
    }

    suspend fun addCustomPart(
        buildId: Long,
        category: PartCategory,
        title: String,
        priceCents: Long,
        shopName: String = "自备配件"
    ) {
        val specs = titleParser.parse(category, title)
        val part = BuildPart(
            id = 0L,
            buildId = buildId,
            category = category,
            quantity = 1,
            isCustomLocked = true,
            skuId = null,
            title = title.trim(),
            imageUrl = null,
            priceCents = priceCents.coerceAtLeast(0L),
            previousPriceCents = null,
            shopName = shopName.ifBlank { "自备" },
            shopTier = ShopTier.CUSTOM,
            goodRatePercent = null,
            commentCount = null,
            productUrl = null,
            specs = specs,
            candidateCache = CandidateCacheBundle(),
            updatedAt = System.currentTimeMillis()
        )
        withContext(Dispatchers.IO) {
            db.upsertPart(part, replaceSingleSlot = isSingleSlot(category))
        }
        reload()
    }

    suspend fun adjustPartQuantity(part: BuildPart, delta: Int) {
        val target = (part.quantity + delta).coerceIn(1, 99)
        if (target == part.quantity) return
        withContext(Dispatchers.IO) { db.updatePartQuantity(part.id, target) }
        reload()
    }

    suspend fun togglePartLock(part: BuildPart) {
        withContext(Dispatchers.IO) { db.updatePartLock(part.id, !part.isCustomLocked) }
        reload()
    }

    suspend fun deletePart(partId: Long) {
        withContext(Dispatchers.IO) { db.deletePart(partId) }
        reload()
    }

    suspend fun refreshSinglePart(part: BuildPart): Boolean {
        val sku = part.skuId?.takeIf { it.all(Char::isDigit) && it.length >= 6 } ?: return false
        val detail = scraper.fetchItemDetail(sku) ?: return false
        applyDetailUpdate(part, detail)
        reload()
        return true
    }

    suspend fun refreshActiveBuildPrices(): Long {
        val targets = _state.value.activeParts.filter {
            !it.isCustomLocked && !it.skuId.isNullOrBlank() && it.skuId.all(Char::isDigit)
        }
        if (targets.isEmpty()) return 0L

        var totalDelta = 0L
        _refreshProgress.value = RefreshAllProgress(running = true, currentIndex = 0, totalCount = targets.size)
        try {
            for ((idx, part) in targets.withIndex()) {
                _refreshProgress.value = RefreshAllProgress(
                    running = true,
                    currentIndex = idx + 1,
                    totalCount = targets.size,
                    currentTitle = part.title,
                    totalDeltaCents = totalDelta
                )
                val sku = part.skuId ?: continue
                val detail = scraper.fetchItemDetail(sku)
                if (detail != null && detail.priceCents > 0L) {
                    totalDelta += (detail.priceCents - part.priceCents) * part.quantity
                    applyDetailUpdate(part, detail)
                }
                if (idx < targets.lastIndex) {
                    delay(Random.nextLong(1400L, 2300L))
                }
            }
            reload()
        } finally {
            _refreshProgress.value = RefreshAllProgress(running = false, totalDeltaCents = totalDelta)
        }
        return totalDelta
    }

    private suspend fun applyDetailUpdate(part: BuildPart, detail: JdDetailSnapshot) {
        val now = System.currentTimeMillis()
        val updated = part.copy(
            previousPriceCents = part.priceCents,
            priceCents = detail.priceCents,
            imageUrl = detail.imageUrl.ifBlank { part.imageUrl },
            goodRatePercent = detail.goodRatePercent ?: part.goodRatePercent,
            commentCount = detail.commentCount ?: part.commentCount,
            updatedAt = now
        )
        withContext(Dispatchers.IO) {
            db.upsertPart(updated, replaceSingleSlot = false)
            part.skuId?.let { db.recordPricePoint(it, detail.priceCents, updated.shopName, now) }
        }
    }

    suspend fun getPriceHistory(skuId: String?): List<PricePoint> {
        if (skuId.isNullOrBlank()) return emptyList()
        return withContext(Dispatchers.IO) { db.getPriceHistory(skuId) }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        prefsStore.updatePreferences(transform)
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) { db.exportBackupJson() }

    suspend fun importBackupJson(raw: String): Int {
        val count = withContext(Dispatchers.IO) { db.importBackupJson(raw) }
        reload()
        return count
    }

    private fun isSingleSlot(category: PartCategory): Boolean = when (category) {
        PartCategory.CPU,
        PartCategory.MOTHERBOARD,
        PartCategory.CPU_MB_BUNDLE,
        PartCategory.GPU,
        PartCategory.PSU,
        PartCategory.CASE,
        PartCategory.COOLER -> true
        else -> false
    }
}
