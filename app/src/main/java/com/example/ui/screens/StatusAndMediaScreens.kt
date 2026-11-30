package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.StatusUpdate
import com.example.data.model.UserProfile
import com.example.ui.components.The98Avatar
import com.example.ui.components.The98EmptyState
import com.example.ui.components.formatChatTimestamp
import com.example.ui.components.formatFileSize
import com.example.ui.theme.The98Emerald
import com.example.ui.theme.parseHexColorOrDefault
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusEditorScreen(
    initialMode: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var mediaUri by remember { mutableStateOf<Uri?>(null) }
    var mediaType by remember { mutableStateOf(initialMode) }
    val bgColors = listOf("#008069", "#0B2B1E", "#1565C0", "#6A1B9A", "#AD1457", "#D84315")
    var bgIdx by remember { mutableIntStateOf(0) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            mediaUri = uri
            val mime = context.contentResolver.getType(uri).orEmpty()
            mediaType = if (mime.startsWith("video/")) "VIDEO" else "IMAGE"
        }
    }

    LaunchedEffect(initialMode) {
        if (initialMode != "TEXT") {
            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        }
    }

    Scaffold(
        containerColor = parseHexColorOrDefault(bgColors[bgIdx]),
        topBar = {
            TopAppBar(
                title = { Text("Create Status", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                },
                actions = {
                    IconButton(onClick = { bgIdx = (bgIdx + 1) % bgColors.size }) {
                        Icon(Icons.Filled.Palette, "Cycle background color", tint = Color.White)
                    }
                    IconButton(onClick = {
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }) {
                        Icon(Icons.Filled.PhotoLibrary, "Pick photo or video", tint = Color.White)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (text.isNotBlank() || mediaUri != null) {
                        viewModel.postStatus(
                            mediaType = if (mediaUri == null) "TEXT" else mediaType,
                            text = text,
                            bgHex = bgColors[bgIdx],
                            mediaUri = mediaUri
                        )
                        onBack()
                    }
                },
                containerColor = The98Emerald,
                contentColor = Color.White,
                modifier = Modifier.testTag("publish_status_fab")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Publish status")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                mediaUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected status media",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(16.dp))
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Type a status update...", color = Color.White.copy(alpha = 0.7f)) },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = Color.White, textAlign = TextAlign.Center),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("status_text_input")
                )
            }
        }
    }
}

