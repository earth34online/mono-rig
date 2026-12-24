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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monorig.app.data.export.BuildExporter
import com.monorig.app.domain.model.FilteredCandidate
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.SearchSortMode
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.ui.SearchUiState
import com.monorig.app.ui.components.CustomPartDialog
import com.monorig.app.ui.theme.LocalMonoPalette
import com.monorig.app.ui.theme.TabularNumberStyle

private val hotKeywordsByCategory: Map<PartCategory, List<String>> = mapOf(
    PartCategory.CPU to listOf("i5-14600KF", "R5 7500F", "R7 7800X3D", "R7 9700X", "Ultra 5 245KF"),
    PartCategory.MOTHERBOARD to listOf("B760M 迫击炮 D5", "B650M 重炮手", "B850M", "Z790", "H610M"),
    PartCategory.CPU_MB_BUNDLE to listOf("14600KF B760M 套装", "7500F B650M 套装", "9700X B850M 套装", "7800X3D B650M 套装"),
    PartCategory.RAM to listOf("DDR5 32G 6000", "DDR4 32G 3200", "宏碁掠夺者 32G D5", "金百达 32G D5"),
    PartCategory.GPU to listOf("RTX 4060", "RTX 4070 Super", "RTX 5070", "RTX 5070 Ti", "RX 7800 XT"),
    PartCategory.SSD to listOf("致态 TiPlus7100 2T", "三星 990 PRO 2T", "铠侠 SD10 1T", "西数 SN850X 2T"),
    PartCategory.PSU to listOf("650W 金牌电源", "750W ATX3.0 电源", "850W ATX3.1 金牌全模组", "1000W ATX3.1"),
    PartCategory.CASE to listOf("MATX 机箱", "ATX 海景房机箱", "先马趣造", "乔思伯 D31"),
    PartCategory.COOLER to listOf("利民 PA120", "利民 PS120", "360 水冷", "瓦尔基里 A360"),
    PartCategory.HDD to listOf("西数 4T 机械硬盘", "希捷 4T 机械硬盘"),
    PartCategory.FAN to listOf("利民 C12C 风扇", "棱镜4 PRO 风扇"),
    PartCategory.MONITOR to listOf("27寸 2K 180Hz 显示器", "27寸 4K 显示器"),
    PartCategory.PERIPHERAL to listOf("机械键盘", "无线游戏鼠标")
)

@Composable
fun SearchScreen(
    state: SearchUiState,
    filter: ShopFilterConfig,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (PartCategory) -> Unit,
    onSortModeChange: (SearchSortMode) -> Unit,
    onFilterChange: ((ShopFilterConfig) -> ShopFilterConfig) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onPickCandidate: (FilteredCandidate) -> Unit,
    onAddCustom: (PartCategory, String, Double, String) -> Unit,
    onOpenJdLogin: () -> Unit
) {
    val p = LocalMonoPalette.current
    var showCustomDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.surface)
                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = p.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(p.textPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(null) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (state.query.isEmpty()) {
                            Text("输入 ${state.category.displayName} 型号，极速抓底价", color = p.textMuted, fontSize = 13.sp)
                        }
                        inner()
                    }
                )
                if (state.query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "清空",
                        tint = p.textMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onQueryChange("") }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.inverseBg)
                    .clickable(enabled = !state.searching) { onSearchSubmit(null) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("抓底价", color = p.inverseText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Category pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(PartCategory.entries) { cat ->
                val selected = cat == state.category
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) p.inverseBg else p.surface)
                        .border(1.dp, if (selected) p.inverseBg else p.border, RoundedCornerShape(6.dp))
                        .clickable { onCategoryChange(cat) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = cat.displayName,
                        color = if (selected) p.inverseText else p.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        // Strategy + Qualified shop toggles
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                val selfFirst = filter.sortMode == SearchSortMode.JD_SELF_FIRST
                FilterPill(
                    label = if (selfFirst) "排序: 自营优先" else "排序: 最低价",
                    active = true,
                    onClick = {
                        onSortModeChange(if (selfFirst) SearchSortMode.LOWEST_QUALIFIED else SearchSortMode.JD_SELF_FIRST)
                    }
                )
            }
            item {
                FilterPill("自营", filter.allowJdSelf) {
                    onFilterChange { it.copy(allowJdSelf = !it.allowJdSelf) }
                }
            }
            item {
                FilterPill("旗舰/专卖", filter.allowBrandOfficial) {
                    onFilterChange { it.copy(allowBrandOfficial = !it.allowBrandOfficial) }
                }
            }
            item {
                FilterPill("口碑老店", filter.allowTrustedVeteran) {
                    onFilterChange { it.copy(allowTrustedVeteran = !it.allowTrustedVeteran) }
                }
            }
            item {
                FilterPill("防周边低价", filter.filterAccessoriesAndOutliers) {
                    onFilterChange { it.copy(filterAccessoriesAndOutliers = !it.filterAccessoriesAndOutliers) }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = p.border, modifier = Modifier.padding(top = 6.dp))

        // Main content area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.searching -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = p.textPrimary, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                        Text("正在抓取京东实时价并筛选合格店铺…", color = p.textSecondary, fontSize = 12.sp)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.error?.let { err ->
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, p.error, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(err, color = p.error, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        "登录京东",
                                        color = p.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(onClick = onOpenJdLogin).padding(start = 8.dp)
                                    )
                                }
                            }
                        }

                        // Hot chips
                        val hots = hotKeywordsByCategory[state.category].orEmpty()
                        if (hots.isNotEmpty()) {
                            item {
                                Text("快捷检索", color = p.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(hots) { kw ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(p.surface)
                                                .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                                .clickable { onSearchSubmit(kw) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(kw, color = p.textPrimary, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // If filter blocked all candidates, show transparent rejected log
                        val rejected = state.fallbackBundle?.rejected.orEmpty()
                        if (rejected.isNotEmpty()) {
                            item {
                                Text("已拦截商品（${rejected.size}）· 点击可强制采用", color = p.textSecondary, fontSize = 11.sp)
                            }
                            items(rejected.take(20)) { rej ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.surface)
                                        .border(1.dp, p.border, RoundedCornerShape(8.dp))
                                        .clickable { onPickCandidate(rej) }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rej.title, color = p.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${rej.shopName} · ${rej.rejectReason.orEmpty()}", color = p.error, fontSize = 10.sp)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(BuildExporter.formatYuan(rej.priceCents), style = TabularNumberStyle, color = p.textPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Manual Entry + JD Login
        HorizontalDivider(thickness = 1.dp, color = p.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                    .clickable { showCustomDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Text("手动录入自备件", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, p.border, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenJdLogin)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("京东账号", color = p.textSecondary, fontSize = 12.sp)
            }
        }
    }

    if (showCustomDialog) {
        CustomPartDialog(
            initialCategory = state.category,
            onDismiss = { showCustomDialog = false },
            onConfirm = { cat, title, price, shop ->
                showCustomDialog = false
                onAddCustom(cat, title, price, shop)
            }
        )
    }
}

@Composable
private fun FilterPill(label: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalMonoPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) p.surfaceElevated else p.bg)
            .border(1.dp, if (active) p.textPrimary else p.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (active) p.textPrimary else p.textMuted,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
