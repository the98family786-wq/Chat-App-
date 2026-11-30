package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.example.data.model.ContactEntry
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.media.VoiceRecorderPlayer
import com.example.ui.components.DeliveryTickIcon
import com.example.ui.components.The98Avatar
import com.example.ui.components.formatChatTimestamp
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalChatThemeExtras
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.The98Emerald
import com.example.ui.theme.parseHexColorOrDefault
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatThread?,
    prefs: ChatUserPrefs?,
    myProfile: UserProfile?,
    peerProfile: UserProfile?,
    allChats: List<ChatThread>,
    contacts: List<ContactEntry>,
    peerProfiles: Map<String, UserProfile>,
    mainViewModel: MainViewModel,
    chatViewModel: ChatViewModel,
    enterIsSend: Boolean,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onStartCall: (calleeUid: String, name: String, photo: String, type: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = LocalChatThemeExtras.current

    val messagesState by chatViewModel.messagesState.collectAsState()
    val replyingTo by chatViewModel.replyingTo.collectAsState()
    val editingMessage by chatViewModel.editingMessage.collectAsState()
    val uploadState by chatViewModel.uploadState.collectAsState()
    val smartReplies by chatViewModel.smartReplies.collectAsState()
    val translatingId by chatViewModel.translatingMessageId.collectAsState()
    val actionError by chatViewModel.actionError.collectAsState()

    val voicePlayer = remember { VoiceRecorderPlayer(context) }
    val recordingState by voicePlayer.recordingState.collectAsState()
    val playbackState by voicePlayer.playbackState.collectAsState()

    DisposableEffect(Unit) {
        onDispose { voicePlayer.releaseAll() }
    }

    var inputText by remember(chat?.id) { mutableStateOf(prefs?.draftText.orEmpty()) }
    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var activeMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var mediaViewer by remember { mutableStateOf<Triple<String, Boolean, String>?>(null) }

    var showPollDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }

    LaunchedEffect(editingMessage) {
        if (editingMessage != null) inputText = editingMessage!!.text
    }

    LaunchedEffect(actionError) {
        actionError?.let {
            snackbarHostState.showSnackbar(it)
            chatViewModel.clearError()
        }
    }

    // Save draft + typing heartbeat
    LaunchedEffect(inputText, chat?.id) {
        val currentChat = chat ?: return@LaunchedEffect
        if (inputText.isNotBlank()) {
            mainViewModel.chatRepo.setTyping(currentChat, true)
            delay(1800L)
            mainViewModel.chatRepo.updateChatPrefs(currentChat.id, mapOf("draftText" to inputText))
        } else {
            mainViewModel.chatRepo.setTyping(currentChat, false)
        }
    }

    val isGroup = chat?.chatType != "DIRECT"
    val title = if (isGroup) chat?.title?.ifBlank { "Group Chat" } ?: "Chat"
    else peerProfile?.displayName?.ifBlank { "THE98 User" } ?: "THE98 User"
    val myName = myProfile?.displayName?.ifBlank { "Me" } ?: "Me"
    val disappearingSec = prefs?.disappearingSeconds ?: 0L

    // Media & camera launchers
    val photoVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val c = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val isVid = mime.startsWith("video/")
            chatViewModel.uploadAndSendMedia(
                chat = c,
                senderName = myName,
                messageType = if (isVid) "VIDEO" else "IMAGE",
                uri = uri,
                file = null,
                fileName = if (isVid) "video_${System.currentTimeMillis()}.mp4" else "photo_${System.currentTimeMillis()}.jpg",
                disappearingSeconds = disappearingSec
            )
        }
    }

    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val c = chat ?: return@rememberLauncherForActivityResult
        val u = cameraTempUri
        if (success && u != null) {
            chatViewModel.uploadAndSendMedia(
                chat = c,
                senderName = myName,
                messageType = "IMAGE",
                uri = u,
                file = null,
                fileName = "cam_${System.currentTimeMillis()}.jpg",
                disappearingSeconds = disappearingSec
            )
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraTempUri = uri
            cameraCaptureLauncher.launch(uri)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val c = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            chatViewModel.uploadAndSendMedia(
                chat = c,
                senderName = myName,
                messageType = "DOCUMENT",
                uri = uri,
                file = null,
                fileName = uri.lastPathSegment ?: "document.pdf",
                disappearingSeconds = disappearingSec
            )
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val c = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            chatViewModel.uploadAndSendMedia(
                chat = c,
                senderName = myName,
                messageType = "AUDIO",
                uri = uri,
                file = null,
                fileName = uri.lastPathSegment ?: "audio.mp3",
                disappearingSeconds = disappearingSec
            )
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voicePlayer.startRecording(scope)
    }

    val listState = rememberLazyListState()
    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val clearedMs = prefs?.clearedAtMs ?: 0L
    val nowMs = System.currentTimeMillis()
    val filteredMessages = remember(rawMessages, searchQuery, clearedMs) {
        rawMessages.filter { m ->
            val afterClear = (m.createdAt?.toDate()?.time ?: nowMs) >= clearedMs
            val notExpired = m.expiresAtMs == 0L || m.expiresAtMs > nowMs
            val queryOk = searchQuery.isBlank() || m.text.contains(searchQuery, ignoreCase = true)
            afterClear && notExpired && queryOk
        }
    }

    LaunchedEffect(chat?.id, filteredMessages.size) {
        val c = chat ?: return@LaunchedEffect
        if (filteredMessages.isNotEmpty()) {
            chatViewModel.markVisibleRead(c, filteredMessages, myProfile?.readReceiptsEnabled != false)
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    val outgoingBubbleColor = if (prefs?.accentHex != null && prefs.accentHex != "#00A884") {
        parseHexColorOrDefault(prefs.accentHex, extras.outgoingBubble).copy(alpha = 0.35f)
    } else extras.outgoingBubble

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenInfo)
                        ) {
                            The98Avatar(
                                name = title,
                                photoUrl = if (isGroup) chat?.photoUrl else peerProfile?.photoUrl,
                                size = 40.dp,
                                online = !isGroup && peerProfile?.online == true,
                                isGroup = isGroup
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = when {
                                    chat?.typingUids?.any { it != chatViewModel.currentUserId } == true -> "typing..."
                                    isGroup -> "${chat?.memberUids?.size ?: 1} participants"
                                    peerProfile?.online == true -> "online"
                                    peerProfile?.lastSeen != null -> "last seen ${formatChatTimestamp(peerProfile.lastSeen)}"
                                    else -> "tap for info"
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sub == "typing..." || sub == "online") The98Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isGroup && peerProfile != null) {
                            IconButton(
                                onClick = {
                                    onStartCall(peerProfile.userId, title, peerProfile.photoUrl, "VIDEO")
                                },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = "Video call")
                            }
                            IconButton(
                                onClick = {
                                    onStartCall(peerProfile.userId, title, peerProfile.photoUrl, "AUDIO")
                                },
                                modifier = Modifier.testTag("chat_audio_call_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Voice call")
                            }
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("View info") },
                                    onClick = { showMenu = false; onOpenInfo() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Media, docs & links") },
                                    onClick = { showMenu = false; onOpenMediaGallery() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Search messages") },
                                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                                    onClick = { showMenu = false; searchMode = !searchMode }
                                )
                                DropdownMenuItem(
                                    text = { Text("Wallpaper & theme") },
                                    onClick = { showMenu = false; showWallpaperDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Disappearing messages") },
                                    leadingIcon = { Icon(Icons.Filled.Timer, null) },
                                    onClick = { showMenu = false; showDisappearingDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("AI Quick Replies") },
                                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = The98Emerald) },
                                    onClick = {
                                        showMenu = false
                                        chatViewModel.refreshSmartReplies(filteredMessages)
                                    }
                                )
                            }
                        }
                    }
                )
                AnimatedVisibility(visible = searchMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search in conversation...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { searchMode = false; searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close search")
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Upload progress banner
                uploadState?.let { up ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = up.error ?: "Uploading ${up.fileName} (${(up.progress * 100).toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (up.error != null) MissedCallRed else MaterialTheme.colorScheme.onSurface
                                )
                                if (up.error == null) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(progress = { up.progress }, color = The98Emerald, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            if (up.error != null && chat != null) {
                                TextButton(onClick = { chatViewModel.retryLastUpload(chat, myName, disappearingSec) }) {
                                    Text("Retry", color = The98Emerald)
                                }
                                IconButton(onClick = { chatViewModel.clearUpload() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                                }
                            }
                        }
                    }
                }

                // AI Smart Replies Row
                AnimatedVisibility(visible = smartReplies.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        smartReplies.forEach { suggestion ->
                            AssistChip(
                                onClick = {
                                    chat?.let { chatViewModel.sendTextOrSaveEdit(it, myName, suggestion, disappearingSec) }
                                },
                                label = { Text(suggestion, maxLines = 1) }
                            )
                        }
                    }
                }

                // Reply / Edit preview banner
                val bannerTitle = when {
                    editingMessage != null -> "Editing message"
                    replyingTo != null -> "Replying to ${replyingTo!!.senderName}"
                    else -> null
                }
                val bannerBody = editingMessage?.text ?: replyingTo?.let { it.text.ifBlank { "[${it.messageType}]" } }
                if (bannerTitle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(3.dp).height(34.dp).background(The98Emerald))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bannerTitle, style = MaterialTheme.typography.labelSmall, color = The98Emerald)
                            Text(bannerBody.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { chatViewModel.setReplyTo(null); chatViewModel.setEditing(null) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply or edit")
                        }
                    }
                }

                // Announcements-only restriction check
                val canPost = !(chat?.announcementsOnly == true && !chat.adminUids.contains(chatViewModel.currentUserId))
                if (!canPost) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Only admins can send messages in this announcement group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (recordingState.isRecording) {
                    // Live Voice Recorder Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { voicePlayer.cancelRecording() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Discard voice note", tint = MissedCallRed)
                        }
                        Text(
                            text = formatDurationMs(recordingState.durationMs),
                            style = MaterialTheme.typography.titleMedium,
                            color = MissedCallRed
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier.weight(1f).height(26.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            recordingState.amplitudes.takeLast(24).forEach { amp ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((amp * 24).dp.coerceAtLeast(4.dp))
                                        .clip(CircleShape)
                                        .background(The98Emerald)
                                )
                            }
                        }
                        IconButton(onClick = {
                            if (recordingState.isPaused) voicePlayer.resumeRecording() else voicePlayer.pauseRecording()
                        }) {
                            Icon(
                                if (recordingState.isPaused) Icons.Filled.Mic else Icons.Filled.Pause,
                                contentDescription = if (recordingState.isPaused) "Resume" else "Pause"
                            )
                        }
                        IconButton(
                            onClick = {
                                val res = voicePlayer.finishRecording()
                                val c = chat ?: return@IconButton
                                if (res != null) {
                                    chatViewModel.uploadAndSendMedia(
                                        chat = c,
                                        senderName = myName,
                                        messageType = "VOICE",
                                        uri = null,
                                        file = res.first,
                                        fileName = res.first.name,
                                        durationMs = res.second,
                                        disappearingSeconds = disappearingSec
                                    )
                                }
                            },
                            modifier = Modifier.clip(CircleShape).background(The98Emerald)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice note", tint = Color.White)
                        }
                    }
                } else {
                    // Normal Message Composer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Message") },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = if (enterIsSend) ImeAction.Send else ImeAction.Default),
                            keyboardActions = KeyboardActions(onSend = {
                                val c = chat ?: return@KeyboardActions
                                chatViewModel.sendTextOrSaveEdit(c, myName, inputText, disappearingSec)
                                inputText = ""
                            }),
                            trailingIcon = {
                                Row {
                                    IconButton(
                                        onClick = { showAttachSheet = true },
                                        modifier = Modifier.testTag("chat_attach_button")
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach")
                                    }
                                    IconButton(onClick = {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val f = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                                            val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                            cameraTempUri = u
                                            cameraCaptureLauncher.launch(u)
                                        } else {
                                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = "Camera")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("chat_message_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        val hasText = inputText.isNotBlank()
                        IconButton(
                            onClick = {
                                val c = chat ?: return@IconButton
                                if (hasText) {
                                    chatViewModel.sendTextOrSaveEdit(c, myName, inputText, disappearingSec)
                                    inputText = ""
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) voicePlayer.startRecording(scope)
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(The98Emerald)
                                .testTag("chat_send_or_mic_button")
                        ) {
                            Icon(
                                imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                                contentDescription = if (hasText) "Send message" else "Record voice note",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Wallpaper Layer
            when (prefs?.wallpaperId) {
                "doodle_dark" -> Image(
                    painter = painterResource(R.drawable.img_chat_wallpaper_dark),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (extras.isDark) 0.42f else 0.14f,
                    modifier = Modifier.fillMaxSize()
                )
                "midnight" -> Box(modifier = Modifier.fillMaxSize().background(Color(0xFF060B0E)))
                else -> Box(modifier = Modifier.fillMaxSize().background(extras.chatCanvas))
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned Message Banner
                val pinnedMsg = filteredMessages.lastOrNull { it.pinned }
                if (pinnedMsg != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = The98Emerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = pinnedMsg.text.ifBlank { "[${pinnedMsg.messageType}]" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                when (messagesState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = The98Emerald)
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text((messagesState as UiState.Error).message, color = MissedCallRed)
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredMessages, key = { it.id }) { msg ->
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = msg.senderUid == chatViewModel.currentUserId,
                                    isGroup = isGroup,
                                    outgoingColor = outgoingBubbleColor,
                                    incomingColor = extras.incomingBubble,
                                    playbackState = playbackState,
                                    isTranslating = translatingId == msg.id,
                                    onLongPress = { activeMessageForMenu = msg },
                                    onOpenMedia = { url, isVid, caption -> mediaViewer = Triple(url, isVid, caption) },
                                    onToggleVoicePlay = { voicePlayer.togglePlay(msg.id, msg.mediaUrl, scope) },
                                    onCycleVoiceSpeed = { voicePlayer.cyclePlaybackSpeed() },
                                    onVotePoll = { optIdx ->
                                        chat?.let { scope.launch { mainViewModel.chatRepo.votePoll(it.id, msg, optIdx) } }
                                    },
                                    onOpenLocation = { lat, lng ->
                                        val geo = Uri.parse("geo:$lat,$lng?q=$lat,$lng(THE98%20Pin)")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geo))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        ChatAttachmentSheet(
            onDismiss = { showAttachSheet = false },
            onPickPhotoVideo = {
                photoVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onOpenCamera = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    val f = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                    val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                    cameraTempUri = u
                    cameraCaptureLauncher.launch(u)
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickDocument = { documentPicker.launch(arrayOf("application/pdf", "text/*", "application/*")) },
            onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
            onOpenLocation = { showLocationDialog = true },
            onOpenContactShare = { showContactDialog = true },
            onOpenPoll = { showPollDialog = true },
            onOpenEvent = { showEventDialog = true },
            onOpenSchedule = { showScheduleDialog = true }
        )
    }

    activeMessageForMenu?.let { msg ->
        MessageActionsSheet(
            message = msg,
            currentUserId = chatViewModel.currentUserId,
            onDismiss = { activeMessageForMenu = null },
            onReact = { emoji -> chat?.let { scope.launch { mainViewModel.chatRepo.reactToMessage(it.id, msg, emoji) } } },
            onReply = { chatViewModel.setReplyTo(msg) },
            onForward = { forwardingMessage = msg },
            onEdit = { chatViewModel.setEditing(msg) },
            onTranslate = { lang -> chatViewModel.translateMessage(msg, lang) },
            onToggleStar = { chat?.let { scope.launch { mainViewModel.chatRepo.toggleStarMessage(it.id, msg) } } },
            onTogglePin = { chat?.let { scope.launch { mainViewModel.chatRepo.togglePinMessage(it.id, msg) } } },
            onSetReminder = { min -> chat?.let { mainViewModel.addReminder(it.id, msg.text.ifBlank { "[${msg.messageType}]" }, min) } },
            onDeleteForMe = { chat?.let { scope.launch { mainViewModel.chatRepo.deleteMessageForMe(it.id, msg) } } },
            onDeleteForEveryone = {
                chat?.let {
                    scope.launch {
                        mainViewModel.chatRepo.deleteMessageForEveryone(it.id, msg)
                            .onFailure { err -> snackbarHostState.showSnackbar(err.localizedMessage ?: "Delete failed") }
                    }
                }
            }
        )
    }

    forwardingMessage?.let { msg ->
        ForwardMessageDialog(
            chats = allChats,
            peerProfiles = peerProfiles,
            currentUserId = chatViewModel.currentUserId,
            onDismiss = { forwardingMessage = null },
            onSelectChat = { targetChat ->
                scope.launch {
                    mainViewModel.chatRepo.sendMessage(
                        chat = targetChat,
                        senderName = myName,
                        messageType = msg.messageType,
                        text = msg.text,
                        mediaUrl = msg.mediaUrl,
                        mediaName = msg.mediaName,
                        forwarded = true
                    )
                }
            }
        )
    }

    if (showPollDialog) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onSendPoll = { q, opts -> chat?.let { chatViewModel.sendPoll(it, myName, q, opts) } }
        )
    }

    if (showEventDialog) {
        CreateEventDialog(
            onDismiss = { showEventDialog = false },
            onSendEvent = { t, l, ms -> chat?.let { chatViewModel.sendEvent(it, myName, t, l, ms) } }
        )
    }

    if (showLocationDialog) {
        ShareLocationDialog(
            onDismiss = { showLocationDialog = false },
            onShareLocation = { lat, lng -> chat?.let { chatViewModel.sendLocation(it, myName, lat, lng) } }
        )
    }

    if (showContactDialog) {
        ShareContactDialog(
            contacts = contacts,
            onDismiss = { showContactDialog = false },
            onSelectContact = { c -> chat?.let { chatViewModel.sendContactCard(it, myName, c.displayName, c.the98Id.ifBlank { c.contactUid }) } }
        )
    }

    if (showScheduleDialog) {
        ScheduleMessageDialog(
            initialText = inputText,
            onDismiss = { showScheduleDialog = false },
            onSchedule = { text, delayMin ->
                chat?.let {
                    mainViewModel.scheduleMessage(it.id, title, text, delayMin)
                    inputText = ""
                }
            }
        )
    }

    if (showWallpaperDialog) {
        WallpaperAndThemeDialog(
            currentWallpaper = prefs?.wallpaperId ?: "default",
            currentAccentHex = prefs?.accentHex ?: "#00A884",
            onDismiss = { showWallpaperDialog = false },
            onApply = { wall, hex ->
                chat?.let {
                    scope.launch {
                        mainViewModel.chatRepo.updateChatPrefs(
                            it.id,
                            mapOf("wallpaperId" to wall, "accentHex" to hex)
                        )
                    }
                }
            }
        )
    }

    if (showDisappearingDialog) {
        DisappearingTimerDialog(
            currentSeconds = disappearingSec,
            onDismiss = { showDisappearingDialog = false },
            onSelect = { sec ->
                chat?.let {
                    scope.launch {
                        mainViewModel.chatRepo.updateChatPrefs(it.id, mapOf("disappearingSeconds" to sec))
                    }
                }
            }
        )
    }

    mediaViewer?.let { (url, isVid, caption) ->
        FullscreenMediaViewerDialog(
            mediaUrl = url,
            isVideo = isVid,
            title = caption,
            onDismiss = { mediaViewer = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    outgoingColor: Color,
    incomingColor: Color,
    playbackState: com.example.media.VoicePlaybackState,
    isTranslating: Boolean,
    onLongPress: () -> Unit,
    onOpenMedia: (url: String, isVideo: Boolean, caption: String) -> Unit,
    onToggleVoicePlay: () -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onOpenLocation: (Double, Double) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val align = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isMine) 16.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 16.dp
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = align) {
        Surface(
            color = if (isMine) outgoingColor else incomingColor,
            shape = bubbleShape,
            tonalElevation = 1.dp,
            modifier = Modifier
                .widthIn(min = 90.dp, max = 310.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMine && isGroup) {
                    Text(
                        text = message.senderName.ifBlank { "Member" },
                        style = MaterialTheme.typography.labelSmall,
                        color = The98Emerald,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (message.forwarded) {
                    Text(
                        text = "Forwarded",
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (message.replyToPreview.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = message.replyToSenderName.ifBlank { "Reply" },
                                style = MaterialTheme.typography.labelSmall,
                                color = The98Emerald
                            )
                            Text(
                                text = message.replyToPreview,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (message.deletedForEveryone) {
                    Text(
                        text = "This message was deleted",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    when (message.messageType) {
                        "IMAGE" -> {
                            AsyncImage(
                                model = message.mediaUrl,
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenMedia(message.mediaUrl, false, "Photo") }
                            )
                        }
                        "VIDEO" -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black)
                                    .clickable { onOpenMedia(message.mediaUrl, true, message.mediaName.ifBlank { "Video" }) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(48.dp))
                                Text(
                                    text = formatFileSize(message.mediaSizeBytes),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                )
                            }
                        }
                        "VOICE", "AUDIO" -> {
                            val isPlayingThis = playbackState.playingMessageId == message.id && playbackState.isPlaying
                            val progress = if (playbackState.playingMessageId == message.id) playbackState.progress else 0f
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(onClick = onToggleVoicePlay, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Play audio",
                                        tint = The98Emerald
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    LinearProgressIndicator(progress = { progress }, color = The98Emerald, modifier = Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = formatDurationMs(message.mediaDurationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (playbackState.playingMessageId == message.id) {
                                    TextButton(onClick = onCycleVoiceSpeed) {
                                        Text("${playbackState.speed}x", style = MaterialTheme.typography.labelSmall, color = The98Emerald)
                                    }
                                }
                            }
                        }
                        "DOCUMENT" -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = "Document", tint = The98Emerald)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(message.mediaName.ifBlank { "Document" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatFileSize(message.mediaSizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        "POLL" -> {
                            Text(message.pollQuestion, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            val voteMap = message.pollVotes.split(",").filter { it.contains(":") }
                                .associate { val p = it.split(":"); p[0] to p.getOrElse(1) { "0" } }
                            message.pollOptions.forEachIndexed { idx, opt ->
                                val count = voteMap.values.count { it == idx.toString() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.1f))
                                        .clickable { onVotePoll(idx) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(opt, style = MaterialTheme.typography.bodySmall)
                                    Text("$count", style = MaterialTheme.typography.labelSmall, color = The98Emerald)
                                }
                            }
                        }
                        "EVENT" -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Event, contentDescription = "Event", tint = The98Emerald)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(message.eventTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (message.eventLocation.isNotBlank()) {
                                        Text(message.eventLocation, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (message.eventTimeMs > 0L) {
                                        Text(
                                            SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(message.eventTimeMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = The98Emerald
                                        )
                                    }
                                }
                            }
                        }
                        "LOCATION" -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { onOpenLocation(message.locationLat, message.locationLng) }
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = "Location pin", tint = The98Emerald)
                                Spacer(Modifier.width(8.dp))
                                Text("Shared Location • Tap to open map", style = MaterialTheme.typography.bodyMedium, color = The98Emerald)
                            }
                        }
                        "CONTACT" -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Person, contentDescription = "Shared contact", tint = The98Emerald)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(message.contactSharedName, style = MaterialTheme.typography.titleSmall)
                                    Text(message.contactSharedId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        else -> {
                            Text(message.text, style = MaterialTheme.typography.bodyLarge)
                            if (isTranslating) {
                                Spacer(Modifier.height(4.dp))
                                Text("Translating...", style = MaterialTheme.typography.labelSmall, color = The98Emerald)
                            } else if (message.translatedText.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Surface(color = Color.Black.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "Translation: ${message.translatedText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Reactions row
                if (message.reactionSummary.isNotBlank()) {
                    val emojis = message.reactionSummary.split(",")
                        .filter { it.contains(":") }
                        .mapNotNull { it.split(":").getOrNull(1) }
                        .filter { it.isNotBlank() }
                    if (emojis.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        ) {
                            Text(
                                text = emojis.joinToString(" "),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.starredByUids.isNotEmpty()) {
                        Icon(Icons.Filled.Star, contentDescription = "Starred", tint = The98Emerald, modifier = Modifier.size(12.dp))
                    }
                    if (message.edited) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine && !message.deletedForEveryone) {
                        DeliveryTickIcon(status = message.status)
                    }
                }
            }
        }
    }
}
