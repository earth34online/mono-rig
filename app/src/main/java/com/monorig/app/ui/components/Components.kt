package com.monorig.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.monorig.app.data.export.BuildExporter
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CompatibilityReport
import com.monorig.app.domain.model.FilteredCandidate
import com.monorig.app.domain.model.IssueSeverity
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.PricePoint
import com.monorig.app.domain.model.ShopTier
import com.monorig.app.ui.MainTab
import com.monorig.app.ui.theme.LocalMonoPalette
import com.monorig.app.ui.theme.TabularNumberStyle

@Composable
fun PartCard(
    part: BuildPart,
    onClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalMonoPalette.current
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.border, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left 64dp product image (real colors preserved)
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(p.surfaceElevated)
                .border(1.dp, p.border, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!part.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = part.imageUrl,
                    contentDescription = part.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp)
                )
            } else {
                Text(
                    text = part.category.shortCode,
                    color = p.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        // Middle & Right structured rows
        Column(modifier = Modifier.weight(1f)) {
            // Row 1: [CAT] [ShopTier]  ...  Price
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = part.category.shortCode,
                        color = p.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .border(1.dp, p.border, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                    ShopTierBadge(tier = part.shopTier)
                    if (part.isCustomLocked) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "锁定",
                            tint = p.textMuted,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = BuildExporter.formatYuan(part.lineTotalCents),
                    style = TabularNumberStyle,
                    color = p.textPrimary,
                    fontSize = 15.sp
                )
            }

            Spacer(Modifier.height(4.dp))

            // Row 2: Title + Delta
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = part.title,
                    color = p.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val delta = part.deltaCents
                if (delta != null && delta != 0L) {
                    Spacer(Modifier.width(6.dp))
                    val down = delta < 0
                    Text(
                        text = (if (down) "↓" else "↑") + BuildExporter.formatYuan(kotlin.math.abs(delta)),
                        style = TabularNumberStyle,
                        color = if (down) p.drop else p.rise,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

            // Row 3: Shop metadata + direct "- N +" quantity stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val meta = buildString {
                    append(part.shopName)
                    part.goodRatePercent?.let { append(" · ${it.toInt()}%") }
                }
                Text(
                    text = meta,
                    color = p.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                QuantityStepper(
                    quantity = part.quantity,
                    onDecrement = onDecrement,
                    onIncrement = onIncrement
                )
            }
        }
    }
}

