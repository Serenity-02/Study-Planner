package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.ui.components.BrandedFooter
import com.example.ui.components.LegalInfoDialog
import com.example.ui.components.LegalSheetKind
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.openSupportEmail
import com.example.ui.theme.CrimsonDanger
import com.example.util.ProfilePhotoHelper
import kotlinx.coroutines.launch

@Composable
fun SettingsLegalScreen(
    profile: UserProfile?,
    onSaveSettings: (
        displayName: String,
        phone: String,
        email: String,
        country: String,
        dpPath: String?,
        defaultDurationMin: Int,
        alarmSoundEnabled: Boolean,
        darkModePreference: String
    ) -> Unit,
    onBuildExportJson: () -> String,
    onLogout: suspend (credentialInput: String) -> Result<Unit>,
    onDeleteAllData: suspend (credentialInput: String) -> Result<Unit>,
    onOpenHelpline: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Student") }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone ?: "") }
    var email by remember(profile?.email) { mutableStateOf(profile?.email ?: "") }
    var country by remember(profile?.country) { mutableStateOf(profile?.country ?: "") }
    var dpPath by remember(profile?.dpPath) { mutableStateOf(profile?.dpPath) }

    var durationStr by remember(profile?.defaultDurationMin) { mutableStateOf((profile?.defaultDurationMin ?: 25L).toString()) }
    var alarmSound by remember(profile?.alarmSoundEnabled) { mutableStateOf(profile?.alarmSoundEnabled ?: true) }
    var themePref by remember(profile?.darkModePreference) { mutableStateOf(profile?.darkModePreference ?: "system") }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var logoutCredentialInput by remember { mutableStateOf("") }
    var logoutError by remember { mutableStateOf<String?>(null) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteCredentialInput by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var activeLegal by remember { mutableStateOf<LegalSheetKind?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ProfilePhotoHelper.savePickedPhotoToInternal(context, uri)
                    .onSuccess { saved ->
                        dpPath = saved
                        exportNotice = "Display picture updated. Tap Save Profile & Preferences to apply."
                    }
                    .onFailure { err ->
                        exportNotice = err.localizedMessage ?: "Could not load selected image."
                    }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = onBuildExportJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                }
                exportNotice = "Exported Study Planner JSON backup successfully."
            } catch (e: Exception) {
                exportNotice = e.localizedMessage ?: "Export failed."
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profile, Settings & Legal",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // Profile & Focus Preferences
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your Profile & Timer Defaults", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProfileAvatar(dpPath = dpPath, displayName = displayName, size = 64.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (dpPath != null) "Change DP" else "Upload DP")
                            }
                            if (dpPath != null) {
                                TextButton(
                                    onClick = {
                                        ProfilePhotoHelper.deleteSavedPhoto(context)
                                        dpPath = null
                                    }
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { input -> phone = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' } },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Gmail") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Default Focus Duration (5–240 min)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Completion Alarm Sound")
                        Switch(checked = alarmSound, onCheckedChange = { alarmSound = it })
                    }
                    Text("Appearance", style = MaterialTheme.typography.labelLarge)
                    val options = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        options.forEachIndexed { idx, (key, label) ->
                            SegmentedButton(
                                selected = themePref == key,
                                onClick = { themePref = key },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                            ) { Text(label) }
                        }
                    }
                    Button(
                        onClick = {
                            onSaveSettings(
                                displayName,
                                phone,
                                email,
                                country,
                                dpPath,
                                (durationStr.toIntOrNull() ?: 25).coerceIn(5, 240),
                                alarmSound,
                                themePref
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                    ) { Text("Save Profile & Preferences") }
                }
            }

            // Support & Legal
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Contact, Support & Legal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Created by DIVYAM · Support: rgoenka@gmail.com (Response within 24–48 business hours)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { openSupportEmail(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Email Support")
                        }
                        OutlinedButton(
                            onClick = onOpenHelpline,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Helpline AI")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { activeLegal = LegalSheetKind.TERMS }) { Text("Terms of Use") }
                        TextButton(onClick = { activeLegal = LegalSheetKind.PRIVACY }) { Text("Privacy Policy") }
                    }
                }
            }

            // Session Security & Authorised Logout
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Authorised Session",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "You stay logged in permanently across restarts. Only the authorised profile owner can log out using their registered Gmail or Phone Number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            logoutCredentialInput = ""
                            logoutError = null
                            showLogoutConfirm = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Logout (Authorised User Only)")
                    }
                }
            }

            // Export & Delete Local Data
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Device-Local Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "All study records are stored offline on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { exportLauncher.launch("study_planner_backup.json") },
                        modifier = Modifier.fillMaxWidth().testTag("export_json_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export All Data (JSON)")
                    }
                    exportNotice?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        onClick = {
                            deleteCredentialInput = ""
                            deleteError = null
                            showDeleteConfirm = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                        modifier = Modifier.fillMaxWidth().testTag("delete_all_data_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete All Data & Reset Profile")
                    }
                }
            }

            BrandedFooter(onOpenHelpline = onOpenHelpline)
            Spacer(Modifier.height(72.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isLoggingOut) showLogoutConfirm = false },
            icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            title = { Text("Authorised User Logout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Verify you are ${profile?.displayName ?: "the authorised user"} by entering your registered Gmail or Phone Number to log out. Your study data stays safely saved on this device."
                    )
                    OutlinedTextField(
                        value = logoutCredentialInput,
                        onValueChange = {
                            logoutCredentialInput = it
                            logoutError = null
                        },
                        label = { Text("Registered Gmail or Phone No") },
                        singleLine = true,
                        enabled = !isLoggingOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("logout_verify_input")
                    )
                    logoutError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isLoggingOut,
                    onClick = {
                        scope.launch {
                            isLoggingOut = true
                            val res = onLogout(logoutCredentialInput)
                            isLoggingOut = false
                            res.onSuccess {
                                showLogoutConfirm = false
                            }.onFailure { err ->
                                logoutError = err.localizedMessage ?: "Verification failed."
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_logout_button")
                ) { Text(if (isLoggingOut) "Verifying..." else "Confirm Logout") }
            },
            dismissButton = {
                TextButton(
                    enabled = !isLoggingOut,
                    onClick = { showLogoutConfirm = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteConfirm = false },
            title = { Text("Reset Profile & Delete Local Data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This permanently clears your profile, DP, subjects, topics, planner slots, session history, ML weights, and chat history from this device. Enter your registered Gmail or Phone Number to confirm.")
                    OutlinedTextField(
                        value = deleteCredentialInput,
                        onValueChange = {
                            deleteCredentialInput = it
                            deleteError = null
                        },
                        label = { Text("Registered Gmail or Phone No") },
                        singleLine = true,
                        enabled = !isDeleting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_verify_input")
                    )
                    deleteError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDeleting,
                    onClick = {
                        scope.launch {
                            isDeleting = true
                            val res = onDeleteAllData(deleteCredentialInput)
                            isDeleting = false
                            res.onSuccess {
                                showDeleteConfirm = false
                            }.onFailure { err ->
                                deleteError = err.localizedMessage ?: "Verification failed."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) { Text(if (isDeleting) "Deleting..." else "Delete & Reset") }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { showDeleteConfirm = false }
                ) { Text("Cancel") }
            }
        )
    }

    activeLegal?.let { kind ->
        LegalInfoDialog(
            kind = kind,
            onDismiss = { activeLegal = null },
            onEmailSupport = { openSupportEmail(context) },
            onOpenHelpline = onOpenHelpline
        )
    }
}
