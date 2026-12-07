package com.careerpilot.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.ai.orchestrator.StepStatus
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.theme.Accent
import com.careerpilot.ui.theme.Amber
import com.careerpilot.ui.theme.Ink
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Outline
import com.careerpilot.ui.theme.Rose
import com.careerpilot.ui.theme.Surface1
import com.careerpilot.ui.theme.Surface2
import com.careerpilot.ui.theme.TextPrimary
import com.careerpilot.ui.theme.TextSecondary

@Composable
fun ChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(state.bubbles.size, state.streaming.length) {
        val target = listState.layoutInfo.totalItemsCount
        if (target > 0) listState.animateScrollToItem(target - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) {
                Text("Back", color = TextSecondary, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.weight(1f))
            Pill(state.providerLabel, if (state.providerLabel == "No API key") Rose else Mint)
        }
        Text(
            "Career agent",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.bubbles.isEmpty() && state.streaming.isEmpty()) {
                item {
                    Panel {
                        Text(
                            "Tell me what you need. I can search job feeds, tailor a CV, " +
                                "drive the built-in browser and schedule recurring sweeps.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }
            }

            items(state.bubbles) { bubble ->
                when (bubble.role) {
                    "user" -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                                .background(Accent)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                bubble.content,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFF08101F)
                            )
                        }
                    }
                    "system" -> Text(
                        bubble.content,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    else -> Box(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                            .background(Surface1)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            bubble.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                }
            }

            if (state.steps.isNotEmpty()) {
                item {
                    Panel {
                        Text(
                            "EXECUTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        state.steps.forEach { step ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    when (step.status) {
                                        StepStatus.DONE -> "✓"
                                        StepStatus.FAILED -> "✕"
                                        StepStatus.WAITING_APPROVAL -> "!"
                                        StepStatus.RUNNING -> "●"
                                        StepStatus.PENDING -> "○"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when (step.status) {
                                        StepStatus.DONE -> Mint
                                        StepStatus.FAILED -> Rose
                                        StepStatus.RUNNING -> Amber
                                        else -> TextSecondary
                                    }
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    step.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (state.streaming.isNotBlank()) {
                item {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                            .background(Surface1)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            state.streaming,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                }
            }

            state.error?.let { message ->
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Rose.copy(alpha = 0.12f))
                            .padding(14.dp)
                    ) {
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = Rose)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Ask CareerPilot…", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Outline,
                    cursorColor = Accent,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (input.isNotBlank() && !state.busy) {
                            viewModel.send(input)
                            input = ""
                        }
                    }
                )
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    if (state.busy) {
                        viewModel.stop()
                    } else if (input.isNotBlank()) {
                        viewModel.send(input)
                        input = ""
                    }
                },
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (state.busy) Surface2 else Accent,
                    contentColor = if (state.busy) Rose else Color(0xFF08101F)
                )
            ) {
                if (state.busy) {
                    Icon(Icons.Outlined.Stop, contentDescription = "Stop")
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                }
            }
        }
    }

    state.approval?.let { prompt ->
        AlertDialog(
            onDismissRequest = { },
            containerColor = Surface1,
            title = { Text("Approval needed", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        prompt.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "CareerPilot never submits applications or sends data without your okay.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resolveApproval(true) }) {
                    Text("Approve", color = Mint)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.resolveApproval(false) }) {
                    Text("Decline", color = Rose)
                }
            }
        )
    }
}
