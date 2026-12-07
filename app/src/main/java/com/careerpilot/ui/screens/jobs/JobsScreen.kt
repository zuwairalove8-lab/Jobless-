package com.careerpilot.ui.screens.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.core.database.JobEntity
import com.careerpilot.ui.components.EmptyState
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.components.PrimaryButton
import com.careerpilot.ui.components.ScreenScaffold
import com.careerpilot.ui.components.SecondaryButton
import com.careerpilot.ui.screens.home.scoreColor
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
fun JobsScreen(viewModel: JobsViewModel = hiltViewModel()) {
    val jobs by viewModel.jobs.collectAsState()
    val ui by viewModel.ui.collectAsState()
    val uriHandler = LocalUriHandler.current

    ScreenScaffold(title = "Jobs", subtitle = "${jobs.size} saved · ranked by profile match") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = ui.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Role keywords", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Outline,
                    cursorColor = Accent,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Spacer(Modifier.width(10.dp))
            FilledIconButton(
                onClick = viewModel::search,
                modifier = Modifier.size(50.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Accent,
                    contentColor = Ink
                )
            ) {
                if (ui.searching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Ink
                    )
                } else {
                    Icon(Icons.Outlined.Search, contentDescription = "Search")
                }
            }
        }

        ui.statusMessage?.let { message ->
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Mint.copy(alpha = 0.12f))
                    .clickable { viewModel.dismissStatus() }
                    .padding(12.dp)
            ) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = Mint)
            }
        }

        ui.error?.let { message ->
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Rose.copy(alpha = 0.12f))
                    .padding(12.dp)
            ) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = Rose)
            }
        }

        Spacer(Modifier.height(12.dp))

        if (jobs.isEmpty()) {
            EmptyState(
                "No jobs yet",
                "Run a search above. CareerPilot reads public feeds, deduplicates and scores each listing against your profile."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(jobs, key = { it.id }) { job ->
                    JobCard(
                        job = job,
                        onOpen = { runCatching { uriHandler.openUri(job.url) } },
                        onCv = { viewModel.generateCv(job) },
                        onLetter = { viewModel.generateCoverLetter(job) },
                        onApplied = { viewModel.markApplied(job) },
                        onSave = { viewModel.updateStatus(job, "saved") }
                    )
                }
            }
        }
    }

    ui.document?.let { document ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDocument,
            containerColor = Surface1,
            title = { Text(document.title, color = TextPrimary) },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp)) {
                    Text(
                        document.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissDocument) {
                    Text("Close", color = Accent)
                }
            }
        )
    }
}

@Composable
private fun JobCard(
    job: JobEntity,
    onOpen: () -> Unit,
    onCv: () -> Unit,
    onLetter: () -> Unit,
    onApplied: () -> Unit,
    onSave: () -> Unit
) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    job.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${job.company} · ${job.location}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Pill("${job.score}%", scoreColor(job.score))
                Spacer(Modifier.height(4.dp))
                Text(job.source, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        job.salary?.takeIf { it.isNotBlank() }?.let { salary ->
            Spacer(Modifier.height(8.dp))
            Text(salary, style = MaterialTheme.typography.labelLarge, color = Mint)
        }

        Spacer(Modifier.height(8.dp))
        Text(
            job.description.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").take(180),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Open", onOpen, Modifier.weight(1f))
            SecondaryButton("CV", onCv, Modifier.weight(1f))
            SecondaryButton("Letter", onLetter, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        if (job.status == "applied") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Mint.copy(alpha = 0.12f))
                    .padding(10.dp)
            ) {
                Text(
                    "Applied ${"·"} tracked with a 7-day follow-up",
                    style = MaterialTheme.typography.labelLarge,
                    color = Mint
                )
            }
        } else {
            PrimaryButton("Mark as applied", onApplied, Modifier.fillMaxWidth())
        }
        if (job.status != "saved" && job.status != "applied") {
            Spacer(Modifier.height(6.dp))
            Text(
                "Save for later",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                modifier = Modifier.clickable { onSave() }
            )
        }
    }
}
