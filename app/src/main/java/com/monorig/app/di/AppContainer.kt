package com.monorig.app.di

import android.content.Context
import com.monorig.app.data.jd.JdScraperController
import com.monorig.app.data.local.MonoRigDatabase
import com.monorig.app.data.local.PreferencesStore
import com.monorig.app.data.repository.MonoRigRepository
import com.monorig.app.domain.compatibility.CompatibilityEngine
import com.monorig.app.domain.filter.QualifiedShopFilter
import com.monorig.app.domain.parser.HardwareSpecCatalog
import com.monorig.app.domain.parser.HardwareTitleParser

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val specsJson: String by lazy {
        appContext.assets.open("hardware_specs.json").bufferedReader().use { it.readText() }
    }

    private val parserJs: String by lazy {
        appContext.assets.open("jd_parser.js").bufferedReader().use { it.readText() }
    }

    val database: MonoRigDatabase by lazy { MonoRigDatabase(appContext) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(appContext) }
    val hardwareCatalog: HardwareSpecCatalog by lazy { HardwareSpecCatalog.fromJson(specsJson) }
    val titleParser: HardwareTitleParser by lazy { HardwareTitleParser(hardwareCatalog) }
    val shopFilter: QualifiedShopFilter by lazy { QualifiedShopFilter() }
    val compatibilityEngine: CompatibilityEngine by lazy { CompatibilityEngine() }
    val scraperController: JdScraperController by lazy { JdScraperController(parserJs) }

    val repository: MonoRigRepository by lazy {
        MonoRigRepository(
            db = database,
            prefsStore = preferencesStore,
            scraper = scraperController,
            shopFilter = shopFilter,
            titleParser = titleParser,
            compatibilityEngine = compatibilityEngine
        )
    }
}
