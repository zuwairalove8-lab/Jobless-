package com.careerpilot.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.components.SectionLabel
import com.careerpilot.ui.components.StatTile
import com.careerpilot.ui.theme.Accent
import com.careerpilot.ui.theme.Amber
import com.careerpilot.ui.theme.Ink
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Rose
import com.careerpilot.ui.theme.Surface1
import com.careerpilot.ui.theme.Surface2
import com.careerpilot.ui.theme.TextPrimary
import com.careerpilot.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenJobs: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val jobs by viewModel.jobs.collectAsState()
    val applications by viewModel.applications.collectAsState()
    val documents by viewModel.documents.collectAsState()
    val workflows by viewModel.workflows.collectAsState()
    val profile by viewModel.profile.collectAsState()

    val firstName = profile?.fullName?.trim()?.split(" ")?.firstOrNull().orEmpty()
    val topJobs = jobs.take(4)
    val activeFlows = workflows.filter { it.status == "active" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CareerPilot",
                        style = MaterialTheme.typography.labelSmall,
                        color = Mint
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (firstName.isBlank()) "Ready when you are" else "Hello, $firstName",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Your career runs itself from here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextSecondary)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Surface2, Surface1, Accent.copy(alpha = 0.12f))
                        )
                    )
                    .clickable { onOpenChat() }
                    .padding(18.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Accent)
                        Spacer(Modifier.width(8.dp))
                        Pill("Agent ready", Accent)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Ask me to find jobs, write a CV, or drive the browser.",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickChip("Find jobs") { onOpenChat() }
                        QuickChip("Tailor CV") { onOpenChat() }
                        QuickChip("Automate") { onOpenChat() }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Saved jobs", jobs.size.toString(), Icons.Outlined.WorkOutline, Mint, Modifier.weight(1f))
                StatTile("Applications", applications.size.toString(), Icons.Outlined.Description, Accent, Modifier.weight(1f))
                StatTile("Flows", activeFlows.size.toString(), Icons.Outlined.Bolt, Amber, Modifier.weight(1f))
            }
        }

        item { SectionLabel("Today's pipeline") }

        item {
            Panel {
                if (topJobs.isEmpty()) {
                    Text(
                        "No jobs saved yet.",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ask the agent to search, or open Jobs to run a sweep.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Open Jobs →",
                        style = MaterialTheme.typography.labelLarge,
                        color = Accent,
                        modifier = Modifier.clickable { onOpenJobs() }
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topJobs.forEach { job ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Surface2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        job.company.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Accent
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        job.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${job.company} · ${job.location}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Pill("${job.score}%", scoreColor(job.score))
                            }
                        }
                    }
                }
            }
        }

        item { SectionLabel("Automations") }

        item {
            Panel {
                if (workflows.isEmpty()) {
                    Text("No workflows yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        workflows.take(3).forEach { flow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (flow.status == "active") Mint else TextSecondary)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    flow.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    flow.schedule ?: flow.triggerType,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SectionLabel("Documents") }

        item {
            Panel {
                if (documents.isEmpty()) {
                    Text(
                        "CVs and cover letters you generate appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        documents.take(3).forEach { doc ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = Mint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    doc.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    doc.kind.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Runs locally on your phone · keys stored in Android Keystore",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Ink.copy(alpha = 0.55f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}

fun scoreColor(score: Int) = when {
    score >= 70 -> Mint
    score >= 45 -> Amber
    else -> Rose
}
