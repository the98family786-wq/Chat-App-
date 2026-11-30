package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CallSession
import com.example.data.model.ChatFilter
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.example.data.model.Community
import com.example.data.model.ContactEntry
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.DeliveryTickIcon
import com.example.ui.components.NetworkQualityBanner
import com.example.ui.components.The98Avatar
import com.example.ui.components.The98BrandBadge
import com.example.ui.components.The98EmptyState
import com.example.ui.components.formatChatTimestamp
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.The98Emerald
import com.example.util.NetworkQuality
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHomeScreen(
    viewModel: MainViewModel,
    myProfile: UserProfile?,
    chatsState: UiState<List<ChatThread>>,
    chatPrefs: Map<String, ChatUserPrefs>,
    contactsState: UiState<List<ContactEntry>>,
    statusesState: UiState<List<StatusUpdate>>,
    communitiesState: UiState<List<Community>>,
    callsState: UiState<List<CallSession>>,
    peerProfiles: Map<String, UserProfile>,
    selectedFilter: ChatFilter,
    selectedFolder: String,
    networkQuality: NetworkQuality,
    onOpenChat: (String) -> Unit,
    onOpenNewChat: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenScheduled: () -> Unit,
    onOpenStatusEditor: (String) -> Unit,
    onOpenStatusViewer: (List<StatusUpdate>, Int) -> Unit,
    onStartCall: (calleeUid: String, name: String, photo: String, type: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCreateCommunityDialog by remember { mutableStateOf(false) }
    var activeChatActionTarget by remember { mutableStateOf<ChatThread?>(null) }

    val navItems = listOf(
        Triple("Chats", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
        Triple("Updates", Icons.Filled.Update, Icons.Outlined.Update),
        Triple("Communities", Icons.Filled.Groups, Icons.Outlined.Groups),
        Triple("Calls", Icons.Filled.Call, Icons.Outlined.Call)
    )

    val allChats = (chatsState as? UiState.Success)?.data.orEmpty()
    val unreadChatsCount = allChats.count { chat ->
        val p = chatPrefs[chat.id]
        (p?.unreadCount ?: 0L) > 0L || p?.markedUnread == true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWide) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.height(12.dp))
                    The98BrandBadge(36.dp)
                    Spacer(Modifier.height(16.dp))
                    navItems.forEachIndexed { idx, (label, filled, outlined) ->
                        NavigationRailItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == idx) filled else outlined,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    The98BrandBadge(28.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when (selectedTab) {
                                            0 -> "THE98 CHAT"
                                            1 -> "Updates"
                                            2 -> "Communities"
                                            else -> "Calls"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { onOpenStatusEditor("IMAGE") },
                                    modifier = Modifier.testTag("topbar_camera_button")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = "Camera status")
                                }
                                IconButton(
                                    onClick = onOpenSearch,
                                    modifier = Modifier.testTag("topbar_search_button")
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = "Search")
                                }
                                Box {
                                    IconButton(
                                        onClick = { showOverflowMenu = true },
                                        modifier = Modifier.testTag("topbar_menu_button")
                                    ) {
                                        Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("New group") },
                                            leadingIcon = { Icon(Icons.Filled.Groups, null) },
                                            onClick = { showOverflowMenu = false; onOpenNewGroup() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Starred messages") },
                                            leadingIcon = { Icon(Icons.Filled.Star, null) },
                                            onClick = { showOverflowMenu = false; onOpenStarred() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Archived chats") },
                                            leadingIcon = { Icon(Icons.Filled.Archive, null) },
                                            onClick = { showOverflowMenu = false; onOpenArchived() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Scan QR code") },
                                            leadingIcon = { Icon(Icons.Filled.QrCodeScanner, null) },
                                            onClick = { showOverflowMenu = false; onOpenQrScanner() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Scheduled & reminders") },
                                            leadingIcon = { Icon(Icons.Filled.Schedule, null) },
                                            onClick = { showOverflowMenu = false; onOpenScheduled() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings") },
                                            leadingIcon = { Icon(Icons.Filled.Settings, null) },
                                            onClick = { showOverflowMenu = false; onOpenSettings() }
                                        )
                                    }
                                }
                            }
                        )
                        NetworkQualityBanner(networkQuality)
                    }
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    modifier = Modifier.testTag("bottom_tab_${label.lowercase()}"),
                                    icon = {
                                        Box {
                                            Icon(
                                                imageVector = if (selectedTab == idx) filled else outlined,
                                                contentDescription = label
                                            )
                                            if (idx == 0 && unreadChatsCount > 0) {
                                                Badge(
                                                    containerColor = The98Emerald,
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                ) {
                                                    Text(unreadChatsCount.toString(), color = Color.White)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            when (selectedTab) {
                                0 -> onOpenNewChat()
                                1 -> onOpenStatusEditor("TEXT")
                                2 -> showCreateCommunityDialog = true
                                else -> onOpenNewChat()
                            }
                        },
                        containerColor = The98Emerald,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("home_fab")
                    ) {
                        Icon(
                            imageVector = when (selectedTab) {
                                0 -> Icons.AutoMirrored.Filled.Chat
                                1 -> Icons.Filled.Edit
                                2 -> Icons.Filled.Add
                                else -> Icons.Filled.Call
                            },
                            contentDescription = "Primary action"
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        0 -> ChatsTabContent(
                            viewModel = viewModel,
                            chatsState = chatsState,
                            chatPrefs = chatPrefs,
                            contacts = (contactsState as? UiState.Success)?.data.orEmpty(),
                            peerProfiles = peerProfiles,
                            selectedFilter = selectedFilter,
                            selectedFolder = selectedFolder,
                            onOpenChat = onOpenChat,
                            onOpenArchived = onOpenArchived,
                            onLongPressChat = { activeChatActionTarget = it }
                        )
                        1 -> UpdatesTabContent(
                            myProfile = myProfile,
                            statusesState = statusesState,
                            onAddTextStatus = { onOpenStatusEditor("TEXT") },
                            onAddMediaStatus = { onOpenStatusEditor("IMAGE") },
                            onViewStatuses = onOpenStatusViewer
                        )
                        2 -> CommunitiesTabContent(
                            communitiesState = communitiesState,
                            chats = allChats,
                            onOpenChat = onOpenChat,
                            onCreateCommunity = { showCreateCommunityDialog = true }
                        )
                        3 -> CallsTabContent(
                            currentUserId = viewModel.currentUserId,
                            callsState = callsState,
                            onStartCall = onStartCall,
                            onClearHistory = { viewModel.clearCallHistory() }
                        )
                    }
                }
            }
        }
    }

    activeChatActionTarget?.let { target ->
        ChatContextActionSheet(
            chat = target,
            prefs = chatPrefs[target.id],
            viewModel = viewModel,
            onDismiss = { activeChatActionTarget = null }
        )
    }

    if (showCreateCommunityDialog) {
        CreateCommunityDialog(
            contacts = (contactsState as? UiState.Success)?.data.orEmpty(),
            groups = allChats.filter { it.chatType == "GROUP" },
            onDismiss = { showCreateCommunityDialog = false },
            onCreate = { name, desc, members, groupIds ->
                viewModel.createCommunity(name, desc, members, groupIds)
                showCreateCommunityDialog = false
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ChatsTabContent(
    viewModel: MainViewModel,
    chatsState: UiState<List<ChatThread>>,
    chatPrefs: Map<String, ChatUserPrefs>,
    contacts: List<ContactEntry>,
    peerProfiles: Map<String, UserProfile>,
    selectedFilter: ChatFilter,
    selectedFolder: String,
    onOpenChat: (String) -> Unit,
    onOpenArchived: () -> Unit,
    onLongPressChat: (ChatThread) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val favUids = contacts.filter { it.favourite }.map { it.contactUid }.toSet()

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter + Folder chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(ChatFilter.ALL, ChatFilter.UNREAD, ChatFilter.FAVOURITES, ChatFilter.GROUPS).forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter && selectedFolder == "All",
                    onClick = {
                        viewModel.setFolder("All")
                        viewModel.setFilter(filter)
                    },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = The98Emerald.copy(alpha = 0.2f),
                        selectedLabelColor = The98Emerald
                    )
                )
            }
            listOf("Work", "Personal").forEach { folder ->
                FilterChip(
                    selected = selectedFolder == folder,
                    onClick = { viewModel.setFolder(if (selectedFolder == folder) "All" else folder) },
                    label = { Text(folder) }
                )
            }
        }

        when (chatsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = The98Emerald)
            }
            is UiState.Error -> The98EmptyState(
                title = "Could not load chats",
                subtitle = chatsState.message,
                useIllustration = false,
                modifier = Modifier.fillMaxSize()
            )
            is UiState.Success -> {
                val all = chatsState.data
                val archivedCount = all.count { chatPrefs[it.id]?.archived == true }
                val visible = all.filter { chat ->
                    val prefs = chatPrefs[chat.id]
                    if (prefs?.archived == true) return@filter false
                    val folderMatch = selectedFolder == "All" || (prefs?.folder == selectedFolder)
                    val filterMatch = when (selectedFilter) {
                        ChatFilter.ALL -> true
                        ChatFilter.UNREAD -> (prefs?.unreadCount ?: 0L) > 0L || prefs?.markedUnread == true
                        ChatFilter.FAVOURITES -> chat.memberUids.any { it in favUids }
                        ChatFilter.GROUPS -> chat.chatType == "GROUP" || chat.chatType == "ANNOUNCEMENT"
                        ChatFilter.ARCHIVED -> prefs?.archived == true
                    }
                    folderMatch && filterMatch
                }.sortedByDescending { chatPrefs[it.id]?.pinned == true }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    if (archivedCount > 0) {
                        item(key = "archived_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenArchived)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Archive, contentDescription = "Archived", tint = The98Emerald)
                                Spacer(Modifier.width(16.dp))
                                Text("Archived", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(archivedCount.toString(), color = The98Emerald, style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }

                    if (visible.isEmpty()) {
                        item(key = "empty_chats") {
                            The98EmptyState(
                                title = "No conversations yet",
                                subtitle = "Tap the chat button below to find friends by username or THE98 ID and start messaging in real time.",
                                modifier = Modifier.fillParentMaxSize()
                            )
                        }
                    } else {
                        items(visible, key = { it.id }) { chat ->
                            val prefs = chatPrefs[chat.id]
                            val otherUid = chat.memberUids.firstOrNull { it != viewModel.currentUserId }
                            val peer = otherUid?.let { peerProfiles[it] }
                            val isGroup = chat.chatType != "DIRECT"
                            val displayTitle = if (isGroup) {
                                chat.title.ifBlank { "Group Chat" }
                            } else {
                                peer?.displayName?.ifBlank { "THE98 User" } ?: "THE98 User"
                            }
                            val photo = if (isGroup) chat.photoUrl else peer?.photoUrl
                            val isOnline = !isGroup && (peer?.online == true)
                            val isTyping = chat.typingUids.any { it != viewModel.currentUserId }

                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                        scope.launch {
                                            viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("archived" to true))
                                            viewModel.postStatusMessage("Chat archived")
                                        }
                                        true
                                    } else false
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(The98Emerald)
                                            .padding(horizontal = 24.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Icon(Icons.Filled.Archive, contentDescription = "Archive", tint = Color.White)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .combinedClickable(
                                            onClick = { onOpenChat(chat.id) },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLongPressChat(chat)
                                            }
                                        )
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("chat_row_${chat.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    The98Avatar(
                                        name = displayTitle,
                                        photoUrl = photo,
                                        size = 52.dp,
                                        online = isOnline,
                                        isGroup = isGroup
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = displayTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = formatChatTimestamp(chat.lastMessageAt ?: chat.updatedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if ((prefs?.unreadCount ?: 0L) > 0L) The98Emerald
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (chat.lastMessageSenderUid == viewModel.currentUserId && !isTyping) {
                                                DeliveryTickIcon(status = chat.lastMessageStatus)
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            val draft = prefs?.draftText.orEmpty()
                                            Text(
                                                text = when {
                                                    isTyping -> "typing..."
                                                    draft.isNotBlank() -> "Draft: $draft"
                                                    chat.lastMessageText.isNotBlank() -> chat.lastMessageText
                                                    else -> "Tap to start chatting"
                                                },
                                                color = when {
                                                    isTyping -> The98Emerald
                                                    draft.isNotBlank() -> MissedCallRed
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (prefs?.muted == true) {
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    Icons.Filled.NotificationsOff,
                                                    contentDescription = "Muted",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (prefs?.pinned == true) {
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    Icons.Filled.PushPin,
                                                    contentDescription = "Pinned",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            val unread = prefs?.unreadCount ?: 0L
                                            if (unread > 0L || prefs?.markedUnread == true) {
                                                Spacer(Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(The98Emerald),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = if (unread > 0L) unread.toString() else "1",
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatContextActionSheet(
    chat: ChatThread,
    prefs: ChatUserPrefs?,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            val isPinned = prefs?.pinned == true
            val isMuted = prefs?.muted == true
            val isArchived = prefs?.archived == true

            ListItem(
                headlineContent = { Text(if (isPinned) "Unpin conversation" else "Pin conversation") },
                leadingContent = { Icon(Icons.Filled.PushPin, null) },
                modifier = Modifier.clickable {
                    scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("pinned" to !isPinned)) }
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text(if (isMuted) "Unmute notifications" else "Mute notifications") },
                leadingContent = { Icon(Icons.Filled.NotificationsOff, null) },
                modifier = Modifier.clickable {
                    scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("muted" to !isMuted)) }
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text(if (isArchived) "Unarchive chat" else "Archive chat") },
                leadingContent = { Icon(Icons.Filled.Archive, null) },
                modifier = Modifier.clickable {
                    scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("archived" to !isArchived)) }
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Mark as unread") },
                leadingContent = { Icon(Icons.Filled.MarkChatUnread, null) },
                modifier = Modifier.clickable {
                    scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("markedUnread" to true)) }
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Move to Work folder") },
                leadingContent = { Icon(Icons.Filled.Groups, null) },
                modifier = Modifier.clickable {
                    val nextFolder = if (prefs?.folder == "Work") "All" else "Work"
                    scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("folder" to nextFolder)) }
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Clear conversation") },
                leadingContent = { Icon(Icons.Filled.Delete, null) },
                modifier = Modifier.clickable {
                    scope.launch {
                        viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("clearedAtMs" to System.currentTimeMillis()))
                    }
                    onDismiss()
                }
            )
            if (chat.creatorUid == viewModel.currentUserId) {
                ListItem(
                    headlineContent = { Text("Delete conversation", color = MissedCallRed) },
                    leadingContent = { Icon(Icons.Filled.Delete, null, tint = MissedCallRed) },
                    modifier = Modifier.clickable {
                        scope.launch { viewModel.chatRepo.deleteChat(chat.id) }
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun UpdatesTabContent(
    myProfile: UserProfile?,
    statusesState: UiState<List<StatusUpdate>>,
    onAddTextStatus: () -> Unit,
    onAddMediaStatus: () -> Unit,
    onViewStatuses: (List<StatusUpdate>, Int) -> Unit
) {
    val statuses = (statusesState as? UiState.Success)?.data.orEmpty()
    val myStatuses = statuses.filter { it.ownerUid == myProfile?.userId }
    val friendStatuses = statuses.filter { it.ownerUid != myProfile?.userId }.groupBy { it.ownerUid }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        item {
            Text(
                "Status",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (myStatuses.isNotEmpty()) onViewStatuses(myStatuses, 0) else onAddMediaStatus()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                The98Avatar(
                    name = myProfile?.displayName ?: "My Status",
                    photoUrl = myProfile?.photoUrl,
                    size = 52.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("My status", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (myStatuses.isEmpty()) "Tap to add photo, video, or text status (24h)"
                        else "${myStatuses.size} active update(s) • Tap to view",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onAddTextStatus) {
                    Icon(Icons.Filled.Edit, contentDescription = "Text status", tint = The98Emerald)
                }
                IconButton(onClick = onAddMediaStatus) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "Photo/Video status", tint = The98Emerald)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        if (friendStatuses.isEmpty()) {
            item {
                The98EmptyState(
                    title = "No recent updates",
                    subtitle = "24-hour status updates from your THE98 CHAT contacts will appear here.",
                    useIllustration = false,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
                )
            }
        } else {
            item {
                Text(
                    "Recent updates",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            friendStatuses.entries.forEach { (_, list) ->
                val latest = list.first()
                item(key = latest.ownerUid) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onViewStatuses(list, 0) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        The98Avatar(
                            name = latest.ownerName,
                            photoUrl = latest.ownerPhotoUrl,
                            size = 52.dp,
                            online = true
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(latest.ownerName.ifBlank { "Contact" }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${list.size} update(s) • ${formatChatTimestamp(latest.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunitiesTabContent(
    communitiesState: UiState<List<Community>>,
    chats: List<ChatThread>,
    onOpenChat: (String) -> Unit,
    onCreateCommunity: () -> Unit
) {
    val communities = (communitiesState as? UiState.Success)?.data.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onCreateCommunity)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(The98Emerald),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("New community", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Bring related groups together with an announcement channel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (communities.isEmpty()) {
            item {
                The98EmptyState(
                    title = "Stay connected with communities",
                    subtitle = "Create a community to organize neighborhood, team, or club groups in one place.",
                    useIllustration = false,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                )
            }
        } else {
            items(communities, key = { it.id }) { comm ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        The98Avatar(name = comm.name, photoUrl = comm.photoUrl, size = 46.dp, isGroup = true)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(comm.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${comm.memberUids.size} members • Code: ${comm.inviteCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (comm.description.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(comm.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (comm.announcementChatId.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(The98Emerald.copy(alpha = 0.12f))
                                .clickable { onOpenChat(comm.announcementChatId) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.MarkChatUnread, null, tint = The98Emerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Announcements", style = MaterialTheme.typography.labelLarge, color = The98Emerald)
                        }
                    }
                    val linked = chats.filter { comm.groupIds.contains(it.id) }
                    linked.forEach { grp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChat(grp.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            The98Avatar(name = grp.title, photoUrl = grp.photoUrl, size = 34.dp, isGroup = true)
                            Spacer(Modifier.width(10.dp))
                            Text(grp.title, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallsTabContent(
    currentUserId: String,
    callsState: UiState<List<CallSession>>,
    onStartCall: (calleeUid: String, name: String, photo: String, type: String) -> Unit,
    onClearHistory: () -> Unit
) {
    val calls = (callsState as? UiState.Success)?.data.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        if (calls.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent calls", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onClearHistory) {
                        Text("Clear history", color = MissedCallRed)
                    }
                }
            }
        }

        if (calls.isEmpty()) {
            item {
                The98EmptyState(
                    title = "No recent calls",
                    subtitle = "Start an encrypted WebRTC audio or video call from any chat or contact.",
                    useIllustration = false,
                    modifier = Modifier.fillParentMaxSize()
                )
            }
        } else {
            items(calls, key = { it.id }) { call ->
                val isOutgoing = call.callerUid == currentUserId
                val peerUid = if (isOutgoing) call.calleeUid else call.callerUid
                val peerName = if (isOutgoing) call.calleeName else call.callerName
                val peerPhoto = if (isOutgoing) call.calleePhotoUrl else call.callerPhotoUrl
                val isMissed = !isOutgoing && (call.status == "MISSED" || call.status == "DECLINED")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    The98Avatar(name = peerName, photoUrl = peerPhoto, size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            peerName.ifBlank { "THE98 User" },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isMissed) MissedCallRed else MaterialTheme.colorScheme.onBackground
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when {
                                    isMissed -> Icons.AutoMirrored.Filled.CallMissed
                                    isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                    else -> Icons.AutoMirrored.Filled.CallReceived
                                },
                                contentDescription = null,
                                tint = if (isMissed) MissedCallRed else OnlineGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            val dur = if (call.durationSeconds > 0L) " • ${formatDurationMs(call.durationSeconds * 1000L)}" else ""
                            Text(
                                "${formatChatTimestamp(call.createdAt)}$dur",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onStartCall(peerUid, peerName, peerPhoto, call.callType) }) {
                        Icon(
                            imageVector = if (call.callType == "VIDEO") Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = "Call again",
                            tint = The98Emerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCommunityDialog(
    contacts: List<ContactEntry>,
    groups: List<ChatThread>,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, members: List<String>, groupIds: List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var selectedGroups by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Community") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Community name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (groups.isNotEmpty()) {
                    Text("Link existing groups:", style = MaterialTheme.typography.labelMedium)
                    groups.take(4).forEach { grp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedGroups = if (grp.id in selectedGroups) selectedGroups - grp.id else selectedGroups + grp.id
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (grp.id in selectedGroups) "✓ ${grp.title}" else grp.title,
                                color = if (grp.id in selectedGroups) The98Emerald else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(name, desc, contacts.map { it.contactUid }, selectedGroups.toList())
                },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
