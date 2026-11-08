package com.lokey.tv

import android.app.Application
import android.content.Context
import android.content.IntentFilter
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.receiver.ScreenStateReceiver
import com.lokey.tv.util.LocaleHelper

class LokeyApp : Application() {

    lateinit var preferencesManager: PreferencesManager
        private set

    private val screenStateReceiver = ScreenStateReceiver()

    override fun attachBaseContext(base: Context) {
        val prefs = PreferencesManager(base)
        val contextWithLocale = LocaleHelper.applyLocale(base, prefs.selectedLanguage)
        super.attachBaseContext(contextWithLocale)
    }

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)

        // Register receiver for TV Wake/Sleep and Screensaver exit
        val filter = IntentFilter().apply {
            addAction(android.content.Intent.ACTION_SCREEN_ON)
            addAction(android.content.Intent.ACTION_SCREEN_OFF)
            addAction(android.content.Intent.ACTION_DREAMING_STOPPED)
        }
        registerReceiver(screenStateReceiver, filter)
    }
}
