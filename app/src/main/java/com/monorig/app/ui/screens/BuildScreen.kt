package com.monorig.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monorig.app.data.repository.BuildStateSnapshot
import com.monorig.app.data.repository.RefreshAllProgress
import com.monorig.app.domain.model.AppPreferences
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.SearchSortMode
import com.monorig.app.ui.components.BudgetDialog
import com.monorig.app.ui.components.CompatibilityBanner
import com.monorig.app.ui.components.CreateBuildDialog
import com.monorig.app.ui.components.EmptySlotRow
import com.monorig.app.ui.components.PartCard
import com.monorig.app.ui.components.TotalBudgetBar
import com.monorig.app.ui.theme.LocalMonoPalette

@Composable
fun BuildScreen(
    snapshot: BuildStateSnapshot,
    prefs: AppPreferences,
    refreshProgress: RefreshAllProgress,
    onSelectBuild: (Long) -> Unit,
    onCreateBuild: (String, Long?) -> Unit,
    onUpdateBudget: (Long, Long?) -> Unit,
    onToggleBundle: (Boolean) -> Unit,
    onToggleSortMode: (SearchSortMode) -> Unit,
    onToggleTheme: () -> Unit,
    onRefreshAll: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onExportPoster: () -> Unit,
    onOpenSearch: (PartCategory) -> Unit,
    onPartClick: (BuildPart) -> Unit,
    onAdjustQty: (BuildPart, Int) -> Unit
) {
    val p = LocalMonoPalette.current
    val activeBuild = snapshot.activeBuild ?: return
    val coreCategories = PartCategory.coreSlots(activeBuild.useCpuMbBundle)
    val partsByCat = snapshot.activeParts.groupBy { it.category }
    val extraParts = snapshot.activeParts.filter { it.category !in coreCategories }
    val filledCoreCount = coreCategories.count { !partsByCat[it].isNullOrEmpty() }
    val totalCents = snapshot.activeParts.sumOf { it.lineTotalCents }

    var showBuildMenu by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showExtraMenu by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        // Minimal TopBar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showBuildMenu = true }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeBuild.name,
                        color = p.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = p.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showBuildMenu,
                    onDismissRequest = { showBuildMenu = false },
                    containerColor = p.surface
                ) {
                    snapshot.builds.forEach { b ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    b.name,
                                    color = p.textPrimary,
                                    fontWeight = if (b.id == activeBuild.id) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                showBuildMenu = false
                                onSelectBuild(b.id)
                            }
                        )
                    }
                    HorizontalDivider(color = p.border)
                    DropdownMenuItem(
                        text = { Text("+ 新建配置", color = p.textPrimary, fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            showBuildMenu = false
                            showCreateDialog = true
                        }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefreshAll, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "全单刷新", tint = p.textPrimary, modifier = Modifier.size(19.dp))
                }
                Box {
                    IconButton(onClick = { showExportMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.IosShare, contentDescription = "导出", tint = p.textPrimary, modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false },
                        containerColor = p.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("导出极简长图 (PNG)", color = p.textPrimary) },
                            onClick = {
                                showExportMenu = false
                                onExportPoster()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("复制清单文本", color = p.textPrimary) },
                            onClick = {
                                showExportMenu = false
                                onCopyMarkdown()
                            }
                        )
                    }
                }
                IconButton(onClick = onToggleTheme, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (p.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "主题",
                        tint = p.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Top Search Trigger Bar (screen top as requested)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.surface)
                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                    .clickable {
                        val firstEmpty = coreCategories.firstOrNull { partsByCat[it].isNullOrEmpty() } ?: PartCategory.GPU
                        onOpenSearch(firstEmpty)
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("搜京东配件底价", color = p.textMuted, fontSize = 13.sp)
            }

            // Quick sort mode pill: 最低价 / 自营优先
            val isSelfFirst = prefs.shopFilter.sortMode == SearchSortMode.JD_SELF_FIRST
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelfFirst) p.inverseBg else p.surface)
                    .border(1.dp, if (isSelfFirst) p.inverseBg else p.border, RoundedCornerShape(8.dp))
                    .clickable {
                        val next = if (isSelfFirst) SearchSortMode.LOWEST_QUALIFIED else SearchSortMode.JD_SELF_FIRST
                        onToggleSortMode(next)
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isSelfFirst) "自营优先" else "最低价",
                    color = if (isSelfFirst) p.inverseText else p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (refreshProgress.running) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                LinearProgressIndicator(
                    progress = {
                        if (refreshProgress.totalCount > 0) refreshProgress.currentIndex.toFloat() / refreshProgress.totalCount else 0f
                    },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = p.textPrimary,
                    trackColor = p.border
                )
                Text(
                    text = "刷新 ${refreshProgress.currentIndex}/${refreshProgress.totalCount} · ${refreshProgress.currentTitle}",
                    color = p.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // Scrollable compact parts list
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mode bar: 单买 / 板U套装 + 添加扩展件
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, p.border, RoundedCornerShape(6.dp))
                    ) {
                        SegmentButton("单买", !activeBuild.useCpuMbBundle) { onToggleBundle(false) }
                        SegmentButton("板U套装", activeBuild.useCpuMbBundle) { onToggleBundle(true) }
                    }

                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                .clickable { showExtraMenu = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(13.dp))
                            Text("扩展件", color = p.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                        DropdownMenu(
                            expanded = showExtraMenu,
                            onDismissRequest = { showExtraMenu = false },
                            containerColor = p.surface
                        ) {
                            PartCategory.optionalCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text("${cat.displayName} (${cat.shortCode})", color = p.textPrimary) },
                                    onClick = {
                                        showExtraMenu = false
                                        onOpenSearch(cat)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Compatibility & Power banner
            item {
                CompatibilityBanner(report = snapshot.compatibilityReport)
            }

            // Core slots
            coreCategories.forEach { cat ->
                val catParts = partsByCat[cat].orEmpty()
                if (catParts.isEmpty()) {
                    item(key = "empty_${cat.name}") {
                        EmptySlotRow(category = cat, onClick = { onOpenSearch(cat) })
                    }
                } else {
                    items(catParts, key = { it.id }) { part ->
                        PartCard(
                            part = part,
                            onClick = { onPartClick(part) },
                            onDecrement = { onAdjustQty(part, -1) },
                            onIncrement = { onAdjustQty(part, +1) }
                        )
                    }
                }
            }

            // Optional extra parts
            if (extraParts.isNotEmpty()) {
                item {
                    Text("扩展件", color = p.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                }
                items(extraParts, key = { it.id }) { part ->
                    PartCard(
                        part = part,
                        onClick = { onPartClick(part) },
                        onDecrement = { onAdjustQty(part, -1) },
                        onIncrement = { onAdjustQty(part, +1) }
                    )
                }
            }

            item { Spacer(Modifier.height(6.dp)) }
        }

        // Sticky Total & Budget Progress Bar (directly above BottomNavBar)
        TotalBudgetBar(
            totalCents = totalCents,
            budgetCents = activeBuild.budgetCents,
            filledCoreCount = filledCoreCount,
            totalCoreCount = coreCategories.size,
            onEditBudget = { showBudgetDialog = true }
        )
    }

    if (showBudgetDialog) {
        BudgetDialog(
            currentBudgetCents = activeBuild.budgetCents,
            onDismiss = { showBudgetDialog = false },
            onSave = { yuan ->
                showBudgetDialog = false
                onUpdateBudget(activeBuild.id, yuan)
            }
        )
    }

    if (showCreateDialog) {
        CreateBuildDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, budget ->
                showCreateDialog = false
                onCreateBuild(name, budget)
            }
        )
    }
}

@Composable
private fun SegmentButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalMonoPalette.current
    Box(
        modifier = Modifier
            .background(if (selected) p.inverseBg else p.bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) p.inverseText else p.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
