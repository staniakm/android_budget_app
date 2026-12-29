package com.example.internetapi

import android.app.Application
import com.example.internetapi.config.applyStoredHostAddress
import com.example.internetapi.config.keepScreensClearOfSystemBars
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class BaseApplication: Application() {
    override fun onCreate() {
        super.onCreate()
        // Here, because after a process restart MainActivity may not be the first screen.
        applyStoredHostAddress(this)
        keepScreensClearOfSystemBars(this)
    }
}