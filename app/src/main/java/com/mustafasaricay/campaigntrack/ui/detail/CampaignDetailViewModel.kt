package com.mustafasaricay.campaigntrack.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.CampaignDao
import com.mustafasaricay.campaigntrack.domain.ScoringEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CampaignDetailViewModel(
    private val sourceUrl: String,
    private val campaignDao: CampaignDao,
    private val scoringEngine: ScoringEngine
) : ViewModel() {

    private val _campaign = MutableStateFlow<Campaign?>(null)
    val campaign: StateFlow<Campaign?> = _campaign.asStateFlow()

    init {
        viewModelScope.launch {
            _campaign.value = campaignDao.findBySourceUrl(sourceUrl)
        }
    }

    fun setFeedback(feedback: Int) {
        val current = _campaign.value ?: return
        viewModelScope.launch {
            campaignDao.setFeedback(sourceUrl, feedback)
            scoringEngine.recordFeedback(current, feedback)
            _campaign.value = current.copy(feedback = feedback)
        }
    }
}
