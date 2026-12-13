package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PlannerSlot
import com.example.ui.components.BrandedFooter
import com.example.ui.components.FocusPredictionCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.ProgressRing
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.TealAccent
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.formatMinutes

@Composable
fun DashboardScreen(
    summary: DashboardSummary?,
    onStartNow: (topicId: String?, slotId: String?, durationMin: Int?) -> Unit,
    onGoToPlanner: () -> Unit,
    onGoToSubjects: () -> Unit,
    onOpenHelpline: () -> Unit
) {
    if (summary == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val totalTopics = summary.topics.size
    val topicProgress = if (totalTopics > 0) {
        summary.completedTopicsCount.toFloat() / totalTopics.toFloat()
    } else 0f

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            dpPath = summary.profile?.dpPath,
                            displayName = summary.profile?.displayName ?: "Student",
                            size = 48.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome back, ${summary.profile?.displayName ?: "Student"}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val subtitle = buildString {
                                append("Plan it. Lock in. Finish it.")
                                val c = summary.profile?.country?.trim().orEmpty()
                                if (c.isNotEmpty()) append(" · $c")
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AmberWarning.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = "Study streak",
                                tint = AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${summary.profile?.streakDays ?: 0} streak",
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberWarning
                            )
                        }
                    }
                }
            }

            // Next Scheduled Session or Quick Start Hero Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val next = summary.nextSlot
                        if (next != null) {
                            Text(
                                text = "UP NEXT TODAY · ${formatMinutes(next.startMinute.toInt())} – ${formatMinutes(next.endMinute.toInt())}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = next.topicTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = {
                                    val dur = (next.endMinute - next.startMinute).toInt().coerceIn(5, 240)
                                    onStartNow(next.topicId, next.id, dur)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("dashboard_start_next_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Lock In & Start Session")
                            }
                        } else {
                            Text(
                                text = if (summary.topics.isEmpty()) "READY TO BEGIN?" else "NO SESSION SCHEDULED NEXT",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (summary.topics.isEmpty()) {
                                    "Add a subject and topic first, or upload study notes to extract topics."
                                } else {
                                    "Start an instant Focus Lock session or schedule a slot on today's timeline."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (summary.topics.isEmpty()) {
                                    Button(
                                        onClick = onGoToSubjects,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("dashboard_add_topics_button")
                                    ) {
                                        Text("Add Topics")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            onStartNow(
                                                summary.topics.firstOrNull()?.id,
                                                null,
                                                summary.prediction.recommendedDurationMin
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("dashboard_start_now_button")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Start Now")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onGoToPlanner,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_open_planner_button")
                                ) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Planner")
                                }
                            }
                        }
                    }
                }
            }

            // Metrics Row: Progress Ring + Weekly Minutes
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProgressRing(
                            progress = topicProgress,
                            centerLabel = "${summary.completedTopicsCount}/$totalTopics",
                            subtitle = "Topics",
                            color = TealAccent
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${summary.weeklyMinutes} min",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Focused in last 7 days",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${summary.subjects.size} subject(s) · ${summary.sessions.size} total session(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // On-Device ML Logistic Regression Predictor
            item {
                FocusPredictionCard(
                    prediction = summary.prediction,
                    onApplyRecommendedDuration = { recMin ->
                        onStartNow(summary.topics.firstOrNull()?.id, null, recMin)
                    }
                )
            }

            // Today's Scheduled Slots
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Plan (${summary.todayKey})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = onGoToPlanner) {
                        Text("Edit Plan")
                    }
                }
            }

            if (summary.todaySlots.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No study blocks scheduled for today yet. Tap Planner to schedule an hour slot.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(summary.todaySlots, key = { it.id }) { slot ->
                    TodaySlotRow(
                        slot = slot,
                        onStart = {
                            val dur = (slot.endMinute - slot.startMinute).toInt().coerceIn(5, 240)
                            onStartNow(slot.topicId, slot.id, dur)
                        }
                    )
                }
            }

            item {
                BrandedFooter(onOpenHelpline = onOpenHelpline)
                Spacer(Modifier.height(72.dp))
            }
        }
    }
}

@Composable
private fun TodaySlotRow(
    slot: PlannerSlot,
    onStart: () -> Unit
) {
    val dotColor = parseHexColor(slot.subjectColorHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(slot.topicTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${formatMinutes(slot.startMinute.toInt())} – ${formatMinutes(slot.endMinute.toInt())}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onStart,
                modifier = Modifier.height(44.dp)
            ) {
                Text("Start")
            }
        }
    }
}