@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val p = LocalMonoPalette.current
    Row(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(p.bg)
            .border(1.dp, p.border, RoundedCornerShape(6.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(24.dp)
                .clickable(enabled = quantity > 1, onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                color = if (quantity > 1) p.textPrimary else p.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = quantity.toString(),
                style = TabularNumberStyle,
                color = p.textPrimary,
                fontSize = 12.sp
            )
        }
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(24.dp)
                .clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = p.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ShopTierBadge(tier: ShopTier) {
    val p = LocalMonoPalette.current
    val inverse = tier == ShopTier.JD_SELF
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (inverse) p.inverseBg else p.surfaceElevated)
            .border(1.dp, if (inverse) p.inverseBg else p.border, shape)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = tier.label,
            color = if (inverse) p.inverseText else p.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun EmptySlotRow(
    category: PartCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalMonoPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(p.bg)
            .border(1.dp, p.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .border(1.dp, p.border, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(category.shortCode, color = p.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text(category.displayName, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = "搜索",
            tint = p.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun CompatibilityBanner(
    report: CompatibilityReport,
    modifier: Modifier = Modifier
) {
    val p = LocalMonoPalette.current
    var expanded by remember { mutableStateOf(false) }
    val hasError = report.errorCount > 0
    val hasWarning = report.warningCount > 0
    val accent = when {
        hasError -> p.error
        hasWarning -> p.warning
        else -> p.textPrimary
    }
    val borderColor = if (hasError) p.error else p.border
    val shape = RoundedCornerShape(8.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.surface)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = report.issues.isNotEmpty()) { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = when {
                        hasError -> Icons.Outlined.ErrorOutline
                        hasWarning -> Icons.Outlined.WarningAmber
                        else -> Icons.Outlined.CheckCircle
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                val statusText = when {
                    hasError -> "${report.errorCount} 冲突" + if (hasWarning) " · ${report.warningCount} 注意" else ""
                    hasWarning -> "${report.warningCount} 注意"
                    else -> "兼容通过"
                }
                Text(statusText, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (report.power.estimatedPeakWatts > 0) {
                    Text(
                        text = "${report.power.estimatedPeakWatts}W / 荐${report.power.recommendedPsuWatts}W",
                        style = TabularNumberStyle,
                        color = p.textSecondary,
                        fontSize = 11.sp
                    )
                }
                if (report.issues.isNotEmpty()) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = p.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (expanded && report.issues.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(thickness = 1.dp, color = p.border)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (issue in report.issues) {
                    val col = if (issue.severity == IssueSeverity.ERROR) p.error else p.warning
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (issue.severity == IssueSeverity.ERROR) "冲突" else "注意",
                            color = p.inverseText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(col, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                        Column {
                            Text(issue.title, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(issue.detail, color = p.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TotalBudgetBar(
    totalCents: Long,
    budgetCents: Long?,
    filledCoreCount: Int,
    totalCoreCount: Int,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalMonoPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(p.surface)
    ) {
        // 2dp minimalist budget progress line
        if (budgetCents != null && budgetCents > 0L) {
            val ratio = (totalCents.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f)
            val over = totalCents > budgetCents
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(p.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(2.dp)
                        .background(if (over) p.error else p.textPrimary)
                )
            }
        } else {
            HorizontalDivider(thickness = 1.dp, color = p.border)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = BuildExporter.formatYuan(totalCents),
                        style = TabularNumberStyle,
                        color = p.textPrimary,
                        fontSize = 21.sp
                    )
                    if (budgetCents != null && budgetCents > 0L) {
                        val diff = budgetCents - totalCents
                        val over = diff < 0
                        Text(
                            text = if (over) "超 ${BuildExporter.formatYuan(-diff)}" else "余 ${BuildExporter.formatYuan(diff)}",
                            style = TabularNumberStyle,
                            color = if (over) p.error else p.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$filledCoreCount/$totalCoreCount",
                    style = TabularNumberStyle,
                    color = p.textSecondary,
                    fontSize = 12.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, p.border, RoundedCornerShape(6.dp))
                        .clickable(onClick = onEditBudget)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (budgetCents != null) "预算 ${BuildExporter.formatYuan(budgetCents)}" else "设预算",
                        color = p.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun MonoBottomBar(
    currentTab: MainTab,
    onSelect: (MainTab) -> Unit
) {
    val p = LocalMonoPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.bg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = p.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val icon = when (tab) {
                    MainTab.BUILD -> Icons.Outlined.Memory
                    MainTab.COMPARE -> Icons.AutoMirrored.Outlined.CompareArrows
                    MainTab.SETTINGS -> Icons.Outlined.Settings
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(2.dp)
                            .background(if (selected) p.textPrimary else Color.Transparent)
                    )
                    Spacer(Modifier.height(5.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) p.textPrimary else p.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) p.textPrimary else p.textMuted,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun PriceSparkline(
    history: List<PricePoint>,
    modifier: Modifier = Modifier
) {
    val p = LocalMonoPalette.current
    if (history.size < 2) return
    val min = history.minOf { it.priceCents }
    val max = history.maxOf { it.priceCents }
    val range = (max - min).coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("历史价", color = p.textSecondary, fontSize = 11.sp)
            Text(
                "${BuildExporter.formatYuan(min)} ~ ${BuildExporter.formatYuan(max)}",
                style = TabularNumberStyle,
                color = p.textSecondary,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(1.dp, p.border, RoundedCornerShape(6.dp))
                .padding(8.dp)
        ) {
            val stepX = size.width / (history.size - 1).coerceAtLeast(1)
            val path = Path()
            history.forEachIndexed { idx, point ->
                val x = idx * stepX
                val normY = (point.priceCents - min).toFloat() / range.toFloat()
                val y = size.height - normY * size.height
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color = p.textPrimary, radius = 3.5f, center = Offset(x, y))
            }
            drawPath(path = path, color = p.textPrimary, style = Stroke(width = 3f, cap = StrokeCap.Round))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartDetailSheet(
    part: BuildPart,
    history: List<PricePoint>,
    onDismiss: () -> Unit,
    onOpenJd: () -> Unit,
    onRefresh: () -> Unit,
    onReSearch: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    onSwitchCandidate: (FilteredCandidate) -> Unit
) {
    val p = LocalMonoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRejected by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bg,
        contentColor = p.textPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.surfaceElevated)
                            .border(1.dp, p.border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!part.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = part.imageUrl,
                                contentDescription = part.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp)
                            )
                        } else {
                            Text(part.category.shortCode, color = p.textMuted, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ShopTierBadge(part.shopTier)
                            Text(part.shopName, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(part.title, color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${BuildExporter.formatYuan(part.priceCents)} × ${part.quantity}",
                            style = TabularNumberStyle,
                            color = p.textPrimary,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!part.skuId.isNullOrBlank() || !part.productUrl.isNullOrBlank()) {
                        ActionChip("去京东", Icons.AutoMirrored.Outlined.OpenInNew, Modifier.weight(1f), primary = true, onClick = onOpenJd)
                        ActionChip("刷新", Icons.Outlined.Refresh, Modifier.weight(1f), onClick = onRefresh)
                    }
                    ActionChip("重搜", Icons.Outlined.Search, Modifier.weight(1f), onClick = onReSearch)
                    ActionChip(
                        if (part.isCustomLocked) "解锁" else "锁定",
                        if (part.isCustomLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        Modifier.weight(1f),
                        onClick = onToggleLock
                    )
                    ActionChip("移除", Icons.Outlined.DeleteOutline, Modifier.weight(1f), onClick = onDelete)
                }
            }

            if (history.size >= 2) {
                item { PriceSparkline(history) }
            }

            // Cached qualified alternatives
            val alternatives = part.candidateCache.qualified.take(10)
            if (alternatives.isNotEmpty()) {
                item {
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    Spacer(Modifier.height(4.dp))
                    Text("合格候选店（${alternatives.size}）", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                items(alternatives, key = { it.skuId + it.priceCents }) { cand ->
                    val current = cand.skuId == part.skuId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (current) p.surfaceElevated else p.surface)
                            .border(1.dp, if (current) p.textPrimary else p.border, RoundedCornerShape(8.dp))
                            .clickable(enabled = !current) { onSwitchCandidate(cand) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                ShopTierBadge(cand.shopTier)
                                Text(cand.shopName, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(cand.title, color = p.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(BuildExporter.formatYuan(cand.priceCents), style = TabularNumberStyle, color = p.textPrimary, fontSize = 14.sp)
                            Text(if (current) "当前" else "切换", color = p.textSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }

            // Rejected log
            val rejected = part.candidateCache.rejected
            if (rejected.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRejected = !showRejected }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("已拦截 ${rejected.size} 条不合格/非本体", color = p.textSecondary, fontSize = 12.sp)
                        Icon(
                            imageVector = if (showRejected) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = p.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (showRejected) {
                    items(rejected.take(15)) { rej ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, p.border, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rej.shopName.ifBlank { "未知店铺" }, color = p.textSecondary, fontSize = 11.sp)
                                Text(BuildExporter.formatYuan(rej.priceCents), style = TabularNumberStyle, color = p.textSecondary, fontSize = 11.sp)
                            }
                            Text(rej.title, color = p.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            rej.rejectReason?.let {
                                Text(it, color = p.error, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalMonoPalette.current
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (primary) p.inverseBg else p.surface)
            .border(1.dp, if (primary) p.inverseBg else p.border, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (primary) p.inverseText else p.textPrimary, modifier = Modifier.size(16.dp))
        Text(label, color = if (primary) p.inverseText else p.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BudgetDialog(
    currentBudgetCents: Long?,
    onDismiss: () -> Unit,
    onSave: (Long?) -> Unit
) {
    var input by remember { mutableStateOf(currentBudgetCents?.div(100L)?.toString() ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("预算上限（元）", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(7) },
                placeholder = { Text("例如 6000，留空取消") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(input.toLongOrNull()) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun CustomPartDialog(
    initialCategory: PartCategory,
    onDismiss: () -> Unit,
    onConfirm: (PartCategory, String, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("0") }
    var shop by remember { mutableStateOf("自备") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动录入 · ${initialCategory.displayName}", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("型号名称") },
                    placeholder = { Text("如 RTX 4070 Super / 750W ATX3.0") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' }.take(9) },
                    label = { Text("价格（元，已有填 0）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = shop,
                    onValueChange = { shop = it },
                    label = { Text("来源备注") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onConfirm(initialCategory, title, price.toDoubleOrNull() ?: 0.0, shop) }
            ) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun CreateBuildDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Long?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建配置单", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    placeholder = { Text("如 6000元游戏主机") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it.filter(Char::isDigit).take(7) },
                    label = { Text("目标预算（可选，元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.ifBlank { "新配置" }, budget.toLongOrNull()) }) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
