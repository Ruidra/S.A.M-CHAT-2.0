package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiProviderId
import com.example.data.ai.FREE_GEMINI_MODELS
import com.example.data.ai.FREE_GROQ_MODELS
import com.example.data.ai.FREE_OPENROUTER_MODELS
import com.example.data.ai.ProviderConnectionState
import com.example.data.ai.ProviderHealthResult
import com.example.data.ai.ProviderRuntimeStatus
import com.example.data.local.AiConfig
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark

@Composable
fun AiProviderSettingsScreen(
    aiConfig: AiConfig,
    providerStatuses: Map<AiProviderId, ProviderRuntimeStatus>,
    currentProviderId: AiProviderId?,
    lastUsedProviderId: AiProviderId?,
    testingProviderId: AiProviderId?,
    lastHealthResults: Map<AiProviderId, ProviderHealthResult>,
    onBack: () -> Unit,
    onSaveConfig: (AiConfig) -> Unit,
    onTestConnection: (AiProviderId, AiConfig) -> Unit,
    onRevokeConsent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    var draftConfig by remember(aiConfig) { mutableStateOf(aiConfig) }
    val orderedIds = remember(draftConfig.priorityOrder) {
        (draftConfig.priorityOrder + AiProviderId.DEFAULT_PRIORITY).distinct()
    }

    fun updatePriorityMove(index: Int, delta: Int) {
        val target = index + delta
        if (target !in orderedIds.indices) return
        val mutable = orderedIds.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        val updated = draftConfig.copy(priorityOrder = mutable)
        draftConfig = updated
        onSaveConfig(updated)
    }

    fun toggleEnabled(id: AiProviderId, enabled: Boolean) {
        val updated = when (id) {
            AiProviderId.GEMINI -> draftConfig.copy(geminiEnabled = enabled)
            AiProviderId.GROQ -> draftConfig.copy(groqEnabled = enabled)
            AiProviderId.OPENROUTER -> draftConfig.copy(openRouterEnabled = enabled)
            AiProviderId.OLLAMA -> draftConfig.copy(ollamaEnabled = enabled)
        }
        draftConfig = updated
        onSaveConfig(updated)
    }

    fun updateModel(id: AiProviderId, model: String) {
        val updated = when (id) {
            AiProviderId.GEMINI -> draftConfig.copy(geminiModel = model)
            AiProviderId.GROQ -> draftConfig.copy(groqModel = model)
            AiProviderId.OPENROUTER -> draftConfig.copy(openRouterModel = model)
            AiProviderId.OLLAMA -> draftConfig.copy(ollamaModel = model)
        }
        draftConfig = updated
        onSaveConfig(updated)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sam.panel)
            .navigationBarsPadding(),
    ) {
        // Top Bar
        Surface(
            color = sam.topBarContainer,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("ai_settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = sam.topBarContent,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Providers & Failover",
                        color = sam.topBarContent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Free-first automatic priority & security",
                        color = sam.topBarSubContent,
                        fontSize = 12.sp,
                    )
                }
                TextButton(
                    onClick = {
                        val reset = draftConfig.copy(priorityOrder = AiProviderId.DEFAULT_PRIORITY)
                        draftConfig = reset
                        onSaveConfig(reset)
                    },
                ) {
                    Text("Reset Order", color = sam.topBarContent, fontSize = 12.sp)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ai_provider_settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Active Status & Usage Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = SamAccent,
                            )
                            Text(
                                text = "Live Multi-AI Status",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = sam.textPrimary,
                            )
                        }
                        val activeLabel = currentProviderId?.displayName
                            ?: lastUsedProviderId?.displayName
                            ?: orderedIds.firstOrNull { draftConfig.isEnabled(it) }?.displayName
                            ?: "None enabled"
                        Text(
                            text = if (currentProviderId != null) {
                                "Currently generating via: $activeLabel"
                            } else {
                                "Current / last used provider: $activeLabel"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = SamAccent,
                            modifier = Modifier.testTag("current_provider_label"),
                        )
                        Text(
                            text = "Prompts: ${aiConfig.totalRequests} • Characters: ${aiConfig.totalCharsGenerated} • Last latency: ${aiConfig.lastLatencyMs}ms",
                            fontSize = 12.sp,
                            color = sam.textMuted,
                        )
                    }
                }
            }

            // Security & Privacy Guarantee Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = SamAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "API Security & Privacy",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = sam.textPrimary,
                            )
                        }
                        Text(
                            text = "• Gemini uses Firebase AI Logic (App Check, no client API key).\n" +
                                "• Groq & OpenRouter route through the Supabase Edge Function (ai-proxy) so secrets stay strictly on the server.\n" +
                                "• Private messages are never silently sent to AI; normal chat E2EE does not extend to plaintext explicitly shared with cloud AI.",
                            fontSize = 12.sp,
                            color = sam.textMuted,
                            lineHeight = 18.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Auto Voice Reply (TTS)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = sam.textPrimary,
                            )
                            Switch(
                                checked = draftConfig.voiceResponseEnabled,
                                onCheckedChange = { enabled ->
                                    val updated = draftConfig.copy(voiceResponseEnabled = enabled)
                                    draftConfig = updated
                                    onSaveConfig(updated)
                                },
                            )
                        }
                        if (aiConfig.privateMessageAiConsentGranted) {
                            TextButton(onClick = onRevokeConsent) {
                                Text("Revoke In-Chat AI Consent", color = sam.danger, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Ordered Provider Cards
            itemsIndexed(orderedIds, key = { _, id -> id.id }) { index, providerId ->
                val status = providerStatuses[providerId]
                val health = lastHealthResults[providerId]
                val isEnabled = draftConfig.isEnabled(providerId)
                val modelName = draftConfig.modelFor(providerId)
                val priorityLabel = if (index == 0) "Primary (#1)" else "Fallback #${index + 1}"

                ProviderConfigCard(
                    providerId = providerId,
                    priorityLabel = priorityLabel,
                    canMoveUp = index > 0,
                    canMoveDown = index < orderedIds.lastIndex,
                    enabled = isEnabled,
                    modelName = modelName,
                    ollamaBaseUrl = draftConfig.ollamaBaseUrl,
                    status = status,
                    health = health,
                    isCurrentInUse = currentProviderId == providerId,
                    isTesting = testingProviderId == providerId,
                    onMoveUp = { updatePriorityMove(index, -1) },
                    onMoveDown = { updatePriorityMove(index, +1) },
                    onToggleEnabled = { toggleEnabled(providerId, it) },
                    onModelChange = { updateModel(providerId, it) },
                    onOllamaUrlChange = { url ->
                        val updated = draftConfig.copy(ollamaBaseUrl = url)
                        draftConfig = updated
                    },
                    onSaveOllama = { onSaveConfig(draftConfig) },
                    onTestConnection = { onTestConnection(providerId, draftConfig) },
                )
            }
        }
    }
}

