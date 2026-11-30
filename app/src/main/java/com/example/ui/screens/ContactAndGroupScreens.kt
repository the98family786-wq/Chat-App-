package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.example.data.model.ContactEntry
import com.example.data.model.FriendRequest
import com.example.data.model.UserProfile
import com.example.ui.components.The98Avatar
import com.example.ui.components.The98EmptyState
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.The98Emerald
import com.example.util.QrCodeHelper
import com.example.viewmodel.MainViewModel
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    viewModel: MainViewModel,
    myProfile: UserProfile?,
    contacts: List<ContactEntry>,
    friendRequests: List<FriendRequest>,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenNewGroup: () -> Unit,
    onOpenQr: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var searchHandle by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchResult by remember { mutableStateOf<UserProfile?>(null) }
    var searchStatus by remember { mutableStateOf<String?>(null) }

    val incomingPending = friendRequests.filter { it.toUid == viewModel.currentUserId && it.status == "PENDING" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Select Contact") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = onOpenQr) { Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan or show QR") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchHandle,
                    onValueChange = { searchHandle = it },
                    label = { Text("Find user by @username or THE98-XXXX") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            searching = true
                            searchStatus = null
                            scope.launch {
                                val res = viewModel.profileRepo.findUserByHandle(searchHandle)
                                searching = false
                                res.onSuccess { user ->
                                    searchResult = user
                                    if (user == null) searchStatus = "No THE98 CHAT user found for '$searchHandle'"
                                }.onFailure { searchStatus = it.localizedMessage }
                            }
                        }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search user")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("new_chat_search_input")
                )
            }

            if (searching) {
                item { CircularProgressIndicator(color = The98Emerald) }
            }

            searchStatus?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            }

            searchResult?.let { found ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        ListItem(
                            headlineContent = { Text(found.displayName) },
                            supportingContent = { Text("@${found.username} • ${found.the98Id}") },
                            leadingContent = { The98Avatar(found.displayName, found.photoUrl, 46.dp, online = found.online) },
                            trailingContent = {
                                Row {
                                    TextButton(onClick = {
                                        val me = myProfile ?: return@TextButton
                                        scope.launch {
                                            viewModel.profileRepo.sendFriendRequest(found, me)
                                                .onSuccess { viewModel.postStatusMessage("Friend request sent") }
                                                .onFailure { viewModel.postStatusMessage(it.localizedMessage ?: "Failed") }
                                        }
                                    }) {
                                        Text("Add", color = The98Emerald)
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                viewModel.profileRepo.addContact(
                                                    found.userId, found.displayName, found.username, found.the98Id, found.photoUrl, found.about
                                                )
                                                viewModel.openOrCreateDirectChat(found.userId, onOpenChat)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
                                    ) {
                                        Text("Chat", color = Color.White)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            item {
                ListItem(
                    headlineContent = { Text("New group") },
                    leadingContent = {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(The98Emerald),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White) }
                    },
                    modifier = Modifier.clickable(onClick = onOpenNewGroup)
                )
                HorizontalDivider()
            }

            if (incomingPending.isNotEmpty()) {
                item {
                    Text("Friend Requests", style = MaterialTheme.typography.titleSmall, color = The98Emerald)
                }
                items(incomingPending, key = { it.id }) { req ->
                    ListItem(
                        headlineContent = { Text(req.fromName.ifBlank { "@${req.fromUsername}" }) },
                        supportingContent = { Text("@${req.fromUsername} • ${req.fromThe98Id}") },
                        leadingContent = { The98Avatar(req.fromName, req.fromPhotoUrl, 44.dp) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { viewModel.respondToRequest(req, true) }) {
                                    Icon(Icons.Filled.Check, contentDescription = "Accept", tint = The98Emerald)
                                }
                                IconButton(onClick = { viewModel.respondToRequest(req, false) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Decline", tint = MissedCallRed)
                                }
                            }
                        }
                    )
                }
                item { HorizontalDivider() }
            }

            item {
                Text("Contacts on THE98 CHAT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (contacts.isEmpty()) {
                item {
                    The98EmptyState(
                        title = "No contacts yet",
                        subtitle = "Search above by @username or THE98 ID, or scan a friend's QR code.",
                        useIllustration = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                items(contacts, key = { it.contactUid }) { contact ->
                    ListItem(
                        headlineContent = { Text(contact.displayName) },
                        supportingContent = { Text(contact.about.ifBlank { "@${contact.username}" }) },
                        leadingContent = { The98Avatar(contact.displayName, contact.photoUrl, 46.dp) },
                        modifier = Modifier.clickable { viewModel.openOrCreateDirectChat(contact.contactUid, onOpenChat) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    viewModel: MainViewModel,
    contacts: List<ContactEntry>,
    onBack: () -> Unit,
    onGroupCreated: (String) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var iconUri by remember { mutableStateOf<Uri?>(null) }
    val selectedUids = remember { mutableStateListOf<String>() }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) iconUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Group") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (groupName.isNotBlank()) {
                        viewModel.createGroup(groupName, description, selectedUids.toList(), iconUri, onGroupCreated)
                    }
                },
                containerColor = The98Emerald,
                contentColor = Color.White,
                modifier = Modifier.testTag("create_group_fab")
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Create group")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center
                ) {
                    if (iconUri != null) {
                        AsyncImage(model = iconUri, contentDescription = "Group icon", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Pick group icon", tint = The98Emerald)
                    }
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("new_group_name_input")
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Group description (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Text("Add participants (${selectedUids.size} selected)", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(contacts, key = { it.contactUid }) { contact ->
                    val checked = selectedUids.contains(contact.contactUid)
                    ListItem(
                        headlineContent = { Text(contact.displayName) },
                        supportingContent = { Text("@${contact.username}") },
                        leadingContent = { The98Avatar(contact.displayName, contact.photoUrl, 42.dp) },
                        trailingContent = {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedUids.add(contact.contactUid) else selectedUids.remove(contact.contactUid)
                                }
                            )
                        },
                        modifier = Modifier.clickable {
                            if (checked) selectedUids.remove(contact.contactUid) else selectedUids.add(contact.contactUid)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactInfoScreen(
    peer: UserProfile?,
    contactEntry: ContactEntry?,
    prefs: ChatUserPrefs?,
    chatId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenMediaGallery: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contact Info") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(Modifier.height(16.dp))
                The98Avatar(peer?.displayName ?: "User", peer?.photoUrl, 108.dp, online = peer?.online == true)
                Spacer(Modifier.height(12.dp))
                Text(peer?.displayName ?: "THE98 User", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("@${peer?.username.orEmpty()} • ${peer?.the98Id.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("About") },
                    supportingContent = { Text(peer?.about?.ifBlank { "Hey there! I am using THE98 CHAT." } ?: "") }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Media, links and docs") },
                    leadingContent = { Icon(Icons.Filled.PhotoLibrary, null, tint = The98Emerald) },
                    modifier = Modifier.clickable(onClick = onOpenMediaGallery)
                )
                ListItem(
                    headlineContent = { Text("Mute notifications") },
                    leadingContent = { Icon(Icons.Filled.NotificationsOff, null) },
                    trailingContent = {
                        Switch(
                            checked = prefs?.muted == true,
                            onCheckedChange = { checked ->
                                scope.launch { viewModel.chatRepo.updateChatPrefs(chatId, mapOf("muted" to checked)) }
                            }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text(if (contactEntry?.favourite == true) "Remove from Favourites" else "Add to Favourites") },
                    leadingContent = {
                        Icon(
                            if (contactEntry?.favourite == true) Icons.Filled.Star else Icons.Filled.StarBorder,
                            null,
                            tint = The98Emerald
                        )
                    },
                    modifier = Modifier.clickable {
                        peer?.let {
                            scope.launch {
                                viewModel.profileRepo.toggleFavouriteContact(it.userId, !(contactEntry?.favourite ?: false))
                            }
                        }
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Block ${peer?.displayName ?: "user"}", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.Filled.Block, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable {
                        peer?.let {
                            scope.launch {
                                viewModel.profileRepo.blockUser(it.userId, it.displayName)
                                viewModel.postStatusMessage("${it.displayName} blocked")
                            }
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Report user", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.Filled.Flag, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable { showReportDialog = true }
                )
            }
        }
    }

    if (showReportDialog && peer != null) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report ${peer.displayName}") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    label = { Text("Reason (spam, abuse, impersonation...)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.profileRepo.submitReport(peer.userId, "USER", reportReason)
                            viewModel.postStatusMessage("Report submitted")
                        }
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MissedCallRed)
                ) { Text("Report", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    chat: ChatThread,
    contacts: List<ContactEntry>,
    peerProfiles: Map<String, UserProfile>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onLeftGroup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = chat.adminUids.contains(viewModel.currentUserId)
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Group Info") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(Modifier.height(16.dp))
                The98Avatar(chat.title, chat.photoUrl, 108.dp, isGroup = true)
                Spacer(Modifier.height(12.dp))
                Text(chat.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Group • ${chat.memberUids.size} participants", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (isAdmin) {
                    TextButton(onClick = { showEditDialog = true }) { Text("Edit group name & description", color = The98Emerald) }
                }
                if (chat.description.isNotBlank()) {
                    Text(chat.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp))
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Media, links and docs") },
                    leadingContent = { Icon(Icons.Filled.PhotoLibrary, null, tint = The98Emerald) },
                    modifier = Modifier.clickable(onClick = onOpenMediaGallery)
                )
                if (chat.inviteCode.isNotBlank()) {
                    ListItem(
                        headlineContent = { Text("Invite code: ${chat.inviteCode}") },
                        supportingContent = { Text("Tap to copy group invite code") },
                        leadingContent = { Icon(Icons.Filled.ContentCopy, null, tint = The98Emerald) },
                        modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Group Invite", "Join ${chat.title} on THE98 CHAT: ${chat.inviteCode}"))
                            viewModel.postStatusMessage("Invite code copied")
                        }
                    )
                }
                if (isAdmin) {
                    ListItem(
                        headlineContent = { Text("Add participants") },
                        leadingContent = { Icon(Icons.Filled.PersonAdd, null, tint = The98Emerald) },
                        modifier = Modifier.clickable { showAddMemberDialog = true }
                    )
                }
                HorizontalDivider()
                Text(
                    "${chat.memberUids.size} Participants",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
            }
            items(chat.memberUids, key = { it }) { uid ->
                val p = peerProfiles[uid]
                val memberIsAdmin = chat.adminUids.contains(uid)
                val name = if (uid == viewModel.currentUserId) "You" else p?.displayName ?: "Member"
                ListItem(
                    headlineContent = { Text(name) },
                    supportingContent = { Text(if (memberIsAdmin) "Group Admin" else "Participant") },
                    leadingContent = { The98Avatar(name, p?.photoUrl, 40.dp) },
                    trailingContent = {
                        if (isAdmin && uid != viewModel.currentUserId) {
                            Row {
                                TextButton(onClick = {
                                    val nextAdmins = if (memberIsAdmin) chat.adminUids - uid else (chat.adminUids + uid).distinct()
                                    scope.launch { viewModel.chatRepo.updateGroupMembers(chat, chat.memberUids, nextAdmins) }
                                }) {
                                    Text(if (memberIsAdmin) "Demote" else "Make Admin")
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        viewModel.chatRepo.updateGroupMembers(chat, chat.memberUids - uid, chat.adminUids - uid)
                                    }
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove member", tint = MissedCallRed)
                                }
                            }
                        }
                    }
                )
            }
            item {
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Exit group", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable {
                        scope.launch {
                            viewModel.chatRepo.leaveGroup(chat)
                            onLeftGroup()
                        }
                    }
                )
            }
        }
    }

    if (showEditDialog) {
        var newTitle by remember { mutableStateOf(chat.title) }
        var newDesc by remember { mutableStateOf(chat.description) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Group name") })
                    OutlinedTextField(value = newDesc, onValueChange = { newDesc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { viewModel.chatRepo.updateGroupDetails(chat.id, newTitle, newDesc) }
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
                ) { Text("Save", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddMemberDialog) {
        val addable = contacts.filter { !chat.memberUids.contains(it.contactUid) }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Member") },
            text = {
                if (addable.isEmpty()) Text("All your contacts are already in this group.")
                else LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(addable, key = { it.contactUid }) { c ->
                        ListItem(
                            headlineContent = { Text(c.displayName) },
                            leadingContent = { The98Avatar(c.displayName, c.photoUrl, 36.dp) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    viewModel.chatRepo.updateGroupMembers(chat, chat.memberUids + c.contactUid, chat.adminUids)
                                }
                                showAddMemberDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrShareAndScanScreen(
    myProfile: UserProfile?,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var tabIndex by remember { mutableIntStateOf(0) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    var scannedCode by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("THE98 QR Code") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("My Code") }, icon = { Icon(Icons.Filled.QrCode, null) })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Scan Code") }, icon = { Icon(Icons.Filled.QrCodeScanner, null) })
            }

            if (tabIndex == 0) {
                val payload = myProfile?.the98Id?.ifBlank { myProfile.userId }.orEmpty()
                val qrBitmap = remember(payload) { QrCodeHelper.generateQrBitmap(payload, 560) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Card(shape = RoundedCornerShape(24.dp)) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            The98Avatar(myProfile?.displayName ?: "User", myProfile?.photoUrl, 64.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(myProfile?.displayName ?: "THE98 User", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("@${myProfile?.username.orEmpty()} • ${myProfile?.the98Id.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(18.dp))
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Your THE98 QR code",
                                    modifier = Modifier.size(220.dp).clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Friends can scan this QR code to add you instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                if (!hasCameraPermission) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Camera permission is needed to scan QR codes.")
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { camPermLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = The98Emerald)
                        ) { Text("Grant Camera Permission", color = Color.White) }
                    }
                } else {
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    DisposableEffect(Unit) { onDispose { cameraExecutor.shutdown() } }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val scanner = BarcodeScanning.getClient()
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                        val mediaImg = imageProxy.image
                                        if (mediaImg != null && scannedCode == null) {
                                            val input = InputImage.fromMediaImage(mediaImg, imageProxy.imageInfo.rotationDegrees)
                                            scanner.process(input)
                                                .addOnSuccessListener { barcodes ->
                                                    val raw = barcodes.firstOrNull()?.rawValue
                                                    if (!raw.isNullOrBlank() && scannedCode == null) {
                                                        scannedCode = raw
                                                        scope.launch {
                                                            viewModel.profileRepo.findUserByHandle(raw).onSuccess { user ->
                                                                if (user != null) {
                                                                    viewModel.profileRepo.addContact(
                                                                        user.userId, user.displayName, user.username, user.the98Id, user.photoUrl, user.about
                                                                    )
                                                                    viewModel.openOrCreateDirectChat(user.userId, onOpenChat)
                                                                } else {
                                                                    viewModel.postStatusMessage("No user found for QR: $raw")
                                                                    scannedCode = null
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener { imageProxy.close() }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }
                                    try {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
