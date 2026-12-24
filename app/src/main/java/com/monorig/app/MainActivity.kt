package com.monorig.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monorig.app.data.jd.JdScraperController
import com.monorig.app.ui.MainTab
import com.monorig.app.ui.MonoRigViewModel
import com.monorig.app.ui.components.JdWebViewHost
import com.monorig.app.ui.components.MonoBottomBar
import com.monorig.app.ui.components.PartDetailSheet
import com.monorig.app.ui.screens.BuildScreen
import com.monorig.app.ui.screens.CompareScreen
import com.monorig.app.ui.screens.SearchScreen
import com.monorig.app.ui.screens.SettingsScreen
import com.monorig.app.ui.theme.LocalMonoPalette
import com.monorig.app.ui.theme.MonoRigTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: MonoRigViewModel by viewModels {
        val c = (application as MonoRigApp).container
        MonoRigViewModel.Factory(c.repository, c.scraperController)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.preferences.collectAsState()
            MonoRigTheme(
                themeMode = prefs.themeMode,
                strictMonochrome = prefs.strictMonochrome
            ) {
                MonoRigRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MonoRigRoot(viewModel: MonoRigViewModel) {
    val context = LocalContext.current
    val p = LocalMonoPalette.current
    val snapshot by viewModel.buildState.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val tab by viewModel.currentTab.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val refreshProgress by viewModel.refreshProgress.collectAsState()
    val selectedPartId by viewModel.selectedPartId.collectAsState()
    val selectedHistory by viewModel.selectedPartHistory.collectAsState()
    val webOverlay by viewModel.webOverlay.collectAsState()
    val toast by viewModel.toast.collectAsState()

    BackHandler(enabled = webOverlay.visible || searchState.open) {
        if (webOverlay.visible) {
            viewModel.scraper.cancelOverlay()
        } else if (searchState.open) {
            viewModel.closeSearch()
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2200)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
        if (searchState.open) {
            SearchScreen(
                state = searchState,
                filter = prefs.shopFilter,
                onBack = viewModel::closeSearch,
                onQueryChange = viewModel::updateSearchQuery,
                onCategoryChange = viewModel::updateSearchCategory,
                onSortModeChange = viewModel::toggleSortMode,
                onFilterChange = viewModel::updateShopFilter,
                onSearchSubmit = viewModel::executeQuickSearch,
                onPickCandidate = viewModel::pickRejectedOrManualCandidate,
                onAddCustom = viewModel::addCustomPart,
                onOpenJdLogin = viewModel::openJdLogin
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Box(modifier = Modifier.weight(1f)) {
                    when (tab) {
                        MainTab.BUILD -> BuildScreen(
                            snapshot = snapshot,
                            prefs = prefs,
                            refreshProgress = refreshProgress,
                            onSelectBuild = viewModel::selectBuild,
                            onCreateBuild = viewModel::createBuild,
                            onUpdateBudget = viewModel::updateBudget,
                            onToggleBundle = viewModel::toggleCpuMbBundle,
                            onToggleSortMode = viewModel::toggleSortMode,
                            onToggleTheme = viewModel::cycleQuickTheme,
                            onRefreshAll = viewModel::refreshAllActiveParts,
                            onCopyMarkdown = { viewModel.copyMarkdown(context) },
                            onExportPoster = { viewModel.exportPosterImage(context) },
                            onOpenSearch = { cat -> viewModel.openSearch(cat) },
                            onPartClick = viewModel::openPartDetail,
                            onAdjustQty = viewModel::adjustQuantity
                        )
                        MainTab.COMPARE -> CompareScreen(
                            snapshot = snapshot,
                            onSelectBuild = { id ->
                                viewModel.selectBuild(id)
                                viewModel.selectTab(MainTab.BUILD)
                            },
                            onCreateBuild = viewModel::createBuild,
                            onDuplicateBuild = viewModel::duplicateBuild,
                            onDeleteBuild = viewModel::deleteBuild
                        )
                        MainTab.SETTINGS -> SettingsScreen(
                            prefs = prefs,
                            onSetTheme = viewModel::setThemeMode,
                            onSetStrictMono = viewModel::setStrictMonochrome,
                            onUpdateFilter = viewModel::updateShopFilter,
                            onOpenJdLogin = viewModel::openJdLogin,
                            onClearJdCookies = viewModel::clearJdCookies,
                            onCopyBackupJson = { viewModel.copyBackupJson(context) },
                            onImportBackupJson = viewModel::importBackupJson
                        )
                    }
                }
                MonoBottomBar(currentTab = tab, onSelect = viewModel::selectTab)
            }
        }

        // Part Detail BottomSheet
        val selectedPart = snapshot.activeParts.firstOrNull { it.id == selectedPartId }
        if (selectedPart != null) {
            PartDetailSheet(
                part = selectedPart,
                history = selectedHistory,
                onDismiss = viewModel::closePartDetail,
                onOpenJd = { JdScraperController.openProductInJd(context, selectedPart.skuId, selectedPart.productUrl) },
                onRefresh = { viewModel.refreshSinglePart(selectedPart) },
                onReSearch = {
                    viewModel.closePartDetail()
                    viewModel.openSearch(selectedPart.category, "", selectedPart.id)
                },
                onToggleLock = { viewModel.togglePartLock(selectedPart) },
                onDelete = { viewModel.deletePart(selectedPart.id) },
                onSwitchCandidate = { cand -> viewModel.switchCandidate(selectedPart, cand) }
            )
        }

        // Persistent real JD WebView (background when scraping, interactive overlay on verification/login)
        JdWebViewHost(controller = viewModel.scraper)

        // Minimal floating toast (above bottom total bar, never obstructing top search bar)
        toast?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 132.dp)
                    .background(p.inverseBg, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(msg, color = p.inverseText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
