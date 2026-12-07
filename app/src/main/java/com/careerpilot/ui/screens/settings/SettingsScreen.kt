package com.careerpilot.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.preferences.PerformanceMode
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.components.PrimaryButton
import com.careerpilot.ui.components.ScreenScaffold
import com.careerpilot.ui.components.SecondaryButton
import com.careerpilot.ui.components.SectionLabel
import com.careerpilot.ui.theme.Accent
import com.careerpilot.ui.theme.Amber
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Outline
import com.careerpilot.ui.theme.Rose
import com.careerpilot.ui.theme.Surface2
import com.careerpilot.ui.theme.TextPrimary
import com.careerpilot.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsState()
    val keys by viewModel.keys.collectAsState()
    val connection by viewModel.connection.collectAsState()
    val toast by viewModel.toast.collectAsState()

    var groqKey by remember { mutableStateOf("") }
    var openRouterKey by remember { mutableStateOf("") }
    var customKey by remember { mutableStateOf("") }
    var groqModel by remember(settings.groqModel) { mutableStateOf(settings.groqModel) }
    var openRouterModel by remember(settings.openRouterModel) { mutableStateOf(settings.openRouterModel) }
    var customUrl by remember(settings.customBaseUrl) { mutableStateOf(settings.customBaseUrl) }
    var customModel by remember(settings.customModel) { mutableStateOf(settings.customModel) }

    ScreenScaffold(
        title = "Settings",
        subtitle = "Providers, models, browser and performance",
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            toast?.let { text ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Mint.copy(alpha = 0.12f))
                        .clickable { viewModel.dismissToast() }
                        .padding(12.dp)
                ) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Mint)
                }
            }

            SectionLabel("Active provider")
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderType.entries.forEach { type ->
                        val selected = settings.activeProvider == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Accent else Surface2)
                                .clickable { viewModel.selectProvider(type) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                type.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) com.careerpilot.ui.theme.Ink else TextSecondary
                            )
                        }
                    }
                }
            }

            KeySection(
                title = "Groq",
                hint = "https://console.groq.com/keys",
                saved = keys[ProviderType.GROQ] == true,
                value = groqKey,
                onValueChange = { groqKey = it },
                onSave = {
                    viewModel.saveKey(ProviderType.GROQ, groqKey)
                    groqKey = ""
                },
                onClear = { viewModel.clearKey(ProviderType.GROQ) },
                onTest = { viewModel.test(ProviderType.GROQ) },
                connection = connection
            )

            KeySection(
                title = "OpenRouter",
                hint = "https://openrouter.ai/keys",
                saved = keys[ProviderType.OPENROUTER] == true,
                value = openRouterKey,
                onValueChange = { openRouterKey = it },
                onSave = {
                    viewModel.saveKey(ProviderType.OPENROUTER, openRouterKey)
                    openRouterKey = ""
                },
                onClear = { viewModel.clearKey(ProviderType.OPENROUTER) },
                onTest = { viewModel.test(ProviderType.OPENROUTER) },
                connection = connection
            )

            SectionLabel("Custom OpenAI-compatible API")
            Panel {
                SettingsField("Base URL", customUrl, { customUrl = it }, "https://your-host/v1")
                SettingsField("Model id", customModel, { customModel = it }, "your-model")
                SettingsField(
                    "API key (optional)",
                    customKey,
                    { customKey = it },
                    "sk-…",
                    password = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        "Save custom",
                        {
                            if (customKey.isNotBlank()) viewModel.saveKey(ProviderType.CUSTOM, customKey)
                            viewModel.saveModels(groqModel, openRouterModel, customUrl, customModel)
                            customKey = ""
                        },
                        Modifier.weight(1f)
                    )
                    SecondaryButton("Test", { viewModel.test(ProviderType.CUSTOM) }, Modifier.weight(1f))
                }
                Text(
                    "Custom endpoints must accept POST {base}/chat/completions with OpenAI-style JSON.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            SectionLabel("Models")
            Panel {
                SettingsField("Groq model", groqModel, { groqModel = it }, "llama-3.3-70b-versatile")
                SettingsField("OpenRouter model", openRouterModel, { openRouterModel = it }, "meta-llama/llama-3.3-70b-instruct")
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    "Save models",
                    { viewModel.saveModels(groqModel, openRouterModel, customUrl, customModel) },
                    Modifier.fillMaxWidth()
                )
                Text(
                    "Short requests route to a fast model automatically; planning and writing use the model above.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            SectionLabel("Performance")
            Panel {
                PerformanceMode.entries.forEach { mode ->
                    val selected = settings.performanceMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Surface2 else com.careerpilot.ui.theme.Surface1)
                            .clickable { viewModel.setPerformance(mode) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { viewModel.setPerformance(mode) },
                            colors = RadioButtonDefaults.colors(selectedColor = Accent)
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            Text(
                                "Up to ${mode.maxParallel} parallel agent(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            SectionLabel("Limits")
            Panel {
                Stepper("Max agent iterations", settings.maxIterations, 4, 24) { value ->
                    viewModel.setLimits(value, settings.toolTimeoutSeconds, settings.retryAttempts)
                }
                Stepper("Tool timeout (seconds)", settings.toolTimeoutSeconds, 15, 120) { value ->
                    viewModel.setLimits(settings.maxIterations, value, settings.retryAttempts)
                }
                Stepper("Retry attempts", settings.retryAttempts, 0, 4) { value ->
                    viewModel.setLimits(settings.maxIterations, settings.toolTimeoutSeconds, value)
                }
            }

            SectionLabel("Browser & safety")
            Panel {
                ToggleRow(
                    "Stream responses",
                    "Show tokens as they arrive",
                    settings.streaming
                ) { viewModel.setStreaming(it) }
                ToggleRow(
                    "Confirm consequential actions",
                    "Applications, typing into pages and schedules need approval",
                    settings.confirmSubmissions
                ) { viewModel.setConfirmSubmissions(it) }
                ToggleRow(
                    "Browser safe mode",
                    "Block mixed content and block page scripts that look hostile",
                    settings.browserSafeMode
                ) { viewModel.setBrowserSafeMode(it) }
                ToggleRow(
                    "Approved domains only",
                    "Restrict the agent to domains you allow",
                    settings.approvedDomainsOnly
                ) { viewModel.setApprovedDomainsOnly(it) }
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("Keystore", Mint)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Keys are encrypted with Android Keystore and never leave the device except to the provider you chose.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun KeySection(
    title: String,
    hint: String,
    saved: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onTest: () -> Unit,
    connection: ConnectionState
) {
    SectionLabel(title)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (saved) "key saved" else "no key", if (saved) Mint else Rose)
            Spacer(Modifier.width(8.dp))
            Text(hint, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        SettingsField(
            "API key",
            value,
            onValueChange,
            "paste key…",
            password = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Save key", onSave, Modifier.weight(1f))
            SecondaryButton("Test", onTest, Modifier.weight(1f))
            if (saved) SecondaryButton("Remove", onClear, Modifier.weight(1f))
        }
        when (connection) {
            is ConnectionState.Checking -> Text(
                "Checking…",
                style = MaterialTheme.typography.labelSmall,
                color = Amber,
                modifier = Modifier.padding(top = 8.dp)
            )
            is ConnectionState.Ok -> Text(
                "Reachable in ${connection.latencyMs} ms",
                style = MaterialTheme.typography.labelSmall,
                color = Mint,
                modifier = Modifier.padding(top = 8.dp)
            )
            is ConnectionState.Failed -> Text(
                connection.message,
                style = MaterialTheme.typography.labelSmall,
                color = Rose,
                modifier = Modifier.padding(top = 8.dp)
            )
            ConnectionState.Idle -> Unit
        }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TextSecondary) },
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else KeyboardType.Text
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Outline,
            cursorColor = Accent,
            focusedContainerColor = Surface2,
            unfocusedContainerColor = Surface2,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = Accent,
            unfocusedLabelColor = TextSecondary
        )
    )
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            "−",
            style = MaterialTheme.typography.titleLarge,
            color = Accent,
            modifier = Modifier
                .clickable { onChange((value - 1).coerceAtLeast(min)) }
                .padding(horizontal = 12.dp)
        )
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            "+",
            style = MaterialTheme.typography.titleLarge,
            color = Accent,
            modifier = Modifier
                .clickable { onChange((value + 1).coerceAtMost(max)) }
                .padding(horizontal = 12.dp)
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = com.careerpilot.ui.theme.Ink,
                checkedTrackColor = Mint
            )
        )
    }
}
