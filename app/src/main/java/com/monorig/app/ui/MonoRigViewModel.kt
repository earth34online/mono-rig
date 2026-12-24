package com.monorig.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.monorig.app.data.export.BuildExporter
import com.monorig.app.data.jd.JdScraperController
import com.monorig.app.data.jd.WebViewOverlayState
import com.monorig.app.data.repository.BuildStateSnapshot
import com.monorig.app.data.repository.MonoRigRepository
import com.monorig.app.data.repository.QuickSearchOutcome
import com.monorig.app.data.repository.RefreshAllProgress
import com.monorig.app.domain.model.AppPreferences
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CandidateCacheBundle
import com.monorig.app.domain.model.FilteredCandidate
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.PricePoint
import com.monorig.app.domain.model.SearchSortMode
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    BUILD("配置"),
    COMPARE("对比"),
    SETTINGS("设置")
}

data class SearchUiState(
    val open: Boolean = false,
    val category: PartCategory = PartCategory.CPU,
    val replacePartId: Long = 0L,
    val query: String = "",
    val searching: Boolean = false,
    val error: String? = null,
    val fallbackBundle: CandidateCacheBundle? = null
)

class MonoRigViewModel(
    private val repo: MonoRigRepository,
    val scraper: JdScraperController
) : ViewModel() {

    val buildState: StateFlow<BuildStateSnapshot> = repo.state
    val preferences: StateFlow<AppPreferences> = repo.preferences
    val refreshProgress: StateFlow<RefreshAllProgress> = repo.refreshProgress
    val webOverlay: StateFlow<WebViewOverlayState> = scraper.overlayState

    private val _currentTab = MutableStateFlow(MainTab.BUILD)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _selectedPartId = MutableStateFlow<Long?>(null)
    val selectedPartId: StateFlow<Long?> = _selectedPartId.asStateFlow()

    private val _selectedPartHistory = MutableStateFlow<List<PricePoint>>(emptyList())
    val selectedPartHistory: StateFlow<List<PricePoint>> = _selectedPartHistory.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    init {
        viewModelScope.launch { repo.reload() }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun clearToast() {
        _toast.value = null
    }

    private fun showToast(msg: String) {
        _toast.value = msg
    }

    // Build CRUD
    fun selectBuild(id: Long) = viewModelScope.launch { repo.selectBuild(id) }

    fun createBuild(name: String, budgetYuan: Long?) = viewModelScope.launch {
        repo.createBuild(name, budgetYuan?.times(100L))
        showToast("已新建配置")
    }

    fun renameBuild(id: Long, newName: String) = viewModelScope.launch {
        if (newName.isNotBlank()) repo.renameBuild(id, newName)
    }

    fun updateBudget(id: Long, budgetYuan: Long?) = viewModelScope.launch {
        repo.updateBudget(id, budgetYuan?.times(100L))
    }

    fun toggleCpuMbBundle(useBundle: Boolean) = viewModelScope.launch {
        val active = buildState.value.activeBuild ?: return@launch
        repo.toggleCpuMbBundle(active.id, useBundle)
    }

    fun duplicateBuild(id: Long, newName: String) = viewModelScope.launch {
        repo.duplicateBuild(id, newName)
        showToast("已复制配置")
    }

    fun deleteBuild(id: Long) = viewModelScope.launch {
        repo.deleteBuild(id)
        showToast("已删除配置")
    }

    // Search flow (Quick-fill mode)
    fun openSearch(category: PartCategory, initialQuery: String = "", replacePartId: Long = 0L) {
        _searchState.value = SearchUiState(
            open = true,
            category = category,
            replacePartId = replacePartId,
            query = initialQuery,
            searching = false,
            error = null,
            fallbackBundle = null
        )
    }

    fun closeSearch() {
        _searchState.update { it.copy(open = false, searching = false) }
    }

    fun updateSearchQuery(q: String) {
        _searchState.update { it.copy(query = q, error = null) }
    }

    fun updateSearchCategory(category: PartCategory) {
        _searchState.update { it.copy(category = category, error = null, fallbackBundle = null) }
    }

    fun toggleSortMode(mode: SearchSortMode) {
        repo.updatePreferences { it.copy(shopFilter = it.shopFilter.copy(sortMode = mode)) }
    }

    fun updateShopFilter(transform: (ShopFilterConfig) -> ShopFilterConfig) {
        repo.updatePreferences { it.copy(shopFilter = transform(it.shopFilter)) }
    }

    fun executeQuickSearch(keywordOverride: String? = null) {
        val state = _searchState.value
        val kw = (keywordOverride ?: state.query).trim()
        if (kw.isBlank()) {
            _searchState.update { it.copy(error = "请输入型号关键词") }
            return
        }
        val activeBuildId = buildState.value.activeBuild?.id ?: return
        val filter = preferences.value.shopFilter
        _searchState.update { it.copy(query = kw, searching = true, error = null, fallbackBundle = null) }

        viewModelScope.launch {
            when (val res = repo.quickSearchAndFill(activeBuildId, state.category, kw, filter, state.replacePartId)) {
                is QuickSearchOutcome.AutoFilled -> {
                    _searchState.update { it.copy(open = false, searching = false) }
                    val altCount = res.bundle.qualified.size
                    showToast("已填入 ${BuildExporter.formatYuan(res.part.priceCents)}（${altCount}家合格店可换）")
                }
                is QuickSearchOutcome.NoQualifiedFound -> {
                    _searchState.update {
                        it.copy(
                            searching = false,
                            error = "未筛出合格低价（已拦截 ${res.bundle.rejected.size} 条）",
                            fallbackBundle = res.bundle
                        )
                    }
                }
                is QuickSearchOutcome.Failed -> {
                    _searchState.update { it.copy(searching = false, error = res.message) }
                }
            }
        }
    }

    fun pickRejectedOrManualCandidate(candidate: FilteredCandidate) {
        val activeBuildId = buildState.value.activeBuild?.id ?: return
        val st = _searchState.value
        val bundle = st.fallbackBundle ?: CandidateCacheBundle(qualified = listOf(candidate))
        viewModelScope.launch {
            repo.applyCandidate(activeBuildId, st.category, candidate, bundle, st.replacePartId)
            _searchState.update { it.copy(open = false, searching = false) }
            showToast("已选入 ${BuildExporter.formatYuan(candidate.priceCents)}")
        }
    }

    fun addCustomPart(category: PartCategory, title: String, priceYuan: Double, shopName: String) {
        val activeBuildId = buildState.value.activeBuild?.id ?: return
        viewModelScope.launch {
            repo.addCustomPart(activeBuildId, category, title, (priceYuan * 100).toLong(), shopName)
            _searchState.update { it.copy(open = false) }
            showToast("已添加自备配件")
        }
    }

    // Part interactions
    fun adjustQuantity(part: BuildPart, delta: Int) = viewModelScope.launch {
        repo.adjustPartQuantity(part, delta)
    }

    fun openPartDetail(part: BuildPart) {
        _selectedPartId.value = part.id
        viewModelScope.launch {
            _selectedPartHistory.value = repo.getPriceHistory(part.skuId)
        }
    }

    fun closePartDetail() {
        _selectedPartId.value = null
        _selectedPartHistory.value = emptyList()
    }

    fun switchCandidate(part: BuildPart, candidate: FilteredCandidate) = viewModelScope.launch {
        repo.switchCachedCandidate(part, candidate)
        _selectedPartHistory.value = repo.getPriceHistory(candidate.skuId)
        showToast("已切换至 ${candidate.shopTier.label} ${BuildExporter.formatYuan(candidate.priceCents)}")
    }

    fun togglePartLock(part: BuildPart) = viewModelScope.launch {
        repo.togglePartLock(part)
    }

    fun deletePart(partId: Long) = viewModelScope.launch {
        repo.deletePart(partId)
        if (_selectedPartId.value == partId) closePartDetail()
        showToast("已移除")
    }

    fun refreshSinglePart(part: BuildPart) = viewModelScope.launch {
        showToast("正在刷新价格…")
        val ok = repo.refreshSinglePart(part)
        if (ok) {
            _selectedPartHistory.value = repo.getPriceHistory(part.skuId)
            showToast("价格已更新")
        } else {
            showToast("未能刷新，请检查网络或京东登录")
        }
    }

    fun refreshAllActiveParts() = viewModelScope.launch {
        if (refreshProgress.value.running) return@launch
        val delta = repo.refreshActiveBuildPrices()
        val msg = when {
            delta < 0 -> "刷新完成 · 降 ${BuildExporter.formatYuan(-delta)}"
            delta > 0 -> "刷新完成 · 涨 ${BuildExporter.formatYuan(delta)}"
            else -> "刷新完成 · 价格无变化"
        }
        showToast(msg)
    }

    // Export & Backup
    fun copyMarkdown(context: Context) {
        val st = buildState.value
        val build = st.activeBuild ?: return
        val md = BuildExporter.toMarkdown(build, st.activeParts, st.compatibilityReport)
        BuildExporter.copyToClipboard(context, md)
        showToast("已复制清单文本")
    }

    fun exportPosterImage(context: Context) = viewModelScope.launch {
        val st = buildState.value
        val build = st.activeBuild ?: return@launch
        showToast("正在生成长图…")
        runCatching {
            BuildExporter.exportAndSharePoster(context, build, st.activeParts, st.compatibilityReport)
        }.onSuccess {
            showToast("已保存至相册/MonoRig")
        }.onFailure {
            showToast("导出失败：${it.message}")
        }
    }

    fun copyBackupJson(context: Context) = viewModelScope.launch {
        val raw = repo.exportBackupJson()
        BuildExporter.copyToClipboard(context, raw)
        showToast("已复制 JSON 备份")
    }

    fun importBackupJson(raw: String) = viewModelScope.launch {
        runCatching { repo.importBackupJson(raw) }
            .onSuccess { count -> showToast("已恢复 $count 套配置") }
            .onFailure { showToast("JSON 格式无效") }
    }

    // Theme & JD Login
    fun cycleQuickTheme() {
        repo.updatePreferences {
            val next = if (it.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
            it.copy(themeMode = next)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repo.updatePreferences { it.copy(themeMode = mode) }
    }

    fun setStrictMonochrome(strict: Boolean) {
        repo.updatePreferences { it.copy(strictMonochrome = strict) }
    }

    fun openJdLogin() = scraper.openJdLoginOverlay()

    fun clearJdCookies() {
        scraper.clearJdCookies()
        showToast("已清除京东登录态")
    }

    class Factory(
        private val repo: MonoRigRepository,
        private val scraper: JdScraperController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MonoRigViewModel(repo, scraper) as T
    }
}
