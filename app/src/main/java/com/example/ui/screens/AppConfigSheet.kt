package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.RuntimeConfigManager
import com.example.ui.theme.CoralPrimary

/**
 * In-app configuration sheet allowing users to enter or import `YOUTUBE_API_KEY`
 * and `google-services.json` (raw JSON or Base64) directly on the device.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppConfigSheet(
    onSaved: (firebaseInitialized: Boolean, message: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configManager = remember(context) { RuntimeConfigManager.getInstance(context) }
    val savedConfig by configManager.config.collectAsState()
    val hasBundledFirebase = remember(configManager) { configManager.hasBundledFirebaseConfig() }
    val hasBuildYouTubeKey = remember {
        BuildConfig.YOUTUBE_API_KEY.isNotBlank() &&
            !BuildConfig.YOUTUBE_API_KEY.startsWith("MY_") &&
            BuildConfig.YOUTUBE_API_KEY != "YOUR_API_KEY"
    }

    var youtubeKey by remember(savedConfig.youtubeApiKey) { mutableStateOf(savedConfig.youtubeApiKey) }
    var showYoutubeKey by remember { mutableStateOf(false) }
    var googleServicesInput by remember(savedConfig.googleServicesJson) { mutableStateOf(savedConfig.googleServicesJson) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedPreview = remember(googleServicesInput, context.packageName) {
        if (googleServicesInput.isBlank()) null
        else RuntimeConfigManager.parseGoogleServicesJson(googleServicesInput, context.packageName)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Could not read selected file.")
        }.onSuccess { text ->
            googleServicesInput = text.trim()
            errorMessage = null
        }.onFailure { err ->
            errorMessage = err.message ?: "Failed to read file."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = CoralPrimary
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "API & Firebase Keys",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Stored privately on this device (excluded from backups).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            // --- YouTube Data API v3 Key ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "YouTube Data API v3 Key",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                StatusPill(
                    text = when {
                        savedConfig.youtubeApiKey.isNotBlank() -> "Saved in app"
                        hasBuildYouTubeKey -> "From build"
                        else -> "Not set"
                    },
                    isActive = savedConfig.youtubeApiKey.isNotBlank() || hasBuildYouTubeKey
                )
            }

            OutlinedTextField(
                value = youtubeKey,
                onValueChange = {
                    youtubeKey = it
                    errorMessage = null
                },
                label = { Text("YOUTUBE_API_KEY") },
                placeholder = { Text("AIza...") },
                singleLine = true,
                visualTransformation = if (showYoutubeKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Row {
                        IconButton(onClick = { showYoutubeKey = !showYoutubeKey }) {
                            Icon(
                                imageVector = if (showYoutubeKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showYoutubeKey) "Hide key" else "Show key"
                            )
                        }
                        if (youtubeKey.isNotEmpty()) {
                            IconButton(onClick = { youtubeKey = "" }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear YouTube key")
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("config_youtube_key_input")
            )

            Text(
                text = "Used immediately for live YouTube trending feeds, search, channels, and playlists.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // --- Firebase google-services.json ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Firebase Config (google-services.json)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                StatusPill(
                    text = when {
                        savedConfig.googleServicesJson.isNotBlank() -> "Custom saved"
                        hasBundledFirebase -> "Bundled"
                        else -> "Not set"
                    },
                    isActive = savedConfig.googleServicesJson.isNotBlank() || hasBundledFirebase
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/json", "text/*", "*/*")) },
                    modifier = Modifier.testTag("config_pick_gs_file")
                ) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick JSON File")
                }
                if (googleServicesInput.isNotEmpty()) {
                    TextButton(onClick = {
                        googleServicesInput = ""
                        errorMessage = null
                    }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            OutlinedTextField(
                value = googleServicesInput,
                onValueChange = {
                    googleServicesInput = it
                    errorMessage = null
                },
                label = { Text("Paste raw JSON or Base64") },
                placeholder = { Text("{\"project_info\": ...} or Base64 string") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("config_google_services_input")
            )

            // Validation preview
            if (parsedPreview != null) {
                parsedPreview.onSuccess { parsed ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (parsed.packageMatchesApp) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Valid Firebase config — Project: ${parsed.projectId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (parsed.packageMatchesApp) {
                                        "Matches app package (${parsed.matchedPackageName})."
                                    } else {
                                        "Using client entry for ${parsed.matchedPackageName} (app is ${context.packageName})."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (parsed.webClientId.isNotBlank()) {
                                    Text(
                                        text = "Google Sign-In Web Client ID detected.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }.onFailure { err ->
                    Text(
                        text = err.message ?: "Invalid google-services.json content.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (hasBundledFirebase && googleServicesInput.isBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Firebase config is already bundled in this build.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val saveRes = configManager.saveConfig(
                            youtubeApiKey = youtubeKey,
                            googleServicesJson = googleServicesInput
                        )
                        saveRes.onSuccess {
                            val fbReady = configManager.ensureFirebaseInitialized()
                            val msg = when {
                                fbReady && youtubeKey.isNotBlank() -> "Keys saved. Firebase and YouTube API are ready."
                                fbReady -> "Configuration saved. Firebase is ready."
                                youtubeKey.isNotBlank() -> "YouTube API key saved and active."
                                else -> "Keys cleared."
                            }
                            onSaved(fbReady, msg)
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Could not save configuration."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("config_save_button")
                ) {
                    Text("Save & Apply")
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, isActive: Boolean) {
    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
