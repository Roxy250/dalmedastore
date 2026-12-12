package com.dalmeda.store

import android.app.Application
import com.dalmeda.store.di.AppContainer

class DAlmedaApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
