package com.mustafasaricay.campaigntrack.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mustafasaricay.campaigntrack.data.db.Campaign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Raw view into everything Room holds — bank, parse status, every structured field, the
 * scraped detail URL, and a preview of the raw text — so a scrape/structuring run can be
 * inspected directly instead of guessing from the (filtered, sorted) main list screen.
 * Each card also has a "Yeniden Dene" button that resends just that one campaign to the
 * currently selected AI provider, so a rate-limit or schema issue can be reproduced and
 * inspected one call at a time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugScreen(
    viewModel: DebugViewModel,
    onBack: () -> Unit
) {
    val campaigns by viewModel.campaigns.collectAsState()
    val retryStates by viewModel.retryStates.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Debug — Kampanyalar (${campaigns.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::clearAll) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = "Tümünü sil")
                    }
                }
            )
        }
    ) { padding ->
        if (campaigns.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Veritabanı boş.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(campaigns, key = { it.sourceUrl }) { campaign ->
                DebugCampaignCard(
                    campaign = campaign,
                    retryState = retryStates[campaign.sourceUrl],
                    onRetry = { viewModel.retryStructuring(campaign) }
                )
            }
        }
    }
}

@Composable
private fun DebugCampaignCard(
    campaign: Campaign,
    retryState: RetryState?,
    onRetry: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    campaign.title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(end = 8.dp)
                )
                RetryButton(retryState = retryState, onRetry = onRetry)
            }

            DebugLine("banka", campaign.bank)
            DebugLine("durum", campaign.parseStatus)
            DebugLine("sektör", campaign.sector ?: "-")
            DebugLine("marka", campaign.brand ?: "-")
            DebugLine("başlangıç", campaign.startDate?.let(::formatDateTime) ?: "-")
            DebugLine("bitiş", campaign.endDate?.let(::formatDateTime) ?: "-")
            DebugLine("min. harcama", campaign.minSpend?.toString() ?: "-")
            DebugLine("indirim tutarı", campaign.discountAmount?.toString() ?: "-")
            DebugLine("indirim oranı", campaign.discountRate?.toString() ?: "-")
            DebugLine("feedback", campaign.feedback.toString())
            DebugLine("tarandı", formatDateTime(campaign.fetchedAt))

            val displayedError = (retryState as? RetryState.Error)?.message ?: campaign.lastError
            if (displayedError != null) {
                Text(
                    "hata: $displayedError",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (retryState is RetryState.Success) {
                Text(
                    "Yeniden deneme başarılı",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Text(
                campaign.sourceUrl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                campaign.rawText.take(300),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun RetryButton(retryState: RetryState?, onRetry: () -> Unit) {
    if (retryState is RetryState.InProgress) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp))
        return
    }
    Button(onClick = onRetry) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(" Dene", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DebugLine(label: String, value: String) {
    Text("$label: $value", style = MaterialTheme.typography.bodySmall)
}

private fun formatDateTime(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(millis))
