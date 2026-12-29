package com.vijay.aiphone

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.theme.VijayAiPhoneTheme
import com.vijay.aiphone.core.theme.VijayColors
import com.vijay.aiphone.creatorassistant.ComingSoonCreatorAssistant
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AssistantPhase
import com.vijay.aiphone.domain.model.MemoryEntry
import com.vijay.aiphone.settings.VijaySettingsCatalog
import com.vijay.aiphone.ui.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.text.DateFormat
import java.util.Date

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VijayAiPhoneTheme {
                VijayAppShell()
            }
        }
    }
}

@Composable
fun VijayAppShell(viewModel: MainViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val auditEvents by viewModel.auditEvents.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val overlayRunning by viewModel.overlayRunning.collectAsStateWithLifecycle()
    val screenVisionCapturing by viewModel.screenVisionCapturing.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) viewModel.startVoiceListening()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = VijayColors.NavyBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VijayColors.NavySurface)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "VIJAY AI PHONE",
                        style = MaterialTheme.typography.titleMedium,
                        color = VijayColors.TextPrimary,
                    )
                    Text(
                        text = "Your Voice. Your Phone. Your Control.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VijayColors.ElectricBlueSoft,
                    )
                }
                Button(
                    onClick = viewModel::triggerStopAll,
                    colors = ButtonDefaults.buttonColors(containerColor = VijayColors.Danger),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("STOP ALL", style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = VijayColors.NavySurface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "Assistant") },
                    label = { Text("Home") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        viewModel.refreshPermissions()
                        selectedTab = 1
                    },
                    icon = { Icon(Icons.Default.Security, contentDescription = "Permissions") },
                    label = { Text("Security") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.History, contentDescription = "History") },
                    label = { Text("History") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (selectedTab) {
                0 -> HomeAssistantScreen(
                    uiState = uiState,
                    language = prefs.language,
                    overlayRunning = overlayRunning,
                    screenVisionCapturing = screenVisionCapturing,
                    onVoiceClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onCancelClick = viewModel::cancelActiveOperation,
                    onInputChange = viewModel::onInputChanged,
                    onSendClick = { viewModel.submitCommand() },
                    onQuickAction = { viewModel.submitCommand(it) },
                    onToggleOverlay = viewModel::toggleFloatingOverlay,
                )
                1 -> SecurityPermissionsScreen(
                    permissions = uiState.permissionStatuses,
                    onOpenAppSettings = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    },
                    onOpenOverlaySettings = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                2 -> AuditHistoryScreen(
                    events = auditEvents,
                    onClearAll = viewModel::clearAuditLogs,
                )
                3 -> SettingsPrivacyScreen(
                    selectedLanguage = prefs.language,
                    voiceOutput = prefs.voiceOutputEnabled,
                    memoryOptIn = prefs.memoryOptInEnabled,
                    retentionDays = prefs.memoryRetentionDays,
                    memories = memories,
                    overlayRunning = overlayRunning,
                    onToggleOverlay = viewModel::toggleFloatingOverlay,
                    onLanguageSelect = viewModel::setLanguage,
                    onVoiceOutputChange = viewModel::setVoiceOutput,
                    onMemoryOptInChange = viewModel::setMemoryOptIn,
                    onRetentionChange = viewModel::setRetentionDays,
                    onSaveMemory = viewModel::saveMemory,
                    onEditMemory = viewModel::editMemory,
                    onDeleteMemory = viewModel::deleteMemory,
                    onClearMemories = viewModel::clearAllMemories,
                )
            }
        }
    }

    // Explicit WhatsApp contact disambiguation dialog (never picks first match silently)
    uiState.pendingContactSelection?.let { selection ->
        AlertDialog(
            onDismissRequest = viewModel::dismissContactSelection,
            containerColor = VijayColors.NavySurfaceElevated,
            title = {
                Text("Select WhatsApp Contact", color = VijayColors.TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Multiple contacts matched '${selection.plan.parameters["recipient"].orEmpty()}'. Choose the exact number before confirmation:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VijayColors.TextSecondary,
                    )
                    selection.matches.forEach { match ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectWhatsAppContact(match) },
                            colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(match.displayName, color = VijayColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(match.phoneNumber, color = VijayColors.ElectricBlueSoft, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::dismissContactSelection) {
                    Text("Cancel")
                }
            },
        )
    }

    // Mandatory L2/L3 confirmation dialog
    uiState.pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingConfirmation,
            containerColor = VijayColors.NavySurfaceElevated,
            title = {
                Text(
                    "Confirm ${pending.plan.riskLevel.code} Action",
                    color = VijayColors.TextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pending.warningReason, color = VijayColors.Warning)
                    Text(
                        "Action: ${pending.plan.action.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VijayColors.ElectricBlueSoft,
                    )
                    if (pending.plan.action == ActionType.WHATSAPP_DRAFT_AND_HANDOFF) {
                        val recipient = pending.plan.parameters["recipient"].orEmpty()
                        val phone = pending.plan.parameters["phone"]?.takeIf { it.isNotBlank() }
                        val message = pending.plan.parameters["message"].orEmpty()
                        Card(
                            colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Recipient: $recipient", color = VijayColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (phone != null) "Phone: $phone" else "Phone: Not selected (opens WhatsApp share picker)",
                                    color = if (phone != null) VijayColors.ElectricBlueSoft else VijayColors.Warning,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text("Message: $message", color = VijayColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        Text(pending.plan.userFacingMessage, color = VijayColors.TextPrimary)
                        if (pending.plan.parameters.isNotEmpty()) {
                            Text(
                                pending.plan.parameters.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = VijayColors.TextSecondary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmPendingAction) {
                    Text("Confirm & Run")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingConfirmation) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun HomeAssistantScreen(
    uiState: com.vijay.aiphone.ui.AssistantUiState,
    language: AppLanguage,
    overlayRunning: Boolean,
    screenVisionCapturing: Boolean,
    onVoiceClick: () -> Unit,
    onCancelClick: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onQuickAction: (String) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
) {
    val orbAccent by animateColorAsState(
        targetValue = when (uiState.phase) {
            AssistantPhase.LISTENING -> VijayColors.CyanGlow
            AssistantPhase.THINKING -> VijayColors.VioletAccent
            AssistantPhase.CONFIRMING -> VijayColors.Warning
            AssistantPhase.EXECUTING -> VijayColors.ElectricBlue
            AssistantPhase.SUCCESS -> VijayColors.Success
            AssistantPhase.FAILURE -> VijayColors.Danger
            AssistantPhase.OFFLINE_FALLBACK -> VijayColors.Info
            else -> VijayColors.ElectricBlue
        },
        label = "orbAccent",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        // Interactive Voice Orb
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(orbAccent.copy(alpha = 0.55f), VijayColors.NavySurfaceElevated),
                    ),
                )
                .border(2.dp, orbAccent, CircleShape)
                .clickable {
                    if (uiState.phase == AssistantPhase.LISTENING || uiState.phase == AssistantPhase.THINKING) {
                        onCancelClick()
                    } else {
                        onVoiceClick()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (uiState.phase == AssistantPhase.LISTENING) Icons.Default.Close else Icons.Default.Mic,
                    contentDescription = "Push to talk",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (uiState.phase == AssistantPhase.LISTENING) "सुन रहा हूँ..." else "Tap to Speak",
                    style = MaterialTheme.typography.labelMedium,
                    color = VijayColors.TextPrimary,
                )
            }
        }

        // Honest State Label
        Text(
            text = "${uiState.phase.name} • ${language.nativeLabel}",
            style = MaterialTheme.typography.labelMedium,
            color = orbAccent,
        )

        // Response Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = uiState.lastReply,
                    style = MaterialTheme.typography.bodyLarge,
                    color = VijayColors.TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Source: ${uiState.lastProviderSource}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VijayColors.TextMuted,
                )
            }
        }

        // Working V1 Quick Actions
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                OutlinedButton(onClick = { onQuickAction("battery status") }) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Battery / बैटरी")
                }
            }
            item {
                OutlinedButton(onClick = { onQuickAction("wifi settings") }) {
                    Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Wi-Fi Panel")
                }
            }
            item {
                OutlinedButton(onClick = { onQuickAction("lock screen") }) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lock Screen")
                }
            }
            item {
                OutlinedButton(onClick = { onQuickAction("device info") }) {
                    Text("Device Info")
                }
            }
            item {
                OutlinedButton(onClick = { onToggleOverlay(!overlayRunning) }) {
                    Text(if (overlayRunning) "Stop Bubble" else "Start Bubble")
                }
            }
        }

        // Honest live status strip for Floating Assistant & Screen Vision
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(10.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Floating Bubble", style = MaterialTheme.typography.labelMedium, color = VijayColors.TextSecondary)
                    Text(
                        text = if (overlayRunning) "Active" else "Off",
                        color = if (overlayRunning) VijayColors.Success else VijayColors.TextMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(10.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Screen Vision", style = MaterialTheme.typography.labelMedium, color = VijayColors.TextSecondary)
                    Text(
                        text = if (screenVisionCapturing) "Active" else "Coming Soon",
                        color = if (screenVisionCapturing) VijayColors.Warning else VijayColors.ElectricBlueSoft,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Text Command Input Fallback
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = onInputChange,
                placeholder = { Text("Ask in Hindi, Hinglish, or English...") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            IconButton(
                onClick = onSendClick,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VijayColors.ElectricBlue),
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send command", tint = Color.White)
            }
        }
    }
}

@Composable
private fun SecurityPermissionsScreen(
    permissions: List<com.vijay.aiphone.domain.model.PermissionStatus>,
    onOpenAppSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestNotifications: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Permission Dashboard", style = MaterialTheme.typography.headlineMedium, color = VijayColors.TextPrimary)
            Text(
                "Least privilege enforced. Grant only what you want to use.",
                style = MaterialTheme.typography.bodyMedium,
                color = VijayColors.TextSecondary,
            )
        }
        items(permissions) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = VijayColors.TextPrimary)
                        Text(
                            text = if (item.granted) "Granted" else "Not Granted",
                            color = if (item.granted) VijayColors.Success else VijayColors.Warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(item.rationale, style = MaterialTheme.typography.bodyMedium, color = VijayColors.TextSecondary)
                    Text("Module: ${item.requiredFor}", style = MaterialTheme.typography.labelMedium, color = VijayColors.TextMuted)
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Button(onClick = onOpenAppSettings) { Text("App Settings") } }
                item { OutlinedButton(onClick = onOpenOverlaySettings) { Text("Overlay Access") } }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item { OutlinedButton(onClick = onRequestNotifications) { Text("Notifications") } }
                }
            }
        }
    }
}

