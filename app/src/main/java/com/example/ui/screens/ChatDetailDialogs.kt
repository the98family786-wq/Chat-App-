package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.UserProfile
import com.example.ui.components.The98Avatar
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.The98Emerald
import com.google.android.gms.location.LocationServices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentSheet(
    onDismiss: () -> Unit,
    onPickPhotoVideo: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit,
    onOpenLocation: () -> Unit,
    onOpenContactShare: () -> Unit,
    onOpenPoll: () -> Unit,
    onOpenEvent: () -> Unit,
    onOpenSchedule: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                "Share in chat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                AttachmentTile(Icons.Filled.PhotoLibrary, "Gallery", Color(0xFF7C4DFF)) { onDismiss(); onPickPhotoVideo() }
                AttachmentTile(Icons.Filled.CameraAlt, "Camera", Color(0xFFE91E63)) { onDismiss(); onOpenCamera() }
                AttachmentTile(Icons.Filled.AttachFile, "Document", Color(0xFF3F51B5)) { onDismiss(); onPickDocument() }
                AttachmentTile(Icons.Filled.Headphones, "Audio", Color(0xFFFF6D00)) { onDismiss(); onPickAudio() }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                AttachmentTile(Icons.Filled.LocationOn, "Location", Color(0xFF00A884)) { onDismiss(); onOpenLocation() }
                AttachmentTile(Icons.Filled.Contacts, "Contact", Color(0xFF0288D1)) { onDismiss(); onOpenContactShare() }
                AttachmentTile(Icons.Filled.Poll, "Poll", Color(0xFF00897B)) { onDismiss(); onOpenPoll() }
                AttachmentTile(Icons.Filled.Event, "Event", Color(0xFFD81B60)) { onDismiss(); onOpenEvent() }
            }
            Spacer(Modifier.height(14.dp))
            ListItem(
                headlineContent = { Text("Schedule message for later") },
                leadingContent = { Icon(Icons.Filled.Schedule, contentDescription = null, tint = The98Emerald) },
                modifier = Modifier.clickable { onDismiss(); onOpenSchedule() }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    message: ChatMessage,
    currentUserId: String,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onEdit: () -> Unit,
    onTranslate: (String) -> Unit,
    onToggleStar: () -> Unit,
    onTogglePin: () -> Unit,
    onSetReminder: (Int) -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit
) {
    val context = LocalContext.current
    val isMine = message.senderUid == currentUserId
    val isStarred = message.starredByUids.contains(currentUserId)
    val withinDeleteWindow = (System.currentTimeMillis() - (message.createdAt?.toDate()?.time ?: System.currentTimeMillis())) <= 48 * 3600 * 1000L
    var showLanguagePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onReact(emoji); onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Reply") },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, null) },
                modifier = Modifier.clickable { onReply(); onDismiss() }
            )
            ListItem(
                headlineContent = { Text("Forward") },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Forward, null) },
                modifier = Modifier.clickable { onForward(); onDismiss() }
            )
            if (message.text.isNotBlank()) {
                ListItem(
                    headlineContent = { Text("Copy text") },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, null) },
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("THE98 Message", message.text))
                        onDismiss()
                    }
                )
                ListItem(
                    headlineContent = { Text("Translate with AI") },
                    leadingContent = { Icon(Icons.Filled.Translate, null, tint = The98Emerald) },
                    modifier = Modifier.clickable { showLanguagePicker = true }
                )
            }
            if (isMine && message.messageType == "TEXT" && !message.deletedForEveryone) {
                ListItem(
                    headlineContent = { Text("Edit message") },
                    leadingContent = { Icon(Icons.Filled.Edit, null) },
                    modifier = Modifier.clickable { onEdit(); onDismiss() }
                )
            }
            ListItem(
                headlineContent = { Text(if (isStarred) "Unstar message" else "Star message") },
                leadingContent = { Icon(if (isStarred) Icons.Filled.Star else Icons.Filled.StarBorder, null, tint = The98Emerald) },
                modifier = Modifier.clickable { onToggleStar(); onDismiss() }
            )
            ListItem(
                headlineContent = { Text(if (message.pinned) "Unpin from chat" else "Pin message") },
                leadingContent = { Icon(Icons.Filled.PushPin, null) },
                modifier = Modifier.clickable { onTogglePin(); onDismiss() }
            )
            ListItem(
                headlineContent = { Text("Remind me in 15 min") },
                leadingContent = { Icon(Icons.Filled.Alarm, null) },
                modifier = Modifier.clickable { onSetReminder(15); onDismiss() }
            )
            ListItem(
                headlineContent = { Text("Delete for me") },
                leadingContent = { Icon(Icons.Filled.Delete, null) },
                modifier = Modifier.clickable { onDeleteForMe(); onDismiss() }
            )
            if (isMine && !message.deletedForEveryone && withinDeleteWindow) {
                ListItem(
                    headlineContent = { Text("Delete for everyone", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.Filled.DeleteForever, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable { onDeleteForEveryone(); onDismiss() }
                )
            }
        }
    }

    if (showLanguagePicker) {
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text("Translate message to") },
            text = {
                Column {
                    listOf("English", "Hindi", "Urdu", "Spanish", "Arabic", "French").forEach { lang ->
                        ListItem(
                            headlineContent = { Text(lang) },
                            modifier = Modifier.clickable {
                                showLanguagePicker = false
                                onTranslate(lang)
                                onDismiss()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onSendPoll: (String, List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Poll") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Poll question") },
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { idx, opt ->
                    OutlinedTextField(
                        value = opt,
                        onValueChange = { options[idx] = it },
                        label = { Text("Option ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 6) {
                    TextButton(onClick = { options.add("") }) {
                        Text("+ Add option")
                    }
                }
            }
        },
        confirmButton = {
            val validOpts = options.filter { it.isNotBlank() }
            Button(
                onClick = { onSendPoll(question, validOpts); onDismiss() },
                enabled = question.isNotBlank() && validOpts.size >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) {
                Text("Send Poll", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateEventDialog(
    onDismiss: () -> Unit,
    onSendEvent: (String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var hoursFromNow by remember { mutableIntStateOf(24) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Group Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event title") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location or call link") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "In 1h", 24 to "Tomorrow", 72 to "In 3 days").forEach { (h, label) ->
                        TextButton(onClick = { hoursFromNow = h }) {
                            Text(
                                label,
                                color = if (hoursFromNow == h) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (hoursFromNow == h) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSendEvent(title, location, System.currentTimeMillis() + hoursFromNow * 3600_000L)
                    onDismiss()
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) {
                Text("Share Event", color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@SuppressLint("MissingPermission")
@Composable
fun ShareLocationDialog(
    onDismiss: () -> Unit,
    onShareLocation: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    var coords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var statusText by remember { mutableStateOf("Tap below to fetch your live GPS coordinates.") }

    fun fetchLocation() {
        statusText = "Locating device GPS..."
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                coords = loc.latitude to loc.longitude
                statusText = "Lat: %.5f, Lng: %.5f".format(loc.latitude, loc.longitude)
            } else {
                statusText = "GPS fix unavailable yet. Try moving near a window or enabling location."
            }
        }.addOnFailureListener {
            statusText = it.localizedMessage ?: "Location fetch failed"
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchLocation() else statusText = "Location permission denied."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Live Location") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(statusText, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) fetchLocation() else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
                ) {
                    Text("Get GPS Coordinates", color = Color.White)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    coords?.let { onShareLocation(it.first, it.second) }
                    onDismiss()
                },
                enabled = coords != null,
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) {
                Text("Send Location", color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ShareContactDialog(
    contacts: List<ContactEntry>,
    onDismiss: () -> Unit,
    onSelectContact: (ContactEntry) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Contact Card") },
        text = {
            if (contacts.isEmpty()) {
                Text("No saved contacts yet.")
            } else {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(contacts, key = { it.contactUid }) { c ->
                        ListItem(
                            headlineContent = { Text(c.displayName) },
                            supportingContent = { Text("@${c.username} • ${c.the98Id}") },
                            leadingContent = { The98Avatar(c.displayName, c.photoUrl, 38.dp) },
                            modifier = Modifier.clickable { onSelectContact(c); onDismiss() }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ForwardMessageDialog(
    chats: List<ChatThread>,
    peerProfiles: Map<String, UserProfile>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSelectChat: (ChatThread) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Forward message to") },
        text = {
            LazyColumn(modifier = Modifier.height(280.dp)) {
                items(chats, key = { it.id }) { chat ->
                    val peer = chat.memberUids.firstOrNull { it != currentUserId }?.let { peerProfiles[it] }
                    val name = if (chat.chatType == "DIRECT") peer?.displayName ?: "THE98 User" else chat.title
                    ListItem(
                        headlineContent = { Text(name) },
                        leadingContent = {
                            The98Avatar(
                                name = name,
                                photoUrl = if (chat.chatType == "DIRECT") peer?.photoUrl else chat.photoUrl,
                                size = 38.dp,
                                isGroup = chat.chatType != "DIRECT"
                            )
                        },
                        modifier = Modifier.clickable { onSelectChat(chat); onDismiss() }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ScheduleMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSchedule: (String, Int) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var delayMin by remember { mutableIntStateOf(5) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Message") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Message text") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1m", 5 to "5m", 30 to "30m", 60 to "1h").forEach { (m, label) ->
                        TextButton(onClick = { delayMin = m }) {
                            Text(
                                label,
                                color = if (delayMin == m) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (delayMin == m) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSchedule(text, delayMin); onDismiss() },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) {
                Text("Schedule", color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WallpaperAndThemeDialog(
    currentWallpaper: String,
    currentAccentHex: String,
    onDismiss: () -> Unit,
    onApply: (wallpaperId: String, accentHex: String) -> Unit
) {
    var selectedWallpaper by remember { mutableStateOf(currentWallpaper) }
    var selectedHex by remember { mutableStateOf(currentAccentHex) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wallpaper & Chat Theme") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Chat Wallpaper", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to "Default", "doodle_dark" to "Artwork", "midnight" to "Midnight").forEach { (id, lbl) ->
                        TextButton(onClick = { selectedWallpaper = id }) {
                            Text(
                                lbl,
                                color = if (selectedWallpaper == id) The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selectedWallpaper == id) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                Text("Bubble Accent", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentPresets.forEach { (_, color) ->
                        val hex = "#%06X".format(0xFFFFFF and color.hashCode())
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable {
                                    selectedHex = when (color) {
                                        AccentPresets[0].second -> "#00A884"
                                        AccentPresets[1].second -> "#008069"
                                        AccentPresets[2].second -> "#0288D1"
                                        AccentPresets[3].second -> "#7C4DFF"
                                        AccentPresets[4].second -> "#E65100"
                                        else -> "#D81B60"
                                    }
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedWallpaper, selectedHex); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
            ) {
                Text("Apply", color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun DisappearingTimerDialog(
    currentSeconds: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val options = listOf(
        0L to "Off",
        86400L to "24 hours",
        604800L to "7 days",
        7776000L to "90 days"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disappearing messages") },
        text = {
            Column {
                options.forEach { (sec, label) ->
                    ListItem(
                        headlineContent = {
                            Text(
                                label,
                                color = if (currentSeconds == sec) The98Emerald else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (currentSeconds == sec) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.clickable { onSelect(sec); onDismiss() }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun FullscreenMediaViewerDialog(
    mediaUrl: String,
    isVideo: Boolean,
    title: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (isVideo) {
                val exoPlayer = remember(mediaUrl) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.parse(mediaUrl)))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(Unit) {
                    onDispose { exoPlayer.release() }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = mediaUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close viewer", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
