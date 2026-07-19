package com.mustafasaricay.campaigntrack.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafasaricay.campaigntrack.data.ai.AiProvider
import com.mustafasaricay.campaigntrack.data.db.Bank
import com.mustafasaricay.campaigntrack.data.settings.SettingsRepository
import com.mustafasaricay.campaigntrack.work.WorkScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val selectedProvider: String = AiProvider.CLAUDE,
    val claudeApiKey: String = "",
    val geminiApiKey: String = "",
    val refreshIntervalHours: Int = SettingsRepository.DEFAULT_REFRESH_INTERVAL_HOURS,
    val worldEnabled: Boolean = true,
    val bankkartEnabled: Boolean = true,
    val savedMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            claudeApiKey = settingsRepository.getApiKey(AiProvider.CLAUDE).orEmpty(),
            geminiApiKey = settingsRepository.getApiKey(AiProvider.GEMINI).orEmpty()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.selectedProvider.collect { provider ->
                _uiState.update { it.copy(selectedProvider = provider) }
            }
        }
        viewModelScope.launch {
            settingsRepository.refreshIntervalHours.collect { hours ->
                _uiState.update { it.copy(refreshIntervalHours = hours) }
            }
        }
        viewModelScope.launch {
            settingsRepository.worldEnabled.collect { enabled ->
                _uiState.update { it.copy(worldEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            settingsRepository.bankkartEnabled.collect { enabled ->
                _uiState.update { it.copy(bankkartEnabled = enabled) }
            }
        }
    }

    fun setProvider(provider: String) {
        viewModelScope.launch { settingsRepository.setProvider(provider) }
    }

    fun saveApiKey(provider: String, key: String) {
        settingsRepository.setApiKey(provider, key)
        _uiState.update {
            val withKey = when (provider) {
                AiProvider.GEMINI -> it.copy(geminiApiKey = key)
                else -> it.copy(claudeApiKey = key)
            }
            withKey.copy(savedMessage = "Anahtar kaydedildi")
        }
    }

    fun setRefreshInterval(hours: Int) {
        viewModelScope.launch { settingsRepository.setRefreshIntervalHours(hours) }
        // Reschedule immediately so a shorter interval doesn't wait for the old one to elapse.
        WorkScheduler.schedulePeriodic(appContext, hours)
    }

    fun setBankEnabled(bank: String, enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBankEnabled(bank, enabled) }
    }

    fun consumeSavedMessage() {
        _uiState.update { it.copy(savedMessage = null) }
    }

    companion object {
        val trackedBanks = listOf(Bank.WORLD to "Yapı Kredi World", Bank.BANKKART to "Ziraat Bankkart")
        val providers = listOf(
            AiProvider.CLAUDE to "Claude",
            AiProvider.GEMINI to "Gemini (ücretsiz test)"
        )
    }
}
