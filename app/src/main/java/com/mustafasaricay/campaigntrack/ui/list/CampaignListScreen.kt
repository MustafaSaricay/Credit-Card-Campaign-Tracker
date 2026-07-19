package com.mustafasaricay.campaigntrack.ui.list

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.ParseStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampaignListScreen(
    viewModel: CampaignListViewModel,
    onOpenSettings: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenDebug: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeStatusMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kampanyalar") },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Yenile")
                        }
                    }
                    IconButton(onClick = onOpenDebug) {
                        Icon(Icons.Filled.BugReport, contentDescription = "Debug")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Ayarlar")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (!uiState.hasApiKey) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Kampanya taraması için Ayarlar'dan Claude API anahtarınızı girin.",
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            } else if (uiState.unprocessedCount > 0) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${uiState.unprocessedCount} kampanya otomatik işlenemedi — ham metni detayda görebilirsiniz.",
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (uiState.campaigns.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (uiState.isRefreshing) "Taranıyor…" else "Henüz kampanya yok. Yenile'ye dokunun.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.campaigns, key = { it.sourceUrl }) { campaign ->
                        CampaignCard(
                            campaign = campaign,
                            onClick = { onOpenDetail(campaign.sourceUrl) },
                            onLike = { viewModel.setFeedback(campaign, if (campaign.feedback == 1) 0 else 1) },
                            onDislike = { viewModel.setFeedback(campaign, if (campaign.feedback == -1) 0 else -1) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignCard(
    campaign: Campaign,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(modifier = Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    campaign.imageUrl?.let { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .padding(end = 8.dp)
                        )
                    }
                    Column {
                        Text(campaign.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        campaign.brand?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                Row {
                    IconButton(onClick = onLike) {
                        Icon(
                            Icons.Filled.ThumbUp,
                            contentDescription = "Beğen",
                            tint = if (campaign.feedback == 1) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDislike) {
                        Icon(
                            Icons.Filled.ThumbDown,
                            contentDescription = "Beğenme",
                            tint = if (campaign.feedback == -1) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(sectorLabel(campaign.sector), style = MaterialTheme.typography.labelMedium)
                Text(discountLabel(campaign), style = MaterialTheme.typography.labelMedium)
            }

            campaign.endDate?.let { end ->
                Text(
                    "Son gün: ${formatDate(end)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (campaign.parseStatus != ParseStatus.OK) {
                Text(
                    "İşlenemedi — ham metin detayda",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun sectorLabel(sector: String?): String = when (sector) {
    "market" -> "Market"
    "yemek" -> "Yemek"
    "giyim" -> "Giyim"
    "akaryakit" -> "Akaryakıt"
    "eticaret" -> "E-ticaret"
    "seyahat" -> "Seyahat"
    "elektronik" -> "Elektronik"
    "diger" -> "Diğer"
    else -> "Belirsiz"
}

private fun discountLabel(campaign: Campaign): String = when {
    campaign.discountRate != null -> "%${campaign.discountRate.toInt()} indirim"
    campaign.discountAmount != null -> "${campaign.discountAmount.toInt()} TL"
    else -> ""
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR")).format(Date(millis))
