package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.isValidProfileEmail
import com.example.data.isValidProfilePhone
import com.example.model.UserProfile
import com.example.ui.components.ProfileAvatar
import com.example.util.ProfilePhotoHelper
import kotlinx.coroutines.launch

@Composable
fun MakeProfileScreen(
    existingProfile: UserProfile? = null,
    onUnlockProfile: suspend (credentialInput: String) -> Result<Unit> = { Result.success(Unit) },
    onSaveProfile: suspend (
        name: String,
        phone: String,
        gmail: String,
        country: String,
        dpPath: String?
    ) -> Result<Unit>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var showProfileForm by rememberSaveable { mutableStateOf(false) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var gmail by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }
    var dpPath by rememberSaveable { mutableStateOf<String?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var unlockCredentialInput by rememberSaveable { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }
    var isUnlocking by remember { mutableStateOf(false) }

    if (showProfileForm) {
        BackHandler(enabled = !isSaving) {
            showProfileForm = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                errorMessage = null
                ProfilePhotoHelper.savePickedPhotoToInternal(context, uri)
                    .onSuccess { savedPath ->
                        dpPath = savedPath
                    }
                    .onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Could not load selected image."
                    }
                isProcessingPhoto = false
            }
        }
    }

    fun submitProfile() {
        focusManager.clearFocus()
        errorMessage = null
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanGmail = gmail.trim()
        val cleanCountry = country.trim()

        when {
            cleanName.isEmpty() -> {
                errorMessage = "Please enter your name."
                return
            }
            !isValidProfilePhone(cleanPhone) -> {
                errorMessage = "Please enter a valid phone number (7–15 digits)."
                return
            }
            !isValidProfileEmail(cleanGmail) -> {
                errorMessage = "Please enter a valid Gmail address."
                return
            }
            cleanCountry.isEmpty() -> {
                errorMessage = "Please enter your country."
                return
            }
        }

        scope.launch {
            isSaving = true
            val res = onSaveProfile(cleanName, cleanPhone, cleanGmail, cleanCountry, dpPath)
            isSaving = false
            res.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Could not save profile."
            }
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        modifier = Modifier.padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Study Planner Emblem",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "STUDY PLANNER",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Plan it. Lock in. Finish it.",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(22.dp))

                AnimatedContent(
                    targetState = showProfileForm,
                    label = "MakeProfileStep"
                ) { inForm ->
                    if (!inForm) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (existingProfile != null) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ProfileAvatar(
                                            dpPath = existingProfile.dpPath,
                                            displayName = existingProfile.displayName,
                                            size = 76.dp
                                        )
                                        Text(
                                            text = "Welcome back, ${existingProfile.displayName}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                existingProfile.country.takeIf { it.isNotBlank() },
                                                "Profile Logged Out"
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        OutlinedTextField(
                                            value = unlockCredentialInput,
                                            onValueChange = {
                                                unlockCredentialInput = it
                                                unlockError = null
                                            },
                                            label = { Text("Enter Registered Gmail or Phone No") },
                                            singleLine = true,
                                            enabled = !isUnlocking,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("unlock_verify_input")
                                        )
                                        unlockError?.let { err ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = err,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                focusManager.clearFocus()
                                                scope.launch {
                                                    isUnlocking = true
                                                    unlockError = null
                                                    val res = onUnlockProfile(unlockCredentialInput)
                                                    isUnlocking = false
                                                    res.onFailure { err ->
                                                        unlockError = err.localizedMessage ?: "Verification failed."
                                                    }
                                                }
                                            },
                                            enabled = !isUnlocking,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("unlock_profile_button")
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (isUnlocking) "Verifying..." else "Log In as ${existingProfile.displayName}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showProfileForm = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("make_profile_button")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null)
                                    Spacer(Modifier.width(10.dp))
                                    Text("MAKE NEW PROFILE", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Text(
                                            text = "Welcome to Study Planner",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Create your personal student profile on this device to get started.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )

                                        Button(
                                            onClick = { showProfileForm = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(54.dp)
                                                .testTag("make_profile_button")
                                        ) {
                                            Icon(Icons.Filled.PersonAdd, contentDescription = null)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = "MAKE PROFILE",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Make Your Profile",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tell us a bit about yourself to personalize your Study Planner.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Optional Display Picture (DP)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.BottomEnd,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(enabled = !isSaving && !isProcessingPhoto) {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .testTag("dp_avatar_picker")
                                    ) {
                                        ProfileAvatar(
                                            dpPath = dpPath,
                                            displayName = fullName,
                                            size = 92.dp
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AddAPhoto,
                                                contentDescription = "Upload display picture",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .padding(6.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = !isSaving && !isProcessingPhoto,
                                            modifier = Modifier.testTag("upload_dp_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AddAPhoto,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (isProcessingPhoto) "Loading..."
                                                else if (dpPath != null) "Change DP (Optional)"
                                                else "Upload DP (Optional)"
                                            )
                                        }
                                        if (dpPath != null) {
                                            TextButton(
                                                onClick = {
                                                    ProfilePhotoHelper.deleteSavedPhoto(context)
                                                    dpPath = null
                                                },
                                                enabled = !isSaving,
                                                modifier = Modifier.testTag("remove_dp_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remove DP",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = {
                                        fullName = it
                                        errorMessage = null
                                    },
                                    label = { Text("Full Name") },
                                    placeholder = { Text("e.g. Divyam Goenka") },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_name_input")
                                )

                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { input ->
                                        phone = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                        errorMessage = null
                                    },
                                    label = { Text("Phone Number") },
                                    placeholder = { Text("+91 98765 43210") },
                                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_phone_input")
                                )

                                OutlinedTextField(
                                    value = gmail,
                                    onValueChange = {
                                        gmail = it
                                        errorMessage = null
                                    },
                                    label = { Text("Gmail") },
                                    placeholder = { Text("yourname@gmail.com") },
                                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_gmail_input")
                                )

                                OutlinedTextField(
                                    value = country,
                                    onValueChange = {
                                        country = it
                                        errorMessage = null
                                    },
                                    label = { Text("Country") },
                                    placeholder = { Text("e.g. India") },
                                    leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_country_input")
                                )

                                if (!errorMessage.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = errorMessage!!,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { submitProfile() },
                                    enabled = !isSaving && !isProcessingPhoto,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("save_profile_button")
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Saving Profile...")
                                    } else {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Save Profile",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { showProfileForm = false },
                                    enabled = !isSaving,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Back")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
