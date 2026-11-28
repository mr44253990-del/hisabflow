package com.rakibul.hisabflow.ui.screens.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rakibul.hisabflow.data.ai.AiProvider
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.viewmodel.AiSettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AI Assistant provider setup (Agent D, HisabFlow v1.2).
 *
 * Wiring (coordinator): route "ai_settings", see AiSettingsViewModelFactory.
 * The API key is NEVER shown — only "saved / not saved". It is stored in
 * EncryptedSharedPreferences, never logged, never backed up, never exported.
 */
@Composable
fun AiSettingsScreen(
    viewModel: AiSettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var apiKeyInput by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("AI Assistant Settings", onBack)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Provider") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "Active: ${state.config.provider.displayName}" +
                            (if (state.config.model.isNotBlank()) " — ${state.config.model}" else " (default model)") +
                            (if (state.keySaved) " — API key saved" else " — no API key"),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Without an API key the assistant still works with the built-in " +
                            "local Bengali/English parser — nothing is sent to the cloud.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(12.dp))
                    DropdownField(
                        label = "Provider",
                        options = AiProvider.values().toList(),
                        selected = state.provider,
                        onSelected = viewModel::setProvider,
                        labelOf = { it.displayName },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    if (state.provider == AiProvider.CUSTOM) {
                        OutlinedTextField(
                            value = state.baseUrl,
                            onValueChange = viewModel::setBaseUrl,
                            label = { Text("Base URL (OpenAI-compatible)") },
                            placeholder = { Text("https://api.example.com/v1") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = state.model,
                        onValueChange = viewModel::setModel,
                        label = { Text("Model name") },
                        placeholder = {
                            Text(
                                when (state.provider) {
                                    AiProvider.OPENROUTER -> "e.g. meta-llama/llama-3.3-70b-instruct:free"
                                    AiProvider.GOOGLE -> "gemini-2.0-flash"
                                    AiProvider.CUSTOM -> "e.g. gpt-4o-mini"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Leave the model empty to use the provider default.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            item { SectionHeader("API key") }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(if (state.keySaved) "New API key (leave empty to keep saved key)" else "API key") },
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    if (keyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (keyVisible) "Hide key" else "Show key"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Stored encrypted on this device only. It is never shown, logged, " +
                            "backed up or exported.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.save(apiKeyInput)
                            apiKeyInput = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save") }
                    if (state.keySaved) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = viewModel::clearKey,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Clear API key", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            if (state.provider == AiProvider.OPENROUTER) {
                item { SectionHeader("OpenRouter free models") }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                when {
                                    state.modelsSource == "Live from OpenRouter" -> "Live from OpenRouter"
                                    state.modelsSource == "Cached" -> "Cached list" +
                                        if (state.modelsCachedAt > 0) " (${dateFormat.format(Date(state.modelsCachedAt))})" else ""
                                    else -> "No model list loaded yet"
                                },
                                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = viewModel::refreshFreeModels,
                                enabled = !state.isLoadingModels
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh free models")
                            }
                        }
                        Text(
                            "Only free models are shown (price 0, or id ending in :free). " +
                                "Tap one to select it, then Save.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(Modifier.height(8.dp))
                        if (state.isLoadingModels) {
                            CircularProgressIndicator()
                        } else if (state.freeModels.isEmpty()) {
                            Text(
                                "No free models available. Save an OpenRouter API key and tap refresh. " +
                                    "The list is never faked — if it cannot be loaded, it stays empty.",
                                fontSize = 13.sp
                            )
                        } else {
                            Text(
                                "${state.freeModels.size} free models",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
                items(state.freeModels, key = { it.id }) { model ->
                    GlassCard(
                        Modifier.fillMaxWidth().clickable { viewModel.selectFreeModel(model.id) }
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(model.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(model.id, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                            }
                            if (state.model == model.id) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected")
                            }
                        }
                    }
                }
            }

            if (state.statusMessage != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(state.statusMessage ?: "", fontSize = 14.sp)
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}
