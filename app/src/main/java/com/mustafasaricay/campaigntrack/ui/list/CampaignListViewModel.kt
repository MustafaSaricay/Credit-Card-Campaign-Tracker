package com.mustafasaricay.campaigntrack.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafasaricay.campaigntrack.data.ai.CampaignStructurer
import com.mustafasaricay.campaigntrack.data.db.Bank
import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.CampaignDao
import com.mustafasaricay.campaigntrack.data.scraper.BankScraper
import com.mustafasaricay.campaigntrack.data.settings.SettingsRepository
import com.mustafasaricay.campaigntrack.domain.RefreshCampaignsUseCase
import com.mustafasaricay.campaigntrack.domain.ScoringEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CampaignListUiState(
    val campaigns: List<Campaign> = emptyList(),
    val unprocessedCount: Int = 0,
    val isRefreshing: Boolean = false,
    val hasApiKey: Boolean = true,
    val statusMessage: String? = null
)

class CampaignListViewModel(
    private val campaignDao: CampaignDao,
    private val scoringEngine: ScoringEngine,
    private val refreshUseCase: RefreshCampaignsUseCase,
    private val allScrapers: List<BankScraper>,
    private val settingsRepository: SettingsRepository,
    private val resolveStructurer: (provider: String) -> CampaignStructurer
) : ViewModel() {

    private val _uiState = MutableStateFlow(CampaignListUiState())
    val uiState: StateFlow<CampaignListUiState> = _uiState.asStateFlow()

    /** Raw, time-filtered campaigns straight from Room — re-sorted locally on every feedback tap. */
    private var rawCampaigns: List<Campaign> = emptyList()

    init {
        viewModelScope.launch {
            campaignDao.observeActive(System.currentTimeMillis()).collect { campaigns ->
                rawCampaigns = campaigns
                resort()
            }
        }
        viewModelScope.launch {
            campaignDao.observeUnprocessedCount().collect { count ->
                _uiState.update { it.copy(unprocessedCount = count) }
            }
        }
        viewModelScope.launch {
            // Whichever provider is active, the banner should reflect *that* provider's key.
            settingsRepository.selectedProvider.collect { provider ->
                _uiState.update { it.copy(hasApiKey = settingsRepository.getApiKey(provider) != null) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val provider = settingsRepository.selectedProvider.first()
            if (settingsRepository.getApiKey(provider) == null) {
                _uiState.update { it.copy(statusMessage = "Önce Ayarlar'dan API anahtarını girin") }
                return@launch
            }
            _uiState.update { it.copy(isRefreshing = true, statusMessage = null) }

            val enabledScrapers = enabledScrapers()
            val result = refreshUseCase.refresh(enabledScrapers, resolveStructurer(provider))

            val message = buildString {
                append("${result.newCampaigns} yeni kampanya bulundu")
                if (result.failedToStructure > 0) append(", ${result.failedToStructure} işlenemedi")
                if (result.banksFailed.isNotEmpty()) append(" (${result.banksFailed.joinToString()} taranamadı)")
            }
            _uiState.update { it.copy(isRefreshing = false, statusMessage = message) }
        }
    }

    fun setFeedback(campaign: Campaign, feedback: Int) {
        viewModelScope.launch {
            campaignDao.setFeedback(campaign.sourceUrl, feedback)
            scoringEngine.recordFeedback(campaign, feedback)
            rawCampaigns = rawCampaigns.map {
                if (it.sourceUrl == campaign.sourceUrl) it.copy(feedback = feedback) else it
            }
            resort()
        }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private suspend fun resort() {
        val sorted = scoringEngine.sortByPreference(rawCampaigns)
        _uiState.update { it.copy(campaigns = sorted) }
    }

    private suspend fun enabledScrapers(): List<BankScraper> {
        val worldOn = settingsRepository.worldEnabled.first()
        val bankkartOn = settingsRepository.bankkartEnabled.first()
        return allScrapers.filter { scraper ->
            when (scraper.bankId) {
                Bank.WORLD -> worldOn
                Bank.BANKKART -> bankkartOn
                else -> true
            }
        }
    }
}
