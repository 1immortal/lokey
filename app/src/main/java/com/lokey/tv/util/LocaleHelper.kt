package com.lokey.tv.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object LocaleHelper {

    const val LANG_SYSTEM = "system"
    const val LANG_ENGLISH = "en"
    const val LANG_HEBREW = "iw" // standard Android Hebrew code (also covers 'he')

    fun applyLocale(context: Context, languageCode: String): Context {
        if (languageCode == LANG_SYSTEM) {
            return context
        }

        val targetLocale = when (languageCode) {
            LANG_HEBREW, "he" -> Locale("iw")
            else -> Locale(languageCode)
        }
        Locale.setDefault(targetLocale)

        val config = Configuration(context.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(targetLocale))
        } else {
            @Suppress("DEPRECATION")
            config.locale = targetLocale
        }

        return context.createConfigurationContext(config)
    }
}
