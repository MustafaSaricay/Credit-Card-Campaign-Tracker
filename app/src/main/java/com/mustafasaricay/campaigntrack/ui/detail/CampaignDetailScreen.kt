package com.mustafasaricay.campaigntrack.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mustafasaricay.campaigntrack.data.db.ParseStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampaignDetailScreen(
    viewModel: CampaignDetailViewModel,
    onBack: () -> Unit
) {
    val campaign by viewModel.campaign.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(campaign?.title ?: "Kampanya") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    campaign?.let { c ->
                        IconButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.sourceUrl)))
                        }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Kaynağa git")
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = campaign
        if (current == null) {
            Text("Yükleniyor…", modifier = Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            current.brand?.let { Text(it, style = MaterialTheme.typography.titleMedium) }

            Row {
                IconButton(onClick = { viewModel.setFeedback(if (current.feedback == 1) 0 else 1) }) {
                    Icon(
                        Icons.Filled.ThumbUp,
                        contentDescription = "Beğen",
                        tint = if (current.feedback == 1) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.setFeedback(if (current.feedback == -1) 0 else -1) }) {
                    Icon(
                        Icons.Filled.ThumbDown,
                        contentDescription = "Beğenme",
                        tint = if (current.feedback == -1) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DetailRow("Sektör", current.sector ?: "Belirsiz")
            current.startDate?.let { DetailRow("Başlangıç", formatDate(it)) }
            current.endDate?.let { DetailRow("Bitiş", formatDate(it)) }
            current.minSpend?.let { DetailRow("Min. harcama", "${it.toInt()} TL") }
            current.discountAmount?.let { DetailRow("İndirim tutarı", "${it.toInt()} TL") }
            current.discountRate?.let { DetailRow("İndirim oranı", "%${it.toInt()}") }

            if (current.parseStatus != ParseStatus.OK) {
                Text(
                    "Bu kampanya otomatik ayrıştırılamadı — aşağıda ham metin gösteriliyor.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            Text("Kampanya Metni", style = MaterialTheme.typography.titleSmall)
            Text(current.rawText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text("$label: ", style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR")).format(Date(millis))