@Composable
private fun ProviderConfigCard(
    providerId: AiProviderId,
    priorityLabel: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    enabled: Boolean,
    modelName: String,
    ollamaBaseUrl: String,
    status: ProviderRuntimeStatus?,
    health: ProviderHealthResult?,
    isCurrentInUse: Boolean,
    isTesting: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onModelChange: (String) -> Unit,
    onOllamaUrlChange: (String) -> Unit,
    onSaveOllama: () -> Unit,
    onTestConnection: () -> Unit,
) {
    val sam = LocalSamColors.current
    var showModelPicker by remember { mutableStateOf(false) }
    var customOllamaModel by rememberSaveable(modelName) { mutableStateOf(modelName) }

    val effectiveState = when {
        !enabled -> ProviderConnectionState.DISABLED
        health != null -> health.state
        status != null -> status.connectionState
        else -> ProviderConnectionState.UNKNOWN
    }

    val statusColor = when (effectiveState) {
        ProviderConnectionState.CONNECTED -> SamAccent
        ProviderConnectionState.UNKNOWN -> sam.textMuted
        ProviderConnectionState.DISABLED -> sam.textMuted
        else -> sam.danger
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = sam.panelSecondary,
        tonalElevation = if (isCurrentInUse) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${providerId.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header row: Priority badge, Name, Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (priorityLabel.startsWith("Primary")) SamAccentDark else sam.chipActiveBg,
                ) {
                    Text(
                        text = priorityLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (priorityLabel.startsWith("Primary")) Color.White else sam.chipActiveText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = providerId.displayName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sam.textPrimary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val icon = if (effectiveState == ProviderConnectionState.CONNECTED) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.ErrorOutline
                        }
                        if (effectiveState != ProviderConnectionState.UNKNOWN && effectiveState != ProviderConnectionState.DISABLED) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = if (isCurrentInUse) "Active now • ${effectiveState.label}" else effectiveState.label,
                            fontSize = 12.sp,
                            color = statusColor,
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("provider_switch_${providerId.id}"),
                )
            }

            // Priority Reorder + Model Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.testTag("move_up_${providerId.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Move priority up",
                            tint = if (canMoveUp) sam.textPrimary else sam.textMuted.copy(alpha = 0.35f),
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.testTag("move_down_${providerId.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Move priority down",
                            tint = if (canMoveDown) sam.textPrimary else sam.textMuted.copy(alpha = 0.35f),
                        )
                    }
                }

                if (providerId != AiProviderId.OLLAMA) {
                    Box {
                        OutlinedButton(
                            onClick = { showModelPicker = true },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(
                                text = modelName,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val options = when (providerId) {
                            AiProviderId.GEMINI -> FREE_GEMINI_MODELS.map { it.id }
                            AiProviderId.GROQ -> FREE_GROQ_MODELS
                            AiProviderId.OPENROUTER -> FREE_OPENROUTER_MODELS
                            AiProviderId.OLLAMA -> emptyList()
                        }
                        DropdownMenu(
                            expanded = showModelPicker,
                            onDismissRequest = { showModelPicker = false },
                        ) {
                            options.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt, fontSize = 13.sp) },
                                    onClick = {
                                        showModelPicker = false
                                        onModelChange(opt)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (providerId == AiProviderId.OLLAMA) {
                OutlinedTextField(
                    value = ollamaBaseUrl,
                    onValueChange = onOllamaUrlChange,
                    label = { Text("Ollama PC LAN URL") },
                    placeholder = { Text("http://192.168.1.100:11434") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customOllamaModel,
                        onValueChange = { customOllamaModel = it },
                        label = { Text("Ollama Model") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onModelChange(customOllamaModel)
                            onSaveOllama()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Save")
                    }
                }
            }

            // Last Successful Request & Error/Health Details
            val lastSuccessStr = status?.lastSuccessAtMs?.let { ts ->
                val lat = status.lastLatencyMs?.let { " (${it}ms)" }.orEmpty()
                "Last success: ${formatMessageTime(ts)}$lat"
            } ?: "Last success: Never"
            Text(
                text = lastSuccessStr,
                fontSize = 11.sp,
                color = sam.textMuted,
            )

            val detailMessage = health?.message ?: status?.lastError
            if (!detailMessage.isNullOrBlank()) {
                Text(
                    text = detailMessage,
                    fontSize = 11.sp,
                    color = if (health?.ok == true) SamAccent else sam.danger,
                    lineHeight = 16.sp,
                )
            }

            // Test Connection Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !isTesting,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("test_connection_${providerId.id}"),
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testing…", fontSize = 12.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Connection", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
