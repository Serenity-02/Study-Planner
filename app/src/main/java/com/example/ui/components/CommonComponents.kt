package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ml.FocusPrediction
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.TealAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

enum class LegalSheetKind(val title: String) {
    TERMS("Terms of Use"),
    PRIVACY("Privacy Policy"),
    CONTACT("Contact & Support")
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF3B3F8F)): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }

fun openSupportEmail(context: Context, subject: String = "STUDY PLANNER Support") {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:rgoenka@gmail.com")
        putExtra(Intent.EXTRA_EMAIL, arrayOf("rgoenka@gmail.com"))
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Email Support"))
    } catch (_: Exception) {
    }
}

@Composable
fun BrandedFooter(
    onOpenHelpline: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<LegalSheetKind?>(null) }
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Created by DIVYAM · Support: rgoenka@gmail.com",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Terms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { activeDialog = LegalSheetKind.TERMS }
                    .padding(vertical = 4.dp, horizontal = 4.dp)
                    .testTag("footer_terms_link")
            )
            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "Privacy",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { activeDialog = LegalSheetKind.PRIVACY }
                    .padding(vertical = 4.dp, horizontal = 4.dp)
                    .testTag("footer_privacy_link")
            )
            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "Contact",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { activeDialog = LegalSheetKind.CONTACT }
                    .padding(vertical = 4.dp, horizontal = 4.dp)
                    .testTag("footer_contact_link")
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "© $year STUDY PLANNER. All rights reserved.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }

    activeDialog?.let { kind ->
        LegalInfoDialog(
            kind = kind,
            onDismiss = { activeDialog = null },
            onEmailSupport = { openSupportEmail(context) },
            onOpenHelpline = onOpenHelpline
        )
    }
}

@Composable
fun LegalInfoDialog(
    kind: LegalSheetKind,
    onDismiss: () -> Unit,
    onEmailSupport: () -> Unit,
    onOpenHelpline: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (kind == LegalSheetKind.CONTACT) Icons.Filled.Email else Icons.Outlined.Info,
                contentDescription = kind.title
            )
        },
        title = { Text(kind.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (kind) {
                    LegalSheetKind.TERMS -> {
                        Text(
                            "STUDY PLANNER (\"Plan it. Lock in. Finish it.\") is created by DIVYAM for personal academic productivity.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Focus Lock Notice: No mobile app can disable device emergency calls or system power hardware without OS-level Device Admin/Screen Pinning. Focus Lock uses screen wake locks, back-button guards, app-leave tracking, and an Emergency Exit puzzle to help you stay accountable.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "AI & User Content: You own the subjects, topics, and notes you upload. AI topic extraction and study puzzles are generated solely from your submitted text.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    LegalSheetKind.PRIVACY -> {
                        Text(
                            "Offline Device-Local Mode: Your profile (name, phone, Gmail, country, and optional DP) along with your subjects, topics, planner slots, session history, and on-device Logistic Regression weights are stored locally on this device.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "AI Processing: When you use AI topic extraction, puzzle generation, or Helpline AI, only that request's prompt is processed via Gemini AI. No personal data is sold or used for ads.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Your Controls: You can export all local data as JSON or delete your local data and reset your profile anytime from Settings. Contact rgoenka@gmail.com with any privacy question.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    LegalSheetKind.CONTACT -> {
                        Text(
                            "Creator: DIVYAM\nSupport Email: rgoenka@gmail.com\nExpected Response Time: Within 24–48 business hours.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (onOpenHelpline != null) {
                            Text(
                                "For quick how-to questions about Focus Lock, Screen Pinning, or Emergency Exit puzzles, try our instant AI Helpline Chatbot anytime.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text(
                                "Need help getting started? Email support directly or sign in to access the in-app AI Helpline Chatbot.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (kind == LegalSheetKind.CONTACT) {
                TextButton(onClick = {
                    onEmailSupport()
                    onDismiss()
                }) {
                    Text("Email rgoenka@gmail.com")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            if (kind == LegalSheetKind.CONTACT && onOpenHelpline != null) {
                TextButton(onClick = {
                    onDismiss()
                    onOpenHelpline()
                }) {
                    Text("Open Chatbot")
                }
            } else if (kind == LegalSheetKind.CONTACT) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun ProgressRing(
    progress: Float,
    centerLabel: String,
    subtitle: String,
    color: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(92.dp)) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FocusPredictionCard(
    prediction: FocusPrediction,
    onApplyRecommendedDuration: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pct = (prediction.completionProbability * 100).toInt().coerceIn(1, 99)
    val badgeColor = when {
        pct >= 75 -> TealAccent
        pct >= 55 -> AmberWarning
        else -> CrimsonDanger
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = "ML Focus Predictor",
                            tint = badgeColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ML Focus Predictor",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "On-device Logistic Regression · ${prediction.samplesTrained} session(s) trained",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { prediction.completionProbability.toFloat().coerceIn(0.02f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = badgeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Text(
                text = "${prediction.riskLabel} — Top boost: ${prediction.topPositiveDriver} · Watch: ${prediction.topRiskDriver}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Optimal block right now: ${prediction.recommendedDurationMin} min",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (onApplyRecommendedDuration != null) {
                    TextButton(
                        onClick = { onApplyRecommendedDuration(prediction.recommendedDurationMin) },
                        modifier = Modifier.testTag("apply_ml_duration_button")
                    ) {
                        Text("Use ${prediction.recommendedDurationMin}m")
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAvatar(
    dpPath: String?,
    displayName: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(dpPath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(dpPath) {
        bitmap = if (!dpPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                val file = File(dpPath)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }
        } else {
            null
        }
    }

    val initials = remember(displayName) {
        displayName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = "Profile picture of ${displayName.ifBlank { "Student" }}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (initials.isNotEmpty()) {
            Text(
                text = initials,
                style = if (size >= 72.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = "Default profile avatar",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}
