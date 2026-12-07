package com.careerpilot.ui.screens.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.core.database.ProfileEntity
import com.careerpilot.ui.components.EmptyState
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.components.PrimaryButton
import com.careerpilot.ui.components.ScreenScaffold
import com.careerpilot.ui.components.SecondaryButton
import com.careerpilot.ui.components.SectionLabel
import com.careerpilot.ui.theme.Accent
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Outline
import com.careerpilot.ui.theme.Rose
import com.careerpilot.ui.theme.Surface2
import com.careerpilot.ui.theme.TextPrimary
import com.careerpilot.ui.theme.TextSecondary

@Composable
fun MemoryScreen(viewModel: MemoryViewModel = hiltViewModel()) {
    val profile by viewModel.profile.collectAsState()
    val draft by viewModel.draft.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val message by viewModel.message.collectAsState()
    val editing by viewModel.editing.collectAsState()

    var memoryTitle by remember { mutableStateOf("") }
    var memoryContent by remember { mutableStateOf("") }

    LaunchedEffect(profile) { viewModel.loadDraft(profile) }

    ScreenScaffold(
        title = "Memory",
        subtitle = "Profile, preferences and agent knowledge",
        trailing = { Pill(if (profile == null) "empty" else "saved", if (profile == null) Rose else Mint) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            message?.let { text ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Mint.copy(alpha = 0.12f))
                        .clickable { viewModel.dismissMessage() }
                        .padding(12.dp)
                ) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Mint)
                }
            }

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Career profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "The agent may only use these facts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    SecondaryButton(if (editing) "Done" else "Edit", { viewModel.toggleEditing() })
                }
                Spacer(Modifier.height(12.dp))
                if (editing) {
                    ProfileField("Full name", draft.fullName) { value ->
                        viewModel.updateDraft { it.copy(fullName = value) }
                    }
                    ProfileField("Email", draft.email) { value ->
                        viewModel.updateDraft { it.copy(email = value) }
                    }
                    ProfileField("Phone", draft.phone) { value ->
                        viewModel.updateDraft { it.copy(phone = value) }
                    }
                    ProfileField("Location", draft.location) { value ->
                        viewModel.updateDraft { it.copy(location = value) }
                    }
                    ProfileField("Headline", draft.headline) { value ->
                        viewModel.updateDraft { it.copy(headline = value) }
                    }
                    ProfileField("Summary", draft.summary, minLines = 3) { value ->
                        viewModel.updateDraft { it.copy(summary = value) }
                    }
                    ProfileField("Skills (comma separated)", draft.skills, minLines = 2) { value ->
                        viewModel.updateDraft { it.copy(skills = value) }
                    }
                    ProfileField("Experience", draft.experience, minLines = 3) { value ->
                        viewModel.updateDraft { it.copy(experience = value) }
                    }
                    ProfileField("Education", draft.education, minLines = 2) { value ->
                        viewModel.updateDraft { it.copy(education = value) }
                    }
                    ProfileField("Projects", draft.projects, minLines = 2) { value ->
                        viewModel.updateDraft { it.copy(projects = value) }
                    }
                    ProfileField("Links", draft.links) { value ->
                        viewModel.updateDraft { it.copy(links = value) }
                    }
                    ProfileField("Preferred roles", draft.preferredRoles) { value ->
                        viewModel.updateDraft { it.copy(preferredRoles = value) }
                    }
                    ProfileField("Preferred locations", draft.preferredLocations) { value ->
                        viewModel.updateDraft { it.copy(preferredLocations = value) }
                    }
                    ProfileField("Employment type", draft.employmentType) { value ->
                        viewModel.updateDraft { it.copy(employmentType = value) }
                    }
                    ProfileField("Remote preference", draft.remotePreference) { value ->
                        viewModel.updateDraft { it.copy(remotePreference = value) }
                    }
                    ProfileField("Salary expectation", draft.salaryExpectation) { value ->
                        viewModel.updateDraft { it.copy(salaryExpectation = value) }
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Save profile", { viewModel.save(draft) }, Modifier.fillMaxWidth())
                } else {
                    val current = profile
                    if (current == null) {
                        EmptyState("No profile yet", "Tap Edit and add your real details. Nothing is invented for you.")
                    } else {
                        ProfileLine("Name", current.fullName)
                        ProfileLine("Headline", current.headline)
                        ProfileLine("Location", current.location)
                        ProfileLine("Skills", current.skills)
                        ProfileLine("Experience", current.experience)
                        ProfileLine("Education", current.education)
                        ProfileLine("Preferred roles", current.preferredRoles)
                        ProfileLine("Remote", current.remotePreference)
                        ProfileLine("Salary", current.salaryExpectation)
                    }
                }
            }

            SectionLabel("Add a memory")
            Panel {
                OutlinedTextField(
                    value = memoryTitle,
                    onValueChange = { memoryTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = memoryFieldColors()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = memoryContent,
                    onValueChange = { memoryContent = it },
                    label = { Text("Fact to remember") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = memoryFieldColors()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    "Remember",
                    {
                        viewModel.addMemory(memoryTitle, memoryContent, "")
                        memoryTitle = ""
                        memoryContent = ""
                    },
                    Modifier.fillMaxWidth()
                )
            }

            SectionLabel("Agent memories (${memories.size})")
            if (memories.isEmpty()) {
                EmptyState("Nothing remembered yet", "Facts you save here are searchable by the agent and editable by you.")
            } else {
                memories.forEach { memory ->
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                memory.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = Rose,
                                modifier = Modifier
                                    .clickable { viewModel.delete(memory) }
                                    .padding(4.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            memory.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                SecondaryButton("Delete all memories", { viewModel.clearAll() }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    minLines: Int = 1,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        singleLine = minLines == 1,
        minLines = minLines,
        shape = RoundedCornerShape(12.dp),
        colors = memoryFieldColors()
    )
}

@Composable
private fun ProfileLine(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.width(104.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun memoryFieldColors() = OutlinedTextFieldDefaults.colors(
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
