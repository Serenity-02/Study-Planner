package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Subject
import com.example.model.Topic
import com.example.model.TopicStatus
import com.example.ui.components.BrandedFooter
import com.example.ui.components.parseHexColor
import com.example.ui.theme.SubjectPaletteHex
import com.example.ui.theme.TealAccent
import com.example.viewmodel.ExtractionUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsScreen(
    subjects: List<Subject>,
    topics: List<Topic>,
    extractionState: ExtractionUiState,
    onAddSubject: (String, String) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onAddTopic: (Subject, String, String, Int) -> Unit,
    onUpdateTopicStatus: (String, TopicStatus) -> Unit,
    onDeleteTopic: (String) -> Unit,
    onPickFileForExtraction: (android.net.Uri, String) -> Unit,
    onExtractPastedText: (String, String) -> Unit,
    onToggleDraftSelected: (Int) -> Unit,
    onUpdateDraftTitle: (Int, String) -> Unit,
    onSaveExtractedDrafts: (Subject) -> Unit,
    onClearExtraction: () -> Unit,
    onStartTopicSession: (Topic) -> Unit,
    onOpenHelpline: () -> Unit
) {
    val context = LocalContext.current
    var selectedSubjectId by remember(subjects) {
        mutableStateOf(subjects.firstOrNull()?.id)
    }
    val activeSubject = subjects.firstOrNull { it.id == selectedSubjectId } ?: subjects.firstOrNull()
    val visibleTopics = if (activeSubject == null) topics else topics.filter { it.subjectId == activeSubject.id }

    var showNewSubjectDialog by remember { mutableStateOf(false) }
    var showAddTopicDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val subj = activeSubject ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            onPickFileForExtraction(uri, subj.name)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subjects & Topics",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showNewSubjectDialog = true },
                        modifier = Modifier.testTag("add_subject_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Subject")
                    }
                }
            }

            // Subjects Row
            item {
                if (subjects.isEmpty()) {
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
                                "Create your first subject",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Group topics by course or exam, then type, paste, or upload TXT/PDF/DOCX files.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showNewSubjectDialog = true },
                                modifier = Modifier.testTag("empty_create_subject_button")
                            ) {
                                Text("Create Subject")
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subjects, key = { it.id }) { subject ->
                            val selected = activeSubject?.id == subject.id
                            val dotColor = parseHexColor(subject.colorHex)
                            FilterChip(
                                selected = selected,
                                onClick = { selectedSubjectId = subject.id },
                                label = { Text(subject.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete subject ${subject.name}",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onDeleteSubject(subject.id) }
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            // Action Buttons for Active Subject
            if (activeSubject != null) {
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
                                    Text("Extracting study topics with Gemini AI...")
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
                                        onClick = { activeSubject?.let(onSaveExtractedDrafts) },
                                        enabled = activeSubject != null,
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

            // Topics List
            if (activeSubject != null && visibleTopics.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No topics in ${activeSubject.name} yet. Tap \"Add / Paste Topic\" or upload a file (max 5 MB).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(visibleTopics, key = { it.id }) { topic ->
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

    if (showNewSubjectDialog) {
        NewSubjectDialog(
            onDismiss = { showNewSubjectDialog = false },
            onSave = { name, hex ->
                onAddSubject(name, hex)
                showNewSubjectDialog = false
            }
        )
    }

    if (showAddTopicDialog && activeSubject != null) {
        AddOrPasteTopicDialog(
            subjectName = activeSubject.name,
            onDismiss = { showAddTopicDialog = false },
            onAddSingle = { title, notes, mins ->
                onAddTopic(activeSubject, title, notes, mins)
                showAddTopicDialog = false
            },
            onExtractPaste = { pasted ->
                onExtractPastedText(pasted, activeSubject.name)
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
                        text = "${topic.subjectName} · Est. ${topic.estMinutes} min" +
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
                    Text("Study")
                }
            }
        }
    }
}

@Composable
private fun NewSubjectDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf(SubjectPaletteHex.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name (e.g., Organic Chemistry)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subject_name_input")
                )
                Text("Color Tag", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubjectPaletteHex.forEach { hex ->
                        val c = parseHexColor(hex)
                        val isSel = selectedHex == hex
                        Box(
                            modifier = Modifier
                                .size(if (isSel) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { selectedHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selectedHex) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_subject_button")
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddOrPasteTopicDialog(
    subjectName: String,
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
        title = { Text("Add to $subjectName") },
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
