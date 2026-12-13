package ro.akop.openflow.feature.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ro.akop.openflow.AppContainer
import ro.akop.openflow.core.policy.Placement
import ro.akop.openflow.core.stt.whisper.WhisperTiny
import ro.akop.openflow.data.DictationLanguage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val modelState by viewModel.modelState.collectAsStateWithLifecycle()
    val placement by container.settings.placement.collectAsStateWithLifecycle()
    val postProcessing by container.settings.postProcessing.collectAsStateWithLifecycle()
    val language by container.settings.language.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var notificationsGranted by remember { mutableStateOf(context.hasNotificationPermission()) }
    var notificationDenied by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsGranted = granted
        notificationDenied = !granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsGranted = context.hasNotificationPermission()
    }

    val modelReady = modelState is ModelUiState.Ready

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            SectionTitle("Placement")

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                ),
            ) {
                Column(modifier = Modifier.selectableGroup()) {
                    EngineRow(
                        title = "Automatic",
                        subtitle = if (modelReady) {
                            "Local draft first; cloud refinement when the policy decides it is worth it."
                        } else {
                            "Local draft first; the demo engine stands in until the model is installed."
                        },
                        selected = placement == Placement.AUTOMATIC,
                        enabled = true,
                        onSelect = { container.settings.setPlacement(Placement.AUTOMATIC) },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    )

                    EngineRow(
                        title = "On-device only",
                        subtitle = "Audio never leaves the phone — no recordings are queued.",
                        selected = placement == Placement.LOCAL_ONLY,
                        enabled = true,
                        onSelect = { container.settings.setPlacement(Placement.LOCAL_ONLY) },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    )

                    EngineRow(
                        title = "Cloud only",
                        subtitle = "Skips local inference; needs a connection. Falls back to a local draft while offline.",
                        selected = placement == Placement.CLOUD_ONLY,
                        enabled = true,
                        onSelect = { container.settings.setPlacement(Placement.CLOUD_ONLY) },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            SectionTitle("Model")

            ModelCard(
                state = modelState,
                onDownload = viewModel::downloadModel,
                onRemove = viewModel::removeModel,
            )

            Spacer(Modifier.height(28.dp))

            SectionTitle("Text")

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clean up dictation", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Capitalisation, punctuation, filler words and spoken commands " +
                                "such as “comma” or “new line”.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = postProcessing,
                        onCheckedChange = { container.settings.setPostProcessing(it) },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            SectionTitle("Language")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageChip(
                    label = "Auto",
                    selected = language == DictationLanguage.AUTO,
                    onSelect = { container.settings.setLanguage(DictationLanguage.AUTO) },
                )
                LanguageChip(
                    label = "Română",
                    selected = language == DictationLanguage.ROMANIAN,
                    onSelect = { container.settings.setLanguage(DictationLanguage.ROMANIAN) },
                )
                LanguageChip(
                    label = "English",
                    selected = language == DictationLanguage.ENGLISH,
                    onSelect = { container.settings.setLanguage(DictationLanguage.ENGLISH) },
                )
            }

            Spacer(Modifier.height(28.dp))

            SectionTitle("Automatic mode")

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                ),
            ) {
                Text(
                    text = "Per dictation, the policy weighs network type, battery, charging, " +
                        "thermal state, length and language. The reason is shown on every transcript.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(Modifier.height(28.dp))

                SectionTitle("Notifications")

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Refinement alerts", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (notificationsGranted) {
                                    "On — you'll be told when a cloud refinement lands."
                                } else {
                                    "Off — the queue still runs, silently."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!notificationsGranted) {
                            Spacer(Modifier.width(12.dp))
                            FilledTonalButton(
                                onClick = {
                                    if (notificationDenied) {
                                        context.openNotificationSettings()
                                    } else {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            ) {
                                Text(if (notificationDenied) "Settings" else "Allow")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            SectionTitle("Privacy")

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "Recording happens only while you are dictating. Audio is transcribed " +
                            "on the phone and leaves it only when the placement is Automatic or Cloud " +
                            "only and the policy allows it, only to the server you configured. " +
                            "There is no account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            Text(
                text = "OpenFlow 0.1.0 · demo build",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 32.dp),
            )
        }
    }
}

@Composable
private fun ModelCard(
    state: ModelUiState,
    onDownload: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val model = WhisperTiny.model

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant.copy(alpha = 0.4f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(model.displayName, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when (state) {
                            ModelUiState.Missing -> "Not downloaded · ~${model.approxSizeMb} MB"
                            is ModelUiState.Downloading -> "Downloading…"
                            ModelUiState.Ready -> "Installed · ~${model.approxSizeMb} MB"
                            is ModelUiState.Failed -> state.message
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state is ModelUiState.Failed) colors.error else colors.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.width(12.dp))

                when (state) {
                    ModelUiState.Missing -> FilledTonalButton(onClick = onDownload) {
                        Text("Download")
                    }

                    is ModelUiState.Downloading -> CircularProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp,
                    )

                    ModelUiState.Ready -> TextButton(onClick = onRemove) { Text("Remove") }

                    is ModelUiState.Failed -> FilledTonalButton(onClick = onDownload) {
                        Text("Retry")
                    }
                }
            }

            if (state is ModelUiState.Downloading) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${(state.progress * 100).toInt()}% · one-time download, then offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }

            if (state is ModelUiState.Ready) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Stored in app-private storage. Removing it keeps your transcripts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Until it is installed, dictation uses the demo engine and nothing is uploaded.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun EngineRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun LanguageChip(label: String, selected: Boolean, onSelect: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onSelect,
        label = { Text(label) },
    )
}

private fun Context.hasNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
