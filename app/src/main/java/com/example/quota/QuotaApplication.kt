package com.example.quota

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.quota.di.AppContainer
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import java.util.Locale

class QuotaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        
        // Set default locale on startup before any activity is created
        val savedLanguage = runBlocking {
            AppContainer.userPreferencesDataStore.getLanguage().first()
        }
        Locale.setDefault(Locale(savedLanguage))
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.create(Locale(savedLanguage))
        )
    }
}
