package com.careerpilot.ui.screens.automations

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.core.database.WorkflowEntity
import com.careerpilot.ui.components.EmptyState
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutomationsScreen(viewModel: AutomationsViewModel = hiltViewModel()) {
    val workflows by viewModel.workflows.collectAsState()
    val runs by viewModel.runs.collectAsState()
    val ui by viewModel.ui.collectAsState()
    val formatter = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())

    ScreenScaffold(
        title = "Automations",
        subtitle = "${workflows.count { it.status == "active" }} active · WorkManager every 15 min"
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Panel {
                    Text("New flow", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ui.name,
                        onValueChange = viewModel::setName,
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ui.instruction,
                        onValueChange = viewModel::setInstruction,
                        label = { Text("Instruction the agent runs each time") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Every ${ui.intervalHours}h",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        listOf(6, 12, 24, 48).forEach { hours ->
                            Text(
                                "${hours}h",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (ui.intervalHours == hours) Accent else TextSecondary,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp)
                                    .clickable { viewModel.setInterval(hours) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Create & schedule", viewModel::create, Modifier.fillMaxWidth())
                    ui.message?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = Mint)
                    }
                }
            }

            item { SectionLabel("Your flows") }

            if (workflows.isEmpty()) {
                item {
                    EmptyState(
                        "No flows",
                        "Create one above, or ask the agent to schedule a daily job sweep."
                    )
                }
            }

            items(workflows, key = { it.id }) { flow ->
                WorkflowCard(
                    flow = flow,
                    nextRun = flow.nextExecution?.let { formatter.format(Date(it)) } ?: "not scheduled",
                    onRun = { viewModel.runNow(flow) },
                    onToggle = { viewModel.toggle(flow) },
                    onDelete = { viewModel.delete(flow) },
                    running = ui.running
                )
            }

            if (ui.lastLog.isNotEmpty()) {
                item {
                    Panel {
                        Text("LAST RUN", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        ui.lastLog.take(6).forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            }

            if (runs.isNotEmpty()) {
                item { SectionLabel("Recent runs") }
                items(runs, key = { it.id }) { run ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (run.status == "success") Mint else Rose)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            run.log.lineSequence().firstOrNull().orEmpty().take(70),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            formatter.format(Date(run.startedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowCard(
    flow: WorkflowEntity,
    nextRun: String,
    onRun: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    running: Boolean
) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(flow.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Next: $nextRun",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Pill(
                if (flow.status == "active") "active" else "paused",
                if (flow.status == "active") Mint else Amber
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(if (running) "Running…" else "Run now", onRun, Modifier.weight(1f), enabled = !running)
            SecondaryButton(if (flow.status == "active") "Pause" else "Resume", onToggle, Modifier.weight(1f))
            SecondaryButton("Delete", onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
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
