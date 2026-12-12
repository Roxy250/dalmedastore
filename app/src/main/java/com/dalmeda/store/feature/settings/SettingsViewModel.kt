package com.dalmeda.store.feature.settings

import androidx.lifecycle.ViewModel
import com.dalmeda.store.core.settings.AppSettings
import com.dalmeda.store.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(private val settings: AppSettings) : ViewModel() {
    val language: StateFlow<AppLanguage> = settings.language

    fun setLanguage(language: AppLanguage) = settings.setLanguage(language)
}