@Composable
private fun AuditHistoryScreen(
    events: List<com.vijay.aiphone.domain.model.AuditEvent>,
    onClearAll: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Action Audit Log", style = MaterialTheme.typography.headlineMedium, color = VijayColors.TextPrimary)
                IconButton(onClick = onClearAll) {
                    Icon(Icons.Default.Delete, contentDescription = "Clear audit logs", tint = VijayColors.TextSecondary)
                }
            }
        }
        if (events.isEmpty()) {
            item {
                Text(
                    "No actions logged yet. Every validated action, rejection, confirmation, and result is recorded locally.",
                    color = VijayColors.TextSecondary,
                )
            }
        } else {
            items(events) { ev ->
                val formattedTime = remember(ev.timestampMs) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ev.timestampMs))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${ev.action.name} • ${ev.riskLevel.code} • ${ev.status.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VijayColors.ElectricBlueSoft,
                        )
                        Text(
                            "Input: ${ev.rawInputSummary}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VijayColors.TextSecondary,
                        )
                        Text(ev.detail, style = MaterialTheme.typography.bodyMedium, color = VijayColors.TextPrimary)
                        Text(
                            "$formattedTime • Provider: ${ev.providerSource}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VijayColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPrivacyScreen(
    selectedLanguage: AppLanguage,
    voiceOutput: Boolean,
    memoryOptIn: Boolean,
    retentionDays: Int,
    memories: List<MemoryEntry>,
    overlayRunning: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onLanguageSelect: (AppLanguage) -> Unit,
    onVoiceOutputChange: (Boolean) -> Unit,
    onMemoryOptInChange: (Boolean) -> Unit,
    onRetentionChange: (Int) -> Unit,
    onSaveMemory: (category: String, key: String, value: String) -> Unit,
    onEditMemory: (MemoryEntry, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearMemories: () -> Unit,
) {
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var editedValue by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Settings & Privacy", style = MaterialTheme.typography.headlineMedium, color = VijayColors.TextPrimary)
        }
        item {
            Text("Language / भाषा", style = MaterialTheme.typography.titleMedium, color = VijayColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    if (lang == selectedLanguage) {
                        Button(onClick = { onLanguageSelect(lang) }) { Text(lang.nativeLabel) }
                    } else {
                        OutlinedButton(onClick = { onLanguageSelect(lang) }) { Text(lang.nativeLabel) }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Voice Output (TTS)", color = VijayColors.TextPrimary)
                Switch(checked = voiceOutput, onCheckedChange = onVoiceOutputChange)
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Floating Assistant Bubble", color = VijayColors.TextPrimary)
                    Text(
                        if (overlayRunning) "Running (tap toggle to stop)" else "Stopped (requires Overlay permission)",
                        style = MaterialTheme.typography.labelMedium,
                        color = VijayColors.TextSecondary,
                    )
                }
                Switch(checked = overlayRunning, onCheckedChange = onToggleOverlay)
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Opt-in Local Memory (${memories.size} active)", color = VijayColors.TextPrimary)
                    Text(
                        "Off by default. Sensitive OTP/MPIN/PIN/PAN/ID patterns are blocked.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VijayColors.TextSecondary,
                    )
                }
                Switch(checked = memoryOptIn, onCheckedChange = onMemoryOptInChange)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VijaySettingsCatalog.retentionDayOptions.forEach { days ->
                    if (days == retentionDays) {
                        Button(onClick = { onRetentionChange(days) }) { Text("${days}d") }
                    } else {
                        OutlinedButton(onClick = { onRetentionChange(days) }) { Text("${days}d") }
                    }
                }
                TextButton(onClick = onClearMemories) { Text("Clear Memory") }
            }
        }
        if (memoryOptIn) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Preference Memory", style = MaterialTheme.typography.titleMedium, color = VijayColors.TextPrimary)
                        OutlinedTextField(
                            value = newKey,
                            onValueChange = { newKey = it },
                            label = { Text("Key (e.g. preferred_language)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = newValue,
                            onValueChange = { newValue = it },
                            label = { Text("Value") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Button(
                            onClick = {
                                if (newKey.isNotBlank() && newValue.isNotBlank()) {
                                    onSaveMemory("preference", newKey.trim(), newValue.trim())
                                    newKey = ""
                                    newValue = ""
                                }
                            },
                        ) { Text("Save Memory") }
                    }
                }
            }
        }
        items(memories, key = { it.id }) { entry ->
            Card(
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${entry.category} • ${entry.key}", style = MaterialTheme.typography.labelMedium, color = VijayColors.ElectricBlueSoft)
                    Text(entry.value, style = MaterialTheme.typography.bodyMedium, color = VijayColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                editingEntry = entry
                                editedValue = entry.value
                            },
                        ) { Text("Edit") }
                        TextButton(onClick = { onDeleteMemory(entry.id) }) { Text("Delete") }
                    }
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Screen Vision — Coming Soon", style = MaterialTheme.typography.titleMedium, color = VijayColors.ElectricBlueSoft)
                    Text(
                        "Full MediaProjection capture and on-screen OCR analysis are disabled in V1.0 for safety until complete end-to-end consent and frame-processing safeguards are verified on device.",
                        color = VijayColors.TextSecondary,
                    )
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Creator Assistant", style = MaterialTheme.typography.titleMedium, color = VijayColors.VioletAccent)
                    Text(ComingSoonCreatorAssistant.roadmapSummary, color = VijayColors.TextSecondary)
                }
            }
        }
        item {
            Text("Known Android Limitations", style = MaterialTheme.typography.titleMedium, color = VijayColors.TextPrimary)
        }
        items(VijaySettingsCatalog.knownLimitations) { lim ->
            Card(
                colors = CardDefaults.cardColors(containerColor = VijayColors.NavySurface),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${lim.title} — ${lim.status}", style = MaterialTheme.typography.labelMedium, color = VijayColors.Warning)
                    Text(lim.explanation, style = MaterialTheme.typography.bodyMedium, color = VijayColors.TextSecondary)
                }
            }
        }
    }

    editingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { editingEntry = null },
            containerColor = VijayColors.NavySurfaceElevated,
            title = { Text("Edit '${entry.key}'", color = VijayColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = editedValue,
                    onValueChange = { editedValue = it },
                    label = { Text("Value") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editedValue.isNotBlank()) {
                            onEditMemory(entry, editedValue.trim())
                        }
                        editingEntry = null
                    },
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) { Text("Cancel") }
            },
        )
    }
}
