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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monorig.app.data.export.BuildExporter
import com.monorig.app.data.repository.BuildStateSnapshot
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.ui.components.CreateBuildDialog
import com.monorig.app.ui.theme.LocalMonoPalette
import com.monorig.app.ui.theme.TabularNumberStyle

@Composable
fun CompareScreen(
    snapshot: BuildStateSnapshot,
    onSelectBuild: (Long) -> Unit,
    onCreateBuild: (String, Long?) -> Unit,
    onDuplicateBuild: (Long, String) -> Unit,
    onDeleteBuild: (Long) -> Unit
) {
    val p = LocalMonoPalette.current
    var showCreate by remember { mutableStateOf(false) }
    var compareIds by remember(snapshot.builds) {
        mutableStateOf(snapshot.builds.take(2).map { it.id })
    }

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("方案与对比", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.inverseBg)
                    .clickable { showCreate = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = p.inverseText, modifier = Modifier.size(14.dp))
                Text("新建", color = p.inverseText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(snapshot.builds, key = { it.id }) { b ->
                val parts = snapshot.allPartsByBuild[b.id].orEmpty()
                val total = parts.sumOf { it.lineTotalCents }
                val isActive = b.id == snapshot.activeBuild?.id
                val inCompare = b.id in compareIds

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.surface)
                        .border(1.dp, if (isActive) p.textPrimary else p.border, RoundedCornerShape(10.dp))
                        .clickable { onSelectBuild(b.id) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(b.name, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (isActive) {
                                Text(
                                    "当前",
                                    color = p.inverseText,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .background(p.inverseBg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${parts.size} 件 · ${BuildExporter.formatYuan(total)}",
                            style = TabularNumberStyle,
                            color = p.textSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (inCompare) p.inverseBg else p.bg)
                                .border(1.dp, if (inCompare) p.inverseBg else p.border, RoundedCornerShape(6.dp))
                                .clickable {
                                    compareIds = if (inCompare) {
                                        compareIds - b.id
                                    } else {
                                        (compareIds + b.id).takeLast(2)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (inCompare) "已选" else "对比",
                                color = if (inCompare) p.inverseText else p.textPrimary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { onDuplicateBuild(b.id, "${b.name} 副本") },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "复制", tint = p.textSecondary, modifier = Modifier.size(15.dp))
                        }
                        if (snapshot.builds.size > 1) {
                            IconButton(
                                onClick = { onDeleteBuild(b.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Side-by-side Diff Table
            if (compareIds.size == 2) {
                val buildA = snapshot.builds.firstOrNull { it.id == compareIds[0] }
                val buildB = snapshot.builds.firstOrNull { it.id == compareIds[1] }
                if (buildA != null && buildB != null) {
                    val partsA = snapshot.allPartsByBuild[buildA.id].orEmpty()
                    val partsB = snapshot.allPartsByBuild[buildB.id].orEmpty()
                    val totalA = partsA.sumOf { it.lineTotalCents }
                    val totalB = partsB.sumOf { it.lineTotalCents }
                    val diff = totalB - totalA
                    val allCats = (partsA.map { it.category } + partsB.map { it.category }).distinct()

                    item {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(thickness = 1.dp, color = p.border)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diff 对比", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            val diffLabel = when {
                                diff > 0 -> "B 贵 ${BuildExporter.formatYuan(diff)}"
                                diff < 0 -> "B 省 ${BuildExporter.formatYuan(-diff)}"
                                else -> "同价"
                            }
                            Text(diffLabel, style = TabularNumberStyle, color = p.textPrimary, fontSize = 13.sp)
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, p.border, RoundedCornerShape(8.dp))
                                .background(p.surface, RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("项", color = p.textSecondary, fontSize = 11.sp, modifier = Modifier.width(38.dp))
                                Text(buildA.name, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(8.dp))
                                Text(buildB.name, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(thickness = 1.dp, color = p.border)
                            for (cat in allCats) {
                                val pa = partsA.firstOrNull { it.category == cat }
                                val pb = partsB.firstOrNull { it.category == cat }
                                val changed = pa?.skuId != pb?.skuId || pa?.priceCents != pb?.priceCents
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (changed) p.surfaceElevated else p.surface)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(cat.shortCode, color = p.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pa?.title ?: "—", color = p.textPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pa?.let { BuildExporter.formatYuan(it.lineTotalCents) } ?: "—", style = TabularNumberStyle, color = p.textSecondary, fontSize = 11.sp)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pb?.title ?: "—", color = p.textPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pb?.let { BuildExporter.formatYuan(it.lineTotalCents) } ?: "—", style = TabularNumberStyle, color = p.textSecondary, fontSize = 11.sp)
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = p.border)
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text("总价", color = p.textSecondary, fontSize = 11.sp, modifier = Modifier.width(38.dp))
                                Text(BuildExporter.formatYuan(totalA), style = TabularNumberStyle, color = p.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(BuildExporter.formatYuan(totalB), style = TabularNumberStyle, color = p.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateBuildDialog(
            onDismiss = { showCreate = false },
            onCreate = { name, budget ->
                showCreate = false
                onCreateBuild(name, budget)
            }
        )
    }
}