@Composable
fun StatusViewerScreen(
    statuses: List<StatusUpdate>,
    startIndex: Int,
    myProfile: UserProfile?,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onReplyOpenChat: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, (statuses.size - 1).coerceAtLeast(0))) }
    var progress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }

    val current = statuses.getOrNull(index)
    if (current == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    LaunchedEffect(current.id) {
        viewModel.socialRepo.markStatusViewed(current)
        progress = 0f
        if (current.mediaType != "VIDEO") {
            val steps = 50
            repeat(steps) {
                delay(100L)
                progress = (it + 1) / steps.toFloat()
            }
            if (index < statuses.lastIndex) index++ else onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(parseHexColorOrDefault(current.bgColorHex))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Content
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (current.mediaType) {
                "IMAGE" -> AsyncImage(
                    model = current.mediaUrl,
                    contentDescription = current.textContent,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                "VIDEO" -> {
                    val exoPlayer = remember(current.mediaUrl) {
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(Uri.parse(current.mediaUrl)))
                            prepare()
                            playWhenReady = true
                        }
                    }
                    DisposableEffect(current.id) { onDispose { exoPlayer.release() } }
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
                }
                else -> Text(
                    text = current.textContent,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            }

            // Left/Right tap navigation zones
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable {
                    if (index > 0) index-- else onClose()
                })
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable {
                    if (index < statuses.lastIndex) index++ else onClose()
                })
            }
        }

        // Top segmented progress + header
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp).align(Alignment.TopCenter)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                statuses.forEachIndexed { idx, _ ->
                    LinearProgressIndicator(
                        progress = {
                            when {
                                idx < index -> 1f
                                idx == index -> progress
                                else -> 0f
                            }
                        },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f).height(3.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                The98Avatar(current.ownerName, current.ownerPhotoUrl, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(current.ownerName.ifBlank { "THE98 User" }, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(formatChatTimestamp(current.createdAt), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                }
                if (current.ownerUid == viewModel.currentUserId) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Views", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${current.viewerUids.size}", color = Color.White)
                        IconButton(onClick = {
                            scope.launch {
                                viewModel.socialRepo.deleteStatus(current.id)
                                onClose()
                            }
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }

        // Bottom caption / reply bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(12.dp)
                .align(Alignment.BottomCenter)
        ) {
            if (current.mediaType != "TEXT" && current.textContent.isNotBlank()) {
                Text(
                    current.textContent,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }
            if (current.ownerUid != viewModel.currentUserId) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Reply to status...", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                val textToSend = "Status reply: $replyText"
                                replyText = ""
                                scope.launch {
                                    val chatRes = viewModel.chatRepo.createOrGetDirectChat(current.ownerUid)
                                    chatRes.onSuccess { chat ->
                                        viewModel.chatRepo.sendMessage(
                                            chat = chat,
                                            senderName = myProfile?.displayName ?: "Me",
                                            text = textToSend
                                        )
                                        onReplyOpenChat(chat.id)
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
                    ) { Text("Send", color = Color.White) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaGalleryScreen(
    messages: List<ChatMessage>,
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Triple<String, Boolean, String>?>(null) }

    val mediaMessages = messages.filter { it.messageType == "IMAGE" || it.messageType == "VIDEO" }
    val docMessages = messages.filter { it.messageType == "DOCUMENT" || it.messageType == "AUDIO" || it.messageType == "VOICE" }
    val linkMessages = messages.filter { it.text.contains("http://") || it.text.contains("https://") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shared Media & Docs") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Media (${mediaMessages.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Docs (${docMessages.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Links (${linkMessages.size})") })
            }

            when (tab) {
                0 -> if (mediaMessages.isEmpty()) {
                    The98EmptyState("No shared photos or videos", "Media shared in this chat will appear here.", false, Modifier.fillMaxSize())
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(mediaMessages, key = { it.id }) { m ->
                            val isVid = m.messageType == "VIDEO"
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black)
                                    .clickable { preview = Triple(m.mediaUrl, isVid, m.mediaName.ifBlank { m.messageType }) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (!isVid) {
                                    AsyncImage(model = m.mediaUrl, contentDescription = "Shared photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(36.dp))
                                }
                            }
                        }
                    }
                }
                1 -> if (docMessages.isEmpty()) {
                    The98EmptyState("No shared documents", "Files and voice notes shared in this chat appear here.", false, Modifier.fillMaxSize())
                } else {
                    LazyColumn {
                        items(docMessages, key = { it.id }) { m ->
                            ListItem(
                                headlineContent = { Text(m.mediaName.ifBlank { m.messageType }) },
                                supportingContent = { Text(formatFileSize(m.mediaSizeBytes)) },
                                leadingContent = { Icon(Icons.AutoMirrored.Filled.InsertDriveFile, null, tint = The98Emerald) }
                            )
                        }
                    }
                }
                else -> if (linkMessages.isEmpty()) {
                    The98EmptyState("No shared links", "Web links sent in this chat will appear here.", false, Modifier.fillMaxSize())
                } else {
                    LazyColumn {
                        items(linkMessages, key = { it.id }) { m ->
                            ListItem(
                                headlineContent = { Text(m.text, maxLines = 2) },
                                supportingContent = { Text(formatChatTimestamp(m.createdAt)) }
                            )
                        }
                    }
                }
            }
        }
    }

    preview?.let { (url, isVid, title) ->
        FullscreenMediaViewerDialog(url, isVid, title) { preview = null }
    }
}
