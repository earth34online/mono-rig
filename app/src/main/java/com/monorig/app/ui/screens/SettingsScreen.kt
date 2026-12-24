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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monorig.app.domain.model.AppPreferences
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ThemeMode
import com.monorig.app.ui.theme.LocalMonoPalette

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onSetTheme: (ThemeMode) -> Unit,
    onSetStrictMono: (Boolean) -> Unit,
    onUpdateFilter: ((ShopFilterConfig) -> ShopFilterConfig) -> Unit,
    onOpenJdLogin: () -> Unit,
    onClearJdCookies: () -> Unit,
    onCopyBackupJson: () -> Unit,
    onImportBackupJson: (String) -> Unit
) {
    val p = LocalMonoPalette.current
    var showImportDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("设置", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionTitle("外观")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val active = prefs.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) p.inverseBg else p.surface)
                                .border(1.dp, if (active) p.inverseBg else p.border, RoundedCornerShape(8.dp))
                                .clickable { onSetTheme(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, color = if (active) p.inverseText else p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow("纯粹黑白（关闭告警强调色）", prefs.strictMonochrome, onSetStrictMono)
            }

            item {
                val f = prefs.shopFilter
                SectionTitle("合格商家规则")
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .background(p.surface, RoundedCornerShape(10.dp))
                ) {
                    ToggleRow("京东自营", f.allowJdSelf) { v -> onUpdateFilter { it.copy(allowJdSelf = v) } }
                    HorizontalDivider(color = p.border)
                    ToggleRow("品牌旗舰店 / 授权专卖店", f.allowBrandOfficial) { v -> onUpdateFilter { it.copy(allowBrandOfficial = v) } }
                    HorizontalDivider(color = p.border)
                    ToggleRow("高口碑第三方老店", f.allowTrustedVeteran) { v -> onUpdateFilter { it.copy(allowTrustedVeteran = v) } }
                    HorizontalDivider(color = p.border)
                    ToggleRow("过滤周边与异常低价", f.filterAccessoriesAndOutliers) { v -> onUpdateFilter { it.copy(filterAccessoriesAndOutliers = v) } }
                    HorizontalDivider(color = p.border)
                    ToggleRow("允许高口碑 CPU 散片", f.allowBulkCpu) { v -> onUpdateFilter { it.copy(allowBulkCpu = v) } }
                    HorizontalDivider(color = p.border)
                    ChoiceRow(
                        label = "老店最低好评率",
                        options = listOf(95.0 to "95%", 97.0 to "97%", 98.0 to "98%", 99.0 to "99%"),
                        selected = f.minGoodRatePercent,
                        onSelect = { rate -> onUpdateFilter { it.copy(minGoodRatePercent = rate) } }
                    )
                    HorizontalDivider(color = p.border)
                    ChoiceRow(
                        label = "老店最少评价数",
                        options = listOf(100 to "100+", 200 to "200+", 500 to "500+", 1000 to "1000+"),
                        selected = f.minCommentCount,
                        onSelect = { cnt -> onUpdateFilter { it.copy(minCommentCount = cnt) } }
                    )
                }
            }

            item {
                SectionTitle("京东账号（仅存本机 Cookie）")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoButton("登录京东", primary = true, modifier = Modifier.weight(1f), onClick = onOpenJdLogin)
                    MonoButton("清除登录态", primary = false, modifier = Modifier.weight(1f), onClick = onClearJdCookies)
                }
            }

            item {
                SectionTitle("配置单本地备份")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoButton("复制 JSON", primary = false, modifier = Modifier.weight(1f), onClick = onCopyBackupJson)
                    MonoButton("粘贴导入", primary = false, modifier = Modifier.weight(1f), onClick = { showImportDialog = true })
                }
            }
        }
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("导入 JSON 备份", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    placeholder = { Text("粘贴备份 JSON") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = jsonInput.isNotBlank(),
                    onClick = {
                        showImportDialog = false
                        onImportBackupJson(jsonInput)
                    }
                ) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    val p = LocalMonoPalette.current
    Text(title, color = p.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val p = LocalMonoPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = p.textPrimary, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.inverseText,
                checkedTrackColor = p.inverseBg,
                uncheckedThumbColor = p.textSecondary,
                uncheckedTrackColor = p.surfaceElevated,
                uncheckedBorderColor = p.border
            )
        )
    }
}

@Composable
private fun <T> ChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val p = LocalMonoPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Text(label, color = p.textPrimary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) p.inverseBg else p.bg)
                        .border(1.dp, if (active) p.inverseBg else p.border, RoundedCornerShape(6.dp))
                        .clickable { onSelect(value) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text, color = if (active) p.inverseText else p.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MonoButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalMonoPalette.current
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) p.inverseBg else p.surface)
            .border(1.dp, if (primary) p.inverseBg else p.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) p.inverseText else p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
