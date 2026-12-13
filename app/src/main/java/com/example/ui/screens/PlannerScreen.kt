package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.PlannerSlot
import com.example.model.Subject
import com.example.model.Topic
import com.example.ui.components.BrandedFooter
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AmberWarning
import com.example.viewmodel.formatMinutes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PlannerScreen(
    subjects: List<Subject>,
    topics: List<Topic>,
    slots: List<PlannerSlot>,
    onAddSlot: (Topic, String, String, Int, Int, Boolean) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onStartSlot: (PlannerSlot) -> Unit,
    onOpenHelpline: () -> Unit
) {
    val context = LocalContext.current
    val dayChoices = remember { buildNextSevenDays() }
    var selectedDateIndex by remember { mutableIntStateOf(0) }
    var weekMode by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedDay = dayChoices[selectedDateIndex]
    val daySlots = remember(slots, selectedDay.dateKey) {
        slots.filter { it.dateKey == selectedDay.dateKey }.sortedBy { it.startMinute }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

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
                        text = "Day & Hour Planner",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = topics.isNotEmpty(),
                        modifier = Modifier.testTag("add_slot_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Slot")
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !weekMode,
                        onClick = { weekMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) { Text("Day Hourly View") }
                    SegmentedButton(
                        selected = weekMode,
                        onClick = { weekMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) { Text("Week View") }
                }
            }

            if (!weekMode) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(dayChoices.size) { idx ->
                            val day = dayChoices[idx]
                            FilterChip(
                                selected = selectedDateIndex == idx,
                                onClick = { selectedDateIndex = idx },
                                label = { Text(day.label) }
                            )
                        }
                    }
                }

                if (topics.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add at least one Subject and Topic in the Subjects tab before scheduling planner slots.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    // Hourly timeline rows 06:00 through 22:00
                    val hours = (6..22).toList()
                    items(hours, key = { it }) { hour ->
                        val hourStart = hour * 60
                        val hourEnd = hourStart + 60
                        val matching = daySlots.filter {
                            it.startMinute < hourEnd && it.endMinute > hourStart
                        }
                        HourlyPlannerRow(
                            hour = hour,
                            slots = matching,
                            onStartSlot = onStartSlot,
                            onDeleteSlot = onDeleteSlot
                        )
                    }
                }
            } else {
                items(dayChoices, key = { it.dateKey }) { day ->
                    val slotsForDay = slots.filter { it.dateKey == day.dateKey }.sortedBy { it.startMinute }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${day.label} (${day.dateKey})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (slotsForDay.isEmpty()) {
                                Text(
                                    text = "Open day — no slots scheduled",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                slotsForDay.forEach { slot ->
                                    SlotChipCard(
                                        slot = slot,
                                        onStart = { onStartSlot(slot) },
                                        onDelete = { onDeleteSlot(slot.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                BrandedFooter(onOpenHelpline = onOpenHelpline)
                Spacer(Modifier.height(72.dp))
            }
        }
    }

    if (showCreateDialog && topics.isNotEmpty()) {
        CreateSlotDialog(
            topics = topics,
            subjects = subjects,
            dayChoices = dayChoices,
            initialDateIndex = selectedDateIndex,
            existingSlots = slots,
            onDismiss = { showCreateDialog = false },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
            onSave = { topic, colorHex, dateKey, startMin, endMin, reminder ->
                onAddSlot(topic, colorHex, dateKey, startMin, endMin, reminder)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun HourlyPlannerRow(
    hour: Int,
    slots: List<PlannerSlot>,
    onStartSlot: (PlannerSlot) -> Unit,
    onDeleteSlot: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = String.format(Locale.US, "%02d:00", hour),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .width(56.dp)
                .padding(top = 8.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (slots.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                )
            } else {
                slots.forEach { slot ->
                    SlotChipCard(
                        slot = slot,
                        onStart = { onStartSlot(slot) },
                        onDelete = { onDeleteSlot(slot.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotChipCard(
    slot: PlannerSlot,
    onStart: () -> Unit,
    onDelete: () -> Unit
) {
    val color = parseHexColor(slot.subjectColorHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(slot.topicTitle, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${formatMinutes(slot.startMinute.toInt())} – ${formatMinutes(slot.endMinute.toInt())}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (slot.reminderEnabled) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "10 min reminder enabled",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            OutlinedButton(onClick = onStart, modifier = Modifier.height(40.dp)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("Start")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete slot ${slot.topicTitle}")
            }
        }
    }
}

@Composable
private fun CreateSlotDialog(
    topics: List<Topic>,
    subjects: List<Subject>,
    dayChoices: List<DayOption>,
    initialDateIndex: Int,
    existingSlots: List<PlannerSlot>,
    onDismiss: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSave: (Topic, String, String, Int, Int, Boolean) -> Unit
) {
    var topicIdx by remember { mutableIntStateOf(0) }
    var dayIdx by remember { mutableIntStateOf(initialDateIndex) }
    var startHour by remember { mutableIntStateOf(9) }
    var durationMin by remember { mutableIntStateOf(45) }
    var reminder by remember { mutableStateOf(true) }

    val selectedTopic = topics[topicIdx]
    val selectedDay = dayChoices[dayIdx]
    val startMinute = startHour * 60
    val endMinute = (startMinute + durationMin).coerceAtMost(1440)
    val subjectColorHex = subjects.firstOrNull { it.id == selectedTopic.subjectId }?.colorHex ?: "#3B3F8F"

    val overlaps = existingSlots.any { slot ->
        slot.dateKey == selectedDay.dateKey &&
            startMinute < slot.endMinute &&
            endMinute > slot.startMinute
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Study Slot") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Topic", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(topics.size) { idx ->
                        FilterChip(
                            selected = topicIdx == idx,
                            onClick = { topicIdx = idx },
                            label = { Text(topics[idx].title.take(24)) }
                        )
                    }
                }

                Text("Day", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dayChoices.size) { idx ->
                        FilterChip(
                            selected = dayIdx == idx,
                            onClick = { dayIdx = idx },
                            label = { Text(dayChoices[idx].label) }
                        )
                    }
                }

                Text("Start Hour: ${formatMinutes(startMinute)} – ${formatMinutes(endMinute)}", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((6..22).toList()) { hr ->
                        FilterChip(
                            selected = startHour == hr,
                            onClick = { startHour = hr },
                            label = { Text("${hr}:00") }
                        )
                    }
                }

                Text("Duration", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 45, 60, 90).forEach { dur ->
                        FilterChip(
                            selected = durationMin == dur,
                            onClick = { durationMin = dur },
                            label = { Text("${dur}m") }
                        )
                    }
                }

                if (overlaps) {
                    Surface(
                        color = AmberWarning.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Overlap warning: another study slot overlaps this time.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("10-min reminder alert", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = reminder,
                        onCheckedChange = { checked ->
                            reminder = checked
                            if (checked) onRequestNotificationPermission()
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reminder) onRequestNotificationPermission()
                    onSave(selectedTopic, subjectColorHex, selectedDay.dateKey, startMinute, endMinute, reminder)
                },
                modifier = Modifier.testTag("save_slot_button")
            ) {
                Text("Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

data class DayOption(val dateKey: String, val label: String)

private fun buildNextSevenDays(): List<DayOption> {
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("EEE d", Locale.US)
    val cal = Calendar.getInstance()
    return (0..6).map { offset ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, offset)
        val lbl = when (offset) {
            0 -> "Today"
            1 -> "Tomorrow"
            else -> labelFmt.format(c.time)
        }
        DayOption(dateKey = keyFmt.format(c.time), label = lbl)
    }
}
