package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Topic
import com.example.model.TopicStatus
import com.example.ui.components.BrandedFooter
import com.example.ui.theme.TealAccent
import com.example.viewmodel.ExtractionUiState

@Composable
fun TopicsScreen(
    topics: List<Topic>,
    extractionState: ExtractionUiState,
    onAddTopic: (String, String, Int) -> Unit,
    onUpdateTopicStatus: (String, TopicStatus) -> Unit,
    onDeleteTopic: (String) -> Unit,
    onPickFileForExtraction: (android.net.Uri) -> Unit,
    onExtractPastedText: (String) -> Unit,
    onToggleDraftSelected: (Int) -> Unit,
    onUpdateDraftTitle: (Int, String) -> Unit,
    onSaveExtractedDrafts: () -> Unit,
    onClearExtraction: () -> Unit,
    onStartTopicSession: (Topic) -> Unit,
    onOpenTimerTab: () -> Unit,
    onOpenHelpline: () -> Unit
) {
    var showAddTopicDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickFileForExtraction(uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Study Topics",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Timer Status Banner (Disabled until topics exist, Enabled as soon as a topic is added)
            item {
                if (topics.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockClock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Timer Locked",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Add at least one topic below to enable and show the Focus Timer.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Focus Timer Enabled",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${topics.size} topic(s) ready. Start a timer to lock in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Button(
                                onClick = onOpenTimerTab,
                                modifier = Modifier.testTag("topics_start_timer_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Timer")
                            }
                        }
                    }
                }
            }

            // Action Buttons (Add / Upload)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showAddTopicDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_topic_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add / Paste Topic")
                    }
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "text/plain",
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("upload_notes_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Upload TXT/PDF/DOCX")
                    }
                }
            }

            // AI Extraction Review Card
            if (extractionState.loading || extractionState.drafts.isNotEmpty() || extractionState.error != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "AI Topic Extraction Review" + (extractionState.sourceFileName?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (extractionState.loading) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Extracting study topics with AI...")
                                }
                            } else if (extractionState.error != null) {
                                Text(extractionState.error, color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = onClearExtraction) { Text("Dismiss") }
                            } else {
                                extractionState.drafts.forEachIndexed { idx, draft ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = draft.selected,
                                            onCheckedChange = { onToggleDraftSelected(idx) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            OutlinedTextField(
                                                value = draft.title,
                                                onValueChange = { onUpdateDraftTitle(idx, it) },
                                                singleLine = true,
                                                label = { Text("Topic (${draft.estMinutes}m)") },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            if (draft.notes.isNotBlank()) {
                                                Text(
                                                    text = draft.notes,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onSaveExtractedDrafts,
                                        modifier = Modifier.testTag("save_extracted_topics_button")
                                    ) {
                                        Text("Save Selected")
                                    }
                                    TextButton(onClick = onClearExtraction) { Text("Cancel") }
                                }
                            }
                        }
                    }
                }
            }

            // Topics List or Empty State
            if (topics.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_subjects_1797173542341),
                                contentDescription = "Books and study notes illustration",
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                "Add your first study topic",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Type a topic, paste your syllabus, or upload TXT/PDF/DOCX notes to unlock the Focus Timer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showAddTopicDialog = true },
                                modifier = Modifier.testTag("empty_add_topic_button")
                            ) {
                                Text("Add Topic")
                            }
                        }
                    }
                }
            } else {
                items(topics, key = { it.id }) { topic ->
                    TopicCard(
                        topic = topic,
                        onCycleStatus = {
                            val next = when (topic.parsedStatus()) {
                                TopicStatus.NOT_STARTED -> TopicStatus.IN_PROGRESS
                                TopicStatus.IN_PROGRESS -> TopicStatus.COMPLETED
                                TopicStatus.COMPLETED -> TopicStatus.NOT_STARTED
                            }
                            onUpdateTopicStatus(topic.id, next)
                        },
                        onStartSession = { onStartTopicSession(topic) },
                        onDelete = { onDeleteTopic(topic.id) }
                    )
                }
            }

            item {
                BrandedFooter(onOpenHelpline = onOpenHelpline)
                Spacer(Modifier.height(72.dp))
            }
        }
    }

    if (showAddTopicDialog) {
        AddOrPasteTopicDialog(
            onDismiss = { showAddTopicDialog = false },
            onAddSingle = { title, notes, mins ->
                onAddTopic(title, notes, mins)
                showAddTopicDialog = false
            },
            onExtractPaste = { pasted ->
                onExtractPastedText(pasted)
                showAddTopicDialog = false
            }
        )
    }
}

@Composable
private fun TopicCard(
    topic: Topic,
    onCycleStatus: () -> Unit,
    onStartSession: () -> Unit,
    onDelete: () -> Unit
) {
    val status = topic.parsedStatus()
    val statusColor = when (status) {
        TopicStatus.COMPLETED -> TealAccent
        TopicStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
        TopicStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Est. ${topic.estMinutes} min" +
                            (topic.sourceFileName?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete topic ${topic.title}")
                }
            }
            if (topic.notesText.isNotBlank()) {
                Text(
                    text = topic.notesText.take(200),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    modifier = Modifier.clickable(onClick = onCycleStatus)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(status.label, style = MaterialTheme.typography.labelLarge, color = statusColor)
                    }
                }
                Button(onClick = onStartSession, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Start Timer")
                }
            }
        }
    }
}

@Composable
private fun AddOrPasteTopicDialog(
    onDismiss: () -> Unit,
    onAddSingle: (String, String, Int) -> Unit,
    onExtractPaste: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var estMinStr by remember { mutableStateOf("30") }
    var pastedList by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Study Topic") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Single Topic") })
                    Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Paste & Extract") })
                }
                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Topic Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("topic_title_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Study Notes (used for Emergency Exit puzzles)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = estMinStr,
                        onValueChange = { estMinStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Estimated Minutes (5–600)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = pastedList,
                        onValueChange = { pastedList = it },
                        label = { Text("Paste syllabus, outline, or study notes") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("paste_notes_input")
                    )
                }
            }
        },
        confirmButton = {
            if (tabIndex == 0) {
                Button(
                    onClick = { onAddSingle(title, notes, estMinStr.toIntOrNull() ?: 30) },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier.testTag("save_topic_button")
                ) { Text("Save Topic") }
            } else {
                Button(
                    onClick = { onExtractPaste(pastedList) },
                    enabled = pastedList.trim().length >= 10,
                    modifier = Modifier.testTag("extract_paste_button")
                ) { Text("Extract Topics") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
