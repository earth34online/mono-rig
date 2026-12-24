package com.monorig.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.monorig.app.domain.model.BuildPart
import com.monorig.app.domain.model.CandidateCacheBundle
import com.monorig.app.domain.model.ParsedHardwareSpecs
import com.monorig.app.domain.model.PartCategory
import com.monorig.app.domain.model.PcBuild
import com.monorig.app.domain.model.PricePoint
import com.monorig.app.domain.model.ShopTier
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Calendar

class MonoRigDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE builds (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                budget_cents INTEGER,
                use_cpu_mb_bundle INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE build_parts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                build_id INTEGER NOT NULL,
                category TEXT NOT NULL,
                quantity INTEGER NOT NULL DEFAULT 1,
                is_custom_locked INTEGER NOT NULL DEFAULT 0,
                sku_id TEXT,
                title TEXT NOT NULL,
                image_url TEXT,
                price_cents INTEGER NOT NULL,
                previous_price_cents INTEGER,
                shop_name TEXT NOT NULL,
                shop_tier TEXT NOT NULL,
                good_rate_percent REAL,
                comment_count INTEGER,
                product_url TEXT,
                parsed_specs_json TEXT NOT NULL,
                cached_candidates_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY(build_id) REFERENCES builds(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_parts_build ON build_parts(build_id)")
        db.execSQL(
            """
            CREATE TABLE price_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sku_id TEXT NOT NULL,
                price_cents INTEGER NOT NULL,
                shop_name TEXT NOT NULL,
                recorded_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_history_sku ON price_history(sku_id, recorded_at)")

        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("name", "默认配置")
            putNull("budget_cents")
            put("use_cpu_mb_bundle", 0)
            put("note", "")
            put("created_at", now)
            put("updated_at", now)
        }
        db.insert("builds", null, cv)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getAllBuilds(): List<PcBuild> {
        val list = mutableListOf<PcBuild>()
        readableDatabase.rawQuery(
            "SELECT id, name, budget_cents, use_cpu_mb_bundle, note, created_at, updated_at FROM builds ORDER BY updated_at DESC, id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += PcBuild(
                    id = c.getLong(0),
                    name = c.getString(1),
                    budgetCents = if (c.isNull(2)) null else c.getLong(2),
                    useCpuMbBundle = c.getInt(3) == 1,
                    note = c.getString(4) ?: "",
                    createdAt = c.getLong(5),
                    updatedAt = c.getLong(6)
                )
            }
        }
        return list
    }

    fun insertBuild(name: String, budgetCents: Long?, useBundle: Boolean, note: String = ""): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("name", name)
            if (budgetCents != null) put("budget_cents", budgetCents) else putNull("budget_cents")
            put("use_cpu_mb_bundle", if (useBundle) 1 else 0)
            put("note", note)
            put("created_at", now)
            put("updated_at", now)
        }
        return writableDatabase.insert("builds", null, cv)
    }

    fun updateBuild(buildId: Long, name: String? = null, budgetCents: Long? = null, clearBudget: Boolean = false, useBundle: Boolean? = null) {
        val cv = ContentValues().apply {
            if (name != null) put("name", name)
            if (clearBudget) putNull("budget_cents") else if (budgetCents != null) put("budget_cents", budgetCents)
            if (useBundle != null) put("use_cpu_mb_bundle", if (useBundle) 1 else 0)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update("builds", cv, "id = ?", arrayOf(buildId.toString()))
    }

    fun touchBuild(buildId: Long) {
        val cv = ContentValues().apply { put("updated_at", System.currentTimeMillis()) }
        writableDatabase.update("builds", cv, "id = ?", arrayOf(buildId.toString()))
    }

    fun deleteBuild(buildId: Long) {
        writableDatabase.delete("builds", "id = ?", arrayOf(buildId.toString()))
    }

    fun getPartsForBuild(buildId: Long): List<BuildPart> {
        val list = mutableListOf<BuildPart>()
        readableDatabase.rawQuery(
            """
            SELECT id, build_id, category, quantity, is_custom_locked, sku_id, title, image_url,
                   price_cents, previous_price_cents, shop_name, shop_tier, good_rate_percent,
                   comment_count, product_url, parsed_specs_json, cached_candidates_json, updated_at
            FROM build_parts WHERE build_id = ? ORDER BY id ASC
            """.trimIndent(),
            arrayOf(buildId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val category = runCatching { PartCategory.valueOf(c.getString(2)) }.getOrDefault(PartCategory.PERIPHERAL)
                val tier = runCatching { ShopTier.valueOf(c.getString(11)) }.getOrDefault(ShopTier.CUSTOM)
                val specs = runCatching {
                    json.decodeFromString(ParsedHardwareSpecs.serializer(), c.getString(15))
                }.getOrDefault(ParsedHardwareSpecs())
                val cache = runCatching {
                    json.decodeFromString(CandidateCacheBundle.serializer(), c.getString(16))
                }.getOrDefault(CandidateCacheBundle())

                list += BuildPart(
                    id = c.getLong(0),
                    buildId = c.getLong(1),
                    category = category,
                    quantity = c.getInt(3).coerceAtLeast(1),
                    isCustomLocked = c.getInt(4) == 1,
                    skuId = if (c.isNull(5)) null else c.getString(5),
                    title = c.getString(6),
                    imageUrl = if (c.isNull(7)) null else c.getString(7),
                    priceCents = c.getLong(8),
                    previousPriceCents = if (c.isNull(9)) null else c.getLong(9),
                    shopName = c.getString(10),
                    shopTier = tier,
                    goodRatePercent = if (c.isNull(12)) null else c.getDouble(12),
                    commentCount = if (c.isNull(13)) null else c.getInt(13),
                    productUrl = if (c.isNull(14)) null else c.getString(14),
                    specs = specs,
                    candidateCache = cache,
                    updatedAt = c.getLong(17)
                )
            }
        }
        return list
    }

    fun getAllPartsMap(): Map<Long, List<BuildPart>> {
        val builds = getAllBuilds()
        return builds.associate { it.id to getPartsForBuild(it.id) }
    }

    fun upsertPart(part: BuildPart, replaceSingleSlot: Boolean): Long {
        val db = writableDatabase
        var resultId = part.id
        db.beginTransaction()
        try {
            val cv = partToValues(part)
            if (part.id > 0L) {
                db.update("build_parts", cv, "id = ?", arrayOf(part.id.toString()))
                resultId = part.id
            } else {
                if (replaceSingleSlot) {
                    db.delete(
                        "build_parts",
                        "build_id = ? AND category = ?",
                        arrayOf(part.buildId.toString(), part.category.name)
                    )
                }
                resultId = db.insert("build_parts", null, cv)
            }
            touchBuild(part.buildId)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return resultId
    }

    fun updatePartQuantity(partId: Long, newQuantity: Int) {
        val safeQty = newQuantity.coerceIn(1, 99)
        val cv = ContentValues().apply {
            put("quantity", safeQty)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update("build_parts", cv, "id = ?", arrayOf(partId.toString()))
    }

    fun updatePartLock(partId: Long, locked: Boolean) {
        val cv = ContentValues().apply {
            put("is_custom_locked", if (locked) 1 else 0)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update("build_parts", cv, "id = ?", arrayOf(partId.toString()))
    }

    fun deletePart(partId: Long) {
        writableDatabase.delete("build_parts", "id = ?", arrayOf(partId.toString()))
    }

    fun duplicateBuild(sourceBuildId: Long, newName: String): Long {
        val source = getAllBuilds().firstOrNull { it.id == sourceBuildId } ?: return -1L
        val parts = getPartsForBuild(sourceBuildId)
        val newId = insertBuild(newName, source.budgetCents, source.useCpuMbBundle, source.note)
        for (p in parts) {
            upsertPart(p.copy(id = 0L, buildId = newId), replaceSingleSlot = false)
        }
        return newId
    }

    fun recordPricePoint(skuId: String, priceCents: Long, shopName: String, timestamp: Long = System.currentTimeMillis()) {
        if (skuId.isBlank() || priceCents <= 0L) return
        val existing = getPriceHistory(skuId)
        val last = existing.lastOrNull()
        if (last != null && last.priceCents == priceCents && isSameDay(last.recordedAt, timestamp)) {
            return
        }
        val cv = ContentValues().apply {
            put("sku_id", skuId)
            put("price_cents", priceCents)
            put("shop_name", shopName)
            put("recorded_at", timestamp)
        }
        writableDatabase.insert("price_history", null, cv)
    }

    fun getPriceHistory(skuId: String): List<PricePoint> {
        if (skuId.isBlank()) return emptyList()
        val list = mutableListOf<PricePoint>()
        readableDatabase.rawQuery(
            "SELECT sku_id, price_cents, shop_name, recorded_at FROM price_history WHERE sku_id = ? ORDER BY recorded_at ASC LIMIT 60",
            arrayOf(skuId)
        ).use { c ->
            while (c.moveToNext()) {
                list += PricePoint(
                    skuId = c.getString(0),
                    priceCents = c.getLong(1),
                    shopName = c.getString(2),
                    recordedAt = c.getLong(3)
                )
            }
        }
        return list
    }

    @Serializable
    data class BackupPart(
        val category: String,
        val quantity: Int,
        val isCustomLocked: Boolean,
        val skuId: String?,
        val title: String,
        val imageUrl: String?,
        val priceCents: Long,
        val previousPriceCents: Long?,
        val shopName: String,
        val shopTier: String,
        val goodRatePercent: Double?,
        val commentCount: Int?,
        val productUrl: String?,
        val specs: ParsedHardwareSpecs
    )

    @Serializable
    data class BackupBuild(
        val name: String,
        val budgetCents: Long?,
        val useCpuMbBundle: Boolean,
        val note: String,
        val parts: List<BackupPart>
    )

    @Serializable
    data class BackupEnvelope(
        val version: Int = 1,
        val exportedAt: Long,
        val builds: List<BackupBuild>
    )

    fun exportBackupJson(): String {
        val builds = getAllBuilds().map { b ->
            val parts = getPartsForBuild(b.id).map { p ->
                BackupPart(
                    category = p.category.name,
                    quantity = p.quantity,
                    isCustomLocked = p.isCustomLocked,
                    skuId = p.skuId,
                    title = p.title,
                    imageUrl = p.imageUrl,
                    priceCents = p.priceCents,
                    previousPriceCents = p.previousPriceCents,
                    shopName = p.shopName,
                    shopTier = p.shopTier.name,
                    goodRatePercent = p.goodRatePercent,
                    commentCount = p.commentCount,
                    productUrl = p.productUrl,
                    specs = p.specs
                )
            }
            BackupBuild(b.name, b.budgetCents, b.useCpuMbBundle, b.note, parts)
        }
        return json.encodeToString(
            BackupEnvelope.serializer(),
            BackupEnvelope(exportedAt = System.currentTimeMillis(), builds = builds)
        )
    }

    fun importBackupJson(rawJson: String): Int {
        val envelope = json.decodeFromString(BackupEnvelope.serializer(), rawJson)
        var imported = 0
        for (b in envelope.builds) {
            val newId = insertBuild(b.name, b.budgetCents, b.useCpuMbBundle, b.note)
            for (p in b.parts) {
                val cat = runCatching { PartCategory.valueOf(p.category) }.getOrDefault(PartCategory.PERIPHERAL)
                val tier = runCatching { ShopTier.valueOf(p.shopTier) }.getOrDefault(ShopTier.CUSTOM)
                upsertPart(
                    BuildPart(
                        id = 0L,
                        buildId = newId,
                        category = cat,
                        quantity = p.quantity,
                        isCustomLocked = p.isCustomLocked,
                        skuId = p.skuId,
                        title = p.title,
                        imageUrl = p.imageUrl,
                        priceCents = p.priceCents,
                        previousPriceCents = p.previousPriceCents,
                        shopName = p.shopName,
                        shopTier = tier,
                        goodRatePercent = p.goodRatePercent,
                        commentCount = p.commentCount,
                        productUrl = p.productUrl,
                        specs = p.specs,
                        candidateCache = CandidateCacheBundle(),
                        updatedAt = System.currentTimeMillis()
                    ),
                    replaceSingleSlot = false
                )
            }
            imported++
        }
        return imported
    }

    private fun partToValues(part: BuildPart): ContentValues = ContentValues().apply {
        put("build_id", part.buildId)
        put("category", part.category.name)
        put("quantity", part.quantity.coerceAtLeast(1))
        put("is_custom_locked", if (part.isCustomLocked) 1 else 0)
        if (part.skuId != null) put("sku_id", part.skuId) else putNull("sku_id")
        put("title", part.title)
        if (part.imageUrl != null) put("image_url", part.imageUrl) else putNull("image_url")
        put("price_cents", part.priceCents)
        if (part.previousPriceCents != null) put("previous_price_cents", part.previousPriceCents) else putNull("previous_price_cents")
        put("shop_name", part.shopName)
        put("shop_tier", part.shopTier.name)
        if (part.goodRatePercent != null) put("good_rate_percent", part.goodRatePercent) else putNull("good_rate_percent")
        if (part.commentCount != null) put("comment_count", part.commentCount) else putNull("comment_count")
        if (part.productUrl != null) put("product_url", part.productUrl) else putNull("product_url")
        put("parsed_specs_json", json.encodeToString(ParsedHardwareSpecs.serializer(), part.specs))
        put("cached_candidates_json", json.encodeToString(CandidateCacheBundle.serializer(), part.candidateCache))
        put("updated_at", part.updatedAt)
    }

    private fun isSameDay(a: Long, b: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = a }
        val cb = Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    companion object {
        private const val DB_NAME = "monorig.db"
        private const val DB_VERSION = 1
    }
}
