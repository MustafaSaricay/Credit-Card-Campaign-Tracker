package com.mustafasaricay.campaigntrack.ui.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafasaricay.campaigntrack.data.ai.CampaignStructurer
import com.mustafasaricay.campaigntrack.data.ai.StructureOutcome
import com.mustafasaricay.campaigntrack.data.ai.UnstructuredCampaign
import com.mustafasaricay.campaigntrack.data.ai.parseIsoDate
import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.CampaignDao
import com.mustafasaricay.campaigntrack.data.db.ParseStatus
import com.mustafasaricay.campaigntrack.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI-facing state of a single campaign's manual retry, keyed by [Campaign.sourceUrl]. */
sealed interface RetryState {
    data object InProgress : RetryState
    data object Success : RetryState
    data class Error(val message: String) : RetryState
}

/**
 * Backs the debug screen: every row Room actually holds, unfiltered by expiry or parse
 * status — the point is to see exactly what a scrape + structuring pass produced,
 * including "raw_only" rows the main list screen would otherwise hide behind a banner.
 * Also lets you retry structuring a single campaign on demand, so a rate-limit or schema
 * problem can be reproduced and inspected one call at a time instead of guessing from a
 * full batched refresh.
 */
class DebugViewModel(
    private val campaignDao: CampaignDao,
    private val settingsRepository: SettingsRepository,
    private val resolveStructurer: (provider: String) -> CampaignStructurer
) : ViewModel() {

    val campaigns: StateFlow<List<Campaign>> = campaignDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _retryStates = MutableStateFlow<Map<String, RetryState>>(emptyMap())
    val retryStates: StateFlow<Map<String, RetryState>> = _retryStates.asStateFlow()

    fun clearAll() {
        viewModelScope.launch { campaignDao.deleteAll() }
    }

    /** Sends just this one campaign's raw text to the currently selected AI provider. */
    fun retryStructuring(campaign: Campaign) {
        viewModelScope.launch {
            setRetryState(campaign.sourceUrl, RetryState.InProgress)

            val provider = settingsRepository.selectedProvider.first()
            if (settingsRepository.getApiKey(provider) == null) {
                setRetryState(campaign.sourceUrl, RetryState.Error("$provider için API anahtarı girilmemiş"))
                return@launch
            }

            val outcome = resolveStructurer(provider)
                .structureCampaigns(listOf(UnstructuredCampaign(campaign.title, campaign.rawText)))
                .firstOrNull()

            when (outcome) {
                is StructureOutcome.Success -> {
                    val structured = outcome.campaign
                    campaignDao.upsert(
                        campaign.copy(
                            brand = structured.brand,
                            sector = structured.sector,
                            startDate = structured.startDate?.let(::parseIsoDate),
                            endDate = structured.endDate?.let(::parseIsoDate) ?: campaign.endDate,
                            minSpend = structured.minSpend,
                            discountAmount = structured.discountAmount,
                            discountRate = structured.discountRate,
                            parseStatus = ParseStatus.OK,
                            lastError = null
                        )
                    )
                    setRetryState(campaign.sourceUrl, RetryState.Success)
                }
                is StructureOutcome.Failure -> {
                    campaignDao.upsert(campaign.copy(lastError = outcome.message))
                    setRetryState(campaign.sourceUrl, RetryState.Error(outcome.message))
                }
                null -> setRetryState(campaign.sourceUrl, RetryState.Error("Boş yanıt"))
            }
        }
    }

    private fun setRetryState(sourceUrl: String, state: RetryState) {
        _retryStates.update { it + (sourceUrl to state) }
    }
}
