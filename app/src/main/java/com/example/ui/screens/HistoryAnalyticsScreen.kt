package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ml.FocusLogisticRegression
import com.example.model.SessionStatus
import com.example.model.StudySession
import com.example.ui.components.BrandedFooter
import com.example.ui.components.FocusPredictionCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.TealAccent
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.DataState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryAnalyticsScreen(
    summary: DashboardSummary?,
    diagnosticState: DataState<String>?,
    onRunDeepDiagnostic: () -> Unit,
    onOpenHelpline: () -> Unit
) {
    if (summary == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val sessions = summary.sessions
    val completedCount = sessions.count { it.status == SessionStatus.COMPLETED.wireValue }
    val earlyExitCount = sessions.count { it.status == SessionStatus.EXITED_EARLY.wireValue }
    val totalLeaves = sessions.sumOf { it.tabLeaveCount.toInt() }
    val weeklySeries = remember(sessions) { computeLastSevenDayMinutes(sessions) }
    val weights = FocusLogisticRegression.normalizedWeights(summary.profile?.mlWeights.orEmpty())
    val bias = summary.profile?.mlBias ?: FocusLogisticRegression.DEFAULT_BIAS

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
                    text = "History & Analytics",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Summary KPI Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        title = "Completed",
                        value = "$completedCount",
                        accent = TealAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Early Exits",
                        value = "$earlyExitCount",
                        accent = CrimsonDanger,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "App Leaves",
                        value = "$totalLeaves",
                        accent = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Day Study Minutes Chart
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Last 7 Days Focus Minutes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        WeeklyBarChart(weeklySeries)
                    }
                }
            }

            // Logistic Regression ML Prediction + Weights
            item {
                FocusPredictionCard(prediction = summary.prediction)
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Logistic Regression Model Weights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        val names = listOf("Duration", "Time Rhythm", "App Leaves", "Exit Rate", "Streak", "Notes Prep")
                        names.forEachIndexed { idx, label ->
                            Text(
                                text = "$label (w$idx): ${String.format(Locale.US, "%+.2f", weights[idx])}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Intercept (b): ${String.format(Locale.US, "%+.2f", bias)} · Updates via online SGD after every session",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // High Thinking Mode AI Diagnostic
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Deep Study Coaching (High Thinking Mode)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Runs extended Gemini reasoning on your focus logs, exit reasons, and ML weights.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = onRunDeepDiagnostic,
                            enabled = diagnosticState !is DataState.Loading,
                            modifier = Modifier.testTag("run_deep_diagnostic_button")
                        ) {
                            if (diagnosticState is DataState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Thinking deeply...")
                            } else {
                                Text("Analyze Study Patterns")
                            }
                        }
                        when (diagnosticState) {
                            is DataState.Ready -> Text(diagnosticState.data, style = MaterialTheme.typography.bodyMedium)
                            is DataState.Error -> Text(diagnosticState.message, color = MaterialTheme.colorScheme.error)
                            else -> Unit
                        }
                    }
                }
            }

            item {
                Text("Session Log", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }

            if (sessions.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No focus sessions recorded yet. Start a Focus Lock session to build your history and train the ML predictor.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(sessions, key = { it.id }) { sess ->
                    SessionLogCard(sess)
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
private fun StatTile(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeeklyBarChart(points: List<Pair<String, Int>>) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (points.maxOfOrNull { it.second } ?: 30).coerceAtLeast(30)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = slotW * 0.52f
            points.forEachIndexed { idx, (_, mins) ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val h = (mins.toFloat() / maxVal.toFloat()) * size.height
                if (h > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { (label, mins) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${mins}m", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SessionLogCard(session: StudySession) {
    val st = session.parsedStatus()
    val badgeColor = when (st) {
        SessionStatus.COMPLETED -> TealAccent
        SessionStatus.EXITED_EARLY -> CrimsonDanger
        SessionStatus.ACTIVE -> AmberWarning
    }
    val dateStr = remember(session.startAtMs) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(session.startAtMs))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(session.topicTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(999.dp), color = badgeColor.copy(alpha = 0.14f)) {
                    Text(
                        text = st.label,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "${session.subjectName} · ${session.durationMin}m · $dateStr · ${session.tabLeaveCount} leave(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!session.exitReason.isNullOrBlank()) {
                Text(
                    text = "Exit reason: ${session.exitReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonDanger
                )
            }
        }
    }
}

private fun computeLastSevenDayMinutes(sessions: List<StudySession>): List<Pair<String, Int>> {
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("EEE", Locale.US)
    val cal = Calendar.getInstance()
    return (6 downTo 0).map { daysAgo ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -daysAgo)
        val key = keyFmt.format(c.time)
        val mins = sessions.filter {
            it.status == SessionStatus.COMPLETED.wireValue &&
                keyFmt.format(Date(it.startAtMs)) == key
        }.sumOf { it.durationMin.toInt() }
        labelFmt.format(c.time) to mins
    }
}
