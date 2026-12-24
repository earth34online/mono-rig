package com.monorig.app

import android.app.Application
import com.monorig.app.di.AppContainer

class MonoRigApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
