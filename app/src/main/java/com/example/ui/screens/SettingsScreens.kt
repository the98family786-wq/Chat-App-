package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.signOut
import com.example.data.model.ContactEntry
import com.example.data.model.DeviceRegistration
import com.example.data.model.PrivacyLevel
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.ui.components.The98Avatar
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.The98Emerald
import com.example.util.BiometricLockHelper
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    myProfile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    settings: UserSettings,
    blockedUsers: List<ContactEntry>,
    devices: List<DeviceRegistration>,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenQr: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var activeDialog by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            item {
                ListItem(
                    headlineContent = {
                        Text(myProfile?.displayName?.ifBlank { "Set Profile" } ?: "Set Profile", fontWeight = FontWeight.Bold)
                    },
                    supportingContent = {
                        Text("@${myProfile?.username.orEmpty()} • ${myProfile?.the98Id.orEmpty()}\n${myProfile?.about.orEmpty()}")
                    },
                    leadingContent = {
                        The98Avatar(myProfile?.displayName ?: "98", myProfile?.photoUrl, 58.dp, online = true)
                    },
                    trailingContent = {
                        IconButton(onClick = onOpenQr) {
                            Icon(Icons.Filled.QrCode, contentDescription = "My QR Code", tint = The98Emerald)
                        }
                    },
                    modifier = Modifier.clickable(onClick = onEditProfile)
                )
                HorizontalDivider()
            }

            item {
                ListItem(
                    headlineContent = { Text("Privacy & App Lock") },
                    supportingContent = { Text("Last seen, read receipts, PIN & biometric lock") },
                    leadingContent = { Icon(Icons.Filled.Lock, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "PRIVACY" }.testTag("settings_privacy")
                )
                ListItem(
                    headlineContent = { Text("Appearance & Theme") },
                    supportingContent = { Text("Theme: ${settings.themeMode} • Font: ${settings.fontSizeScale}") },
                    leadingContent = { Icon(Icons.Filled.Palette, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "APPEARANCE" }.testTag("settings_appearance")
                )
                ListItem(
                    headlineContent = { Text("Notifications & Tones") },
                    supportingContent = { Text("Messages, groups, calls, previews & vibration") },
                    leadingContent = { Icon(Icons.Filled.Notifications, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "NOTIFICATIONS" }
                )
                ListItem(
                    headlineContent = { Text("Storage, Data Saver & Network") },
                    supportingContent = { Text("Compression: ${settings.mediaCompression} • Custom TURN") },
                    leadingContent = { Icon(Icons.Filled.DataUsage, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "STORAGE" }
                )
                ListItem(
                    headlineContent = { Text("Blocked Contacts (${blockedUsers.size})") },
                    leadingContent = { Icon(Icons.Filled.Block, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "BLOCKED" }
                )
                ListItem(
                    headlineContent = { Text("Linked Devices (${devices.size})") },
                    leadingContent = { Icon(Icons.Filled.Devices, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "DEVICES" }
                )
                ListItem(
                    headlineContent = { Text("Help & Privacy Policy") },
                    supportingContent = { Text("THE98 CHAT v1.0 • Firebase Security & Terms") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Help, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { activeDialog = "HELP" }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Log Out", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable {
                        scope.launch {
                            viewModel.profileRepo.updatePresence(false)
                            signOut(credentialManager, scope, onSignedOut)
                        }
                    }.testTag("settings_logout")
                )
                ListItem(
                    headlineContent = { Text("Delete My Account", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.Filled.DeleteForever, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable { showDeleteConfirm = true }
                )
            }
        }
    }

    when (activeDialog) {
        "PRIVACY" -> PrivacySettingsDialog(
            myProfile = myProfile,
            privateInfo = privateInfo,
            viewModel = viewModel,
            onDismiss = { activeDialog = null }
        )
        "APPEARANCE" -> AppearanceSettingsDialog(
            settings = settings,
            viewModel = viewModel,
            onDismiss = { activeDialog = null }
        )
        "NOTIFICATIONS" -> NotificationSettingsDialog(
            settings = settings,
            viewModel = viewModel,
            onDismiss = { activeDialog = null }
        )
        "STORAGE" -> StorageSettingsDialog(
            settings = settings,
            viewModel = viewModel,
            onDismiss = { activeDialog = null }
        )
        "BLOCKED" -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Blocked Contacts") },
            text = {
                if (blockedUsers.isEmpty()) Text("You have no blocked contacts.")
                else Column {
                    blockedUsers.forEach { b ->
                        ListItem(
                            headlineContent = { Text(b.displayName) },
                            trailingContent = {
                                TextButton(onClick = {
                                    scope.launch { viewModel.profileRepo.unblockUser(b.contactUid) }
                                }) { Text("Unblock", color = The98Emerald) }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("Close") } }
        )
        "DEVICES" -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("Linked Devices") },
            text = {
                if (devices.isEmpty()) Text("Only this active device is registered.")
                else Column {
                    devices.forEach { d ->
                        ListItem(
                            headlineContent = { Text(d.deviceName) },
                            supportingContent = { Text(d.platform) },
                            trailingContent = {
                                TextButton(onClick = {
                                    scope.launch { viewModel.profileRepo.removeDevice(d.id) }
                                }) { Text("Remove", color = MissedCallRed) }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("Close") } }
        )
        "HELP" -> AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text("THE98 CHAT Privacy & Help") },
            text = {
                Text(
                    "THE98 CHAT uses Firebase Authentication (Google Sign-In & Phone OTP), Firestore with strict participant security rules, App Check verification, Firebase AI Logic for message translation, and WebRTC peer-to-peer calling."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("OK") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("This deletes your THE98 CHAT profile, settings, and Firebase account. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            viewModel.profileRepo.deleteAccountData()
                                .onSuccess { signOut(credentialManager, scope, onSignedOut) }
                                .onFailure { viewModel.postStatusMessage(it.localizedMessage ?: "Re-authenticate before deleting account.") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MissedCallRed)
                ) { Text("Delete Account", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PrivacySettingsDialog(
    myProfile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var lastSeen by remember { mutableStateOf(myProfile?.privacyLastSeen ?: "EVERYONE") }
    var photo by remember { mutableStateOf(myProfile?.privacyPhoto ?: "EVERYONE") }
    var receipts by remember { mutableStateOf(myProfile?.readReceiptsEnabled != false) }
    var appLock by remember { mutableStateOf(privateInfo?.appLockEnabled == true) }
    var biometric by remember { mutableStateOf(privateInfo?.biometricEnabled == true) }
    var pinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy & App Lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Last Seen & Online: ${PrivacyLevel.fromRaw(lastSeen).label}")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrivacyLevel.entries.forEach { lvl ->
                        TextButton(onClick = { lastSeen = lvl.name }) {
                            Text(lvl.label, color = if (lastSeen == lvl.name) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Profile Photo: ${PrivacyLevel.fromRaw(photo).label}")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrivacyLevel.entries.forEach { lvl ->
                        TextButton(onClick = { photo = lvl.name }) {
                            Text(lvl.label, color = if (photo == lvl.name) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Read Receipts", modifier = Modifier.weight(1f))
                    Switch(checked = receipts, onCheckedChange = { receipts = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Enable App Lock", modifier = Modifier.weight(1f))
                    Switch(checked = appLock, onCheckedChange = { appLock = it })
                }
                if (appLock) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Biometric Unlock", modifier = Modifier.weight(1f))
                        Switch(checked = biometric, onCheckedChange = { biometric = it })
                    }
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6) pinInput = it },
                        label = { Text("Set/Update 4-6 Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        viewModel.profileRepo.updatePrivacy(
                            lastSeen = lastSeen,
                            photo = photo,
                            about = myProfile?.privacyAbout ?: "EVERYONE",
                            status = myProfile?.privacyStatus ?: "CONTACTS",
                            readReceipts = receipts
                        )
                        val pinHash = if (pinInput.length >= 4) BiometricLockHelper.hashPin(pinInput) else null
                        viewModel.profileRepo.updateAppLock(appLock, biometric, pinHash)
                        viewModel.postStatusMessage("Privacy settings updated")
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AppearanceSettingsDialog(
    settings: UserSettings,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var themeMode by remember { mutableStateOf(settings.themeMode) }
    var fontScale by remember { mutableStateOf(settings.fontSizeScale) }
    var accentHex by remember { mutableStateOf(settings.accentColorHex) }
    var enterIsSend by remember { mutableStateOf(settings.enterIsSend) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance & Chats") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("SYSTEM", "DARK", "LIGHT", "SCHEDULED").forEach { mode ->
                        TextButton(onClick = { themeMode = mode }) {
                            Text(
                                mode.lowercase().replaceFirstChar { it.uppercase() },
                                color = if (themeMode == mode) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text("Font Size", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SMALL", "MEDIUM", "LARGE").forEach { sz ->
                        TextButton(onClick = { fontScale = sz }) {
                            Text(sz, color = if (fontScale == sz) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("#00A884", "#008069", "#0288D1", "#7C4DFF", "#E65100", "#D81B60").forEachIndexed { idx, hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(AccentPresets[idx].second)
                                .clickable { accentHex = hex }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Enter key sends message", modifier = Modifier.weight(1f))
                    Switch(checked = enterIsSend, onCheckedChange = { enterIsSend = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        viewModel.profileRepo.updateSettings(
                            mapOf(
                                "themeMode" to themeMode,
                                "fontSizeScale" to fontScale,
                                "accentColorHex" to accentHex,
                                "enterIsSend" to enterIsSend
                            )
                        )
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) { Text("Apply", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NotificationSettingsDialog(
    settings: UserSettings,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var msgNotif by remember { mutableStateOf(settings.messageNotifications) }
    var grpNotif by remember { mutableStateOf(settings.groupNotifications) }
    var callNotif by remember { mutableStateOf(settings.callNotifications) }
    var previews by remember { mutableStateOf(settings.notificationPreviews) }
    var vibrate by remember { mutableStateOf(settings.vibrationEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Message notifications", modifier = Modifier.weight(1f))
                    Switch(checked = msgNotif, onCheckedChange = { msgNotif = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Group notifications", modifier = Modifier.weight(1f))
                    Switch(checked = grpNotif, onCheckedChange = { grpNotif = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Call notifications", modifier = Modifier.weight(1f))
                    Switch(checked = callNotif, onCheckedChange = { callNotif = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Show message previews", modifier = Modifier.weight(1f))
                    Switch(checked = previews, onCheckedChange = { previews = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Vibration", modifier = Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        viewModel.profileRepo.updateSettings(
                            mapOf(
                                "messageNotifications" to msgNotif,
                                "groupNotifications" to grpNotif,
                                "callNotifications" to callNotif,
                                "notificationPreviews" to previews,
                                "vibrationEnabled" to vibrate
                            )
                        )
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StorageSettingsDialog(
    settings: UserSettings,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var dataSaver by remember { mutableStateOf(settings.dataSaverEnabled) }
    var compression by remember { mutableStateOf(settings.mediaCompression) }
    var turnUrl by remember { mutableStateOf(settings.turnServerUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Storage & Network") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Data saver mode", modifier = Modifier.weight(1f))
                    Switch(checked = dataSaver, onCheckedChange = { dataSaver = it })
                }
                Text("Media upload quality: $compression", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUTO", "HD", "SAVER").forEach { q ->
                        OutlinedButton(onClick = { compression = q }) {
                            Text(q, color = if (compression == q) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedTextField(
                    value = turnUrl,
                    onValueChange = { turnUrl = it },
                    label = { Text("Optional TURN server URL (calls)") },
                    placeholder = { Text("turn:your-turn.example.com:3478") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        viewModel.profileRepo.updateSettings(
                            mapOf(
                                "dataSaverEnabled" to dataSaver,
                                "mediaCompression" to compression,
                                "turnServerUrl" to turnUrl.trim()
                            )
                        )
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
