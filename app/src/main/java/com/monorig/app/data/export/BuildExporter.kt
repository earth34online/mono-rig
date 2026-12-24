package com.monorig.app.data.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CompatibilityReport
import com.monorig.app.domain.model.PcBuild
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BuildExporter {

    fun formatYuan(cents: Long): String {
        val abs = kotlin.math.abs(cents)
        val yuan = abs / 100
        val rem = abs % 100
        val formatted = if (rem == 0L) {
            String.format(Locale.US, "%,d", yuan)
        } else {
            String.format(Locale.US, "%,d.%02d", yuan, rem)
        }
        return if (cents < 0) "-¥$formatted" else "¥$formatted"
    }

    fun toMarkdown(build: PcBuild, parts: List<BuildPart>, report: CompatibilityReport): String {
        val total = parts.sumOf { it.lineTotalCents }
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())
        return buildString {
            appendLine("# ${build.name}")
            appendLine()
            for (p in parts) {
                val qty = if (p.quantity > 1) " ×${p.quantity}" else ""
                appendLine("- **[${p.category.shortCode}]** ${p.title}$qty — ${formatYuan(p.lineTotalCents)}（${p.shopTier.label} · ${p.shopName}）")
            }
            appendLine()
            appendLine("**总价**：${formatYuan(total)}")
            build.budgetCents?.let { b ->
                val diff = b - total
                val tag = if (diff >= 0) "剩余 ${formatYuan(diff)}" else "超预算 ${formatYuan(-diff)}"
                appendLine("**预算**：${formatYuan(b)}（$tag）")
            }
            if (report.power.estimatedPeakWatts > 0) {
                appendLine("**功耗**：估算 ${report.power.estimatedPeakWatts}W / 建议电源 ≥${report.power.recommendedPsuWatts}W")
            }
            if (report.issues.isEmpty()) {
                appendLine("**兼容**：已选配件未发现冲突")
            } else {
                appendLine("**兼容提醒**：${report.errorCount} 冲突 / ${report.warningCount} 注意")
                for (i in report.issues) {
                    appendLine("  - ${i.title}：${i.detail}")
                }
            }
            appendLine()
            append("MonoRig 素装 · $dateStr")
        }
    }

    fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("MonoRig配置单", text))
    }

    suspend fun exportAndSharePoster(
        context: Context,
        build: PcBuild,
        parts: List<BuildPart>,
        report: CompatibilityReport
    ): File = withContext(Dispatchers.IO) {
        val width = 1080
        val headerH = 220
        val rowH = 156
        val issueH = if (report.issues.isEmpty()) 0 else 64 + report.issues.size * 52
        val footerH = 210
        val totalHeight = (headerH + parts.size.coerceAtLeast(1) * rowH + issueH + footerH).coerceAtLeast(640)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#09090B") }
        val gray = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#71717A") }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E4E7")
            strokeWidth = 2f
        }
        val titlePaint = Paint(black).apply {
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(gray).apply { textSize = 28f }
        val partTitlePaint = Paint(black).apply {
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pricePaint = Paint(black).apply {
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Header
        canvas.drawText("MONORIG · 素装", 56f, 84f, subPaint)
        canvas.drawText(build.name, 56f, 152f, titlePaint)
        val dateStr = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val datePaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(dateStr, width - 56f, 84f, datePaint)
        canvas.drawLine(56f, 196f, width - 56f, 196f, black.apply { strokeWidth = 3f })

        val loader = ImageLoader(context)
        var y = headerH.toFloat()

        for (p in parts) {
            val imgBox = RectF(56f, y + 18f, 176f, y + 138f)
            val thumb = p.imageUrl?.takeIf { it.startsWith("http") }?.let { url ->
                runCatching {
                    val req = ImageRequest.Builder(context).data(url).size(240).build()
                    val res = loader.execute(req)
                    (res as? SuccessResult)?.image?.toBitmap()
                }.getOrNull()
            }
            if (thumb != null) {
                canvas.drawBitmap(thumb, null, imgBox, null)
            } else {
                val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4F4F5") }
                canvas.drawRoundRect(imgBox, 12f, 12f, ph)
            }
            val borderP = Paint(linePaint).apply { style = Paint.Style.STROKE }
            canvas.drawRoundRect(imgBox, 12f, 12f, borderP)

            // Tag pill
            val badgeText = "${p.category.shortCode} · ${p.shopTier.label}"
            val badgeW = badgeTextPaint.measureText(badgeText) + 24f
            canvas.drawRoundRect(RectF(200f, y + 20f, 200f + badgeW, y + 54f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#09090B") })
            canvas.drawText(badgeText, 212f, y + 45f, badgeTextPaint)

            val shortTitle = if (p.title.length > 26) p.title.take(26) + "…" else p.title
            canvas.drawText(shortTitle, 200f, y + 96f, partTitlePaint)
            val qtyStr = if (p.quantity > 1) " ×${p.quantity}" else ""
            canvas.drawText("${p.shopName}$qtyStr", 200f, y + 134f, subPaint)

            canvas.drawText(formatYuan(p.lineTotalCents), width - 56f, y + 94f, pricePaint)
            canvas.drawLine(56f, y + rowH - 2f, width - 56f, y + rowH - 2f, linePaint)
            y += rowH
        }

        if (report.issues.isNotEmpty()) {
            y += 26f
            canvas.drawText("兼容提醒（${report.errorCount}冲突 / ${report.warningCount}注意）", 56f, y + 24f, partTitlePaint)
            y += 48f
            for (issue in report.issues) {
                canvas.drawText("· ${issue.title}：${issue.detail.take(36)}", 56f, y + 28f, subPaint)
                y += 52f
            }
        }

        // Footer total
        val total = parts.sumOf { it.lineTotalCents }
        y += 24f
        canvas.drawLine(56f, y, width - 56f, y, Paint(black).apply { strokeWidth = 3f })
        canvas.drawText("总价", 56f, y + 76f, subPaint)
        canvas.drawText(formatYuan(total), width - 56f, y + 84f, Paint(pricePaint).apply { textSize = 54f })
        val powerInfo = if (report.power.estimatedPeakWatts > 0) {
            "估算功耗 ${report.power.estimatedPeakWatts}W · 建议电源 ≥${report.power.recommendedPsuWatts}W"
        } else {
            "MonoRig 素装 · 京东实时底价"
        }
        canvas.drawText(powerInfo, 56f, y + 140f, subPaint)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "monorig_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }

        // Also save to system gallery Pictures/MonoRig
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MonoRig")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            }
        }
        bitmap.recycle()

        withContext(Dispatchers.Main) {
            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "分享配置长图").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        file
    }
}
