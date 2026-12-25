package com.example

import android.app.Application
import com.example.core.diagnostics.AppErrorLogger
import com.example.di.AppContainer

class RetailCoreApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppErrorLogger.init(this)
        container = AppContainer(this)
    }
}
