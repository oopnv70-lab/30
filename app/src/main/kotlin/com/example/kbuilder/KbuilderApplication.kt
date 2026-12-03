package com.example.kbuilder

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class KbuilderApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val language = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "zh")
            ?: "zh"
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(language),
        )
    }

    companion object {
        const val PREFS = "kbuilder"
        const val KEY_LANGUAGE = "language"
    }
}
