package com.mustafasaricay.campaigntrack.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mustafasaricay.campaigntrack.data.ai.AiProvider
import com.mustafasaricay.campaigntrack.data.db.Bank

private val refreshIntervalOptions = listOf(6, 12, 24, 48)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var claudeKeyInput by remember { mutableStateOf(uiState.claudeApiKey) }
    var geminiKeyInput by remember { mutableStateOf(uiState.geminiApiKey) }

    LaunchedEffect(uiState.savedMessage) {
        uiState.savedMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSavedMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Text("Kullanılacak AI Sağlayıcı", style = MaterialTheme.typography.titleMedium)
            Text(
                "Kampanya metnini yapılandırmak için kullanılacak servis. Gemini ücretsiz " +
                    "katmanı sayesinde test için daha uygun olabilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingsViewModel.providers.forEach { (providerId, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = uiState.selectedProvider == providerId,
                        onClick = { viewModel.setProvider(providerId) }
                    )
                    Text(label)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text("Claude API Anahtarı", style = MaterialTheme.typography.titleMedium)
            Text(
                "Anahtarınız yalnızca bu cihazda, şifreli olarak saklanır ve doğrudan " +
                    "api.anthropic.com'a gönderilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = claudeKeyInput,
                onValueChange = { claudeKeyInput = it },
                label = { Text("sk-ant-...") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Button(
                onClick = { viewModel.saveApiKey(AiProvider.CLAUDE, claudeKeyInput) },
                modifier = Modifier.padding(top = 8.dp)
            ) { Text("Kaydet") }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text("Gemini API Anahtarı", style = MaterialTheme.typography.titleMedium)
            Text(
                "aistudio.google.com üzerinden ücretsiz alınabilir. Yalnızca bu cihazda, " +
                    "şifreli olarak saklanır ve doğrudan generativelanguage.googleapis.com'a gönderilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = geminiKeyInput,
                onValueChange = { geminiKeyInput = it },
                label = { Text("AIza...") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Button(
                onClick = { viewModel.saveApiKey(AiProvider.GEMINI, geminiKeyInput) },
                modifier = Modifier.padding(top = 8.dp)
            ) { Text("Kaydet") }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text("Tarama Sıklığı", style = MaterialTheme.typography.titleMedium)
            var menuExpanded by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { menuExpanded = true }) {
                    Text("Her ${uiState.refreshIntervalHours} saatte bir")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    refreshIntervalOptions.forEach { hours ->
                        DropdownMenuItem(
                            text = { Text("Her $hours saatte bir") },
                            onClick = {
                                viewModel.setRefreshInterval(hours)
                                menuExpanded = false
                            }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text("Takip Edilen Bankalar", style = MaterialTheme.typography.titleMedium)
            SettingsViewModel.trackedBanks.forEach { (bankId, label) ->
                val enabled = when (bankId) {
                    Bank.WORLD -> uiState.worldEnabled
                    else -> uiState.bankkartEnabled
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label)
                    Switch(checked = enabled, onCheckedChange = { viewModel.setBankEnabled(bankId, it) })
                }
            }
        }
    }
}
