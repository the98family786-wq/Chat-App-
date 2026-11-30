package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.example.data.model.ContactEntry
import com.example.data.model.MessageReminderItem
import com.example.data.model.ScheduledMessageItem
import com.example.data.model.UserProfile
import com.example.ui.components.The98Avatar
import com.example.ui.components.The98EmptyState
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.The98Emerald
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    chats: List<ChatThread>,
    contacts: List<ContactEntry>,
    peerProfiles: Map<String, UserProfile>,
    currentUserId: String,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenContactDirect: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matchingChats = chats.filter { chat ->
        val peer = chat.memberUids.firstOrNull { it != currentUserId }?.let { peerProfiles[it] }
        val name = if (chat.chatType == "DIRECT") peer?.displayName.orEmpty() else chat.title
        query.isBlank() || name.contains(query, ignoreCase = true) || chat.lastMessageText.contains(query, ignoreCase = true)
    }

    val matchingContacts = contacts.filter {
        query.isNotBlank() && (it.displayName.contains(query, ignoreCase = true) ||
            it.username.contains(query, ignoreCase = true) ||
            it.the98Id.contains(query, ignoreCase = true))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search chats, contacts, messages...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (matchingContacts.isNotEmpty()) {
                item {
                    Text(
                        "Contacts",
                        style = MaterialTheme.typography.labelMedium,
                        color = The98Emerald,
                        modifier = Modifier.padding(16.dp, 10.dp)
                    )
                }
                items(matchingContacts, key = { "c_${it.contactUid}" }) { c ->
                    ListItem(
                        headlineContent = { Text(c.displayName) },
                        supportingContent = { Text("@${c.username} • ${c.the98Id}") },
                        leadingContent = { The98Avatar(c.displayName, c.photoUrl, 44.dp) },
                        modifier = Modifier.clickable { onOpenContactDirect(c.contactUid) }
                    )
                }
            }
            item {
                Text(
                    "Conversations",
                    style = MaterialTheme.typography.labelMedium,
                    color = The98Emerald,
                    modifier = Modifier.padding(16.dp, 10.dp)
                )
            }
            if (matchingChats.isEmpty()) {
                item {
                    The98EmptyState("No matches found", "Try searching another name or keyword.", false, Modifier.fillMaxWidth())
                }
            } else {
                items(matchingChats, key = { it.id }) { chat ->
                    val peer = chat.memberUids.firstOrNull { it != currentUserId }?.let { peerProfiles[it] }
                    val name = if (chat.chatType == "DIRECT") peer?.displayName ?: "THE98 User" else chat.title
                    ListItem(
                        headlineContent = { Text(name) },
                        supportingContent = { Text(chat.lastMessageText.ifBlank { "No messages yet" }, maxLines = 1) },
                        leadingContent = {
                            The98Avatar(
                                name = name,
                                photoUrl = if (chat.chatType == "DIRECT") peer?.photoUrl else chat.photoUrl,
                                size = 44.dp,
                                isGroup = chat.chatType != "DIRECT"
                            )
                        },
                        trailingContent = { Text(formatChatTimestamp(chat.lastMessageAt), style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.clickable { onOpenChat(chat.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedChatsScreen(
    chats: List<ChatThread>,
    chatPrefs: Map<String, ChatUserPrefs>,
    peerProfiles: Map<String, UserProfile>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val archived = chats.filter { chatPrefs[it.id]?.archived == true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Archived Chats") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        if (archived.isEmpty()) {
            The98EmptyState(
                "No archived chats",
                "Swipe left on any conversation or long-press to archive it.",
                false,
                Modifier.fillMaxSize().padding(innerPadding)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                items(archived, key = { it.id }) { chat ->
                    val peer = chat.memberUids.firstOrNull { it != viewModel.currentUserId }?.let { peerProfiles[it] }
                    val name = if (chat.chatType == "DIRECT") peer?.displayName ?: "THE98 User" else chat.title
                    ListItem(
                        headlineContent = { Text(name) },
                        supportingContent = { Text(chat.lastMessageText, maxLines = 1) },
                        leadingContent = { The98Avatar(name, if (chat.chatType == "DIRECT") peer?.photoUrl else chat.photoUrl, 46.dp) },
                        trailingContent = {
                            IconButton(onClick = {
                                scope.launch { viewModel.chatRepo.updateChatPrefs(chat.id, mapOf("archived" to false)) }
                            }) {
                                Icon(Icons.Filled.Unarchive, contentDescription = "Unarchive", tint = The98Emerald)
                            }
                        },
                        modifier = Modifier.clickable { onOpenChat(chat.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesScreen(
    chats: List<ChatThread>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val allStarred = remember { mutableListOf<ChatMessage>() }
    // Collect starred messages per active chat
    val perChatFlows = chats.take(10).map { chat ->
        viewModel.chatRepo.observeMessages(chat.id, viewModel.currentUserId).collectAsState(initial = emptyList()).value
    }
    val starred = perChatFlows.flatten().filter { it.starredByUids.contains(viewModel.currentUserId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Starred Messages") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        if (starred.isEmpty()) {
            The98EmptyState(
                "No starred messages",
                "Long-press any message in a chat and tap Star to save it here.",
                false,
                Modifier.fillMaxSize().padding(innerPadding)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                items(starred, key = { it.id }) { msg ->
                    ListItem(
                        headlineContent = { Text(msg.senderName.ifBlank { "Message" }) },
                        supportingContent = { Text(msg.text.ifBlank { "[${msg.messageType}]" }) },
                        leadingContent = { Icon(Icons.Filled.Star, null, tint = The98Emerald) },
                        trailingContent = { Text(formatChatTimestamp(msg.createdAt), style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.clickable { onOpenChat(msg.chatId) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledAndRemindersScreen(
    scheduled: List<ScheduledMessageItem>,
    reminders: List<MessageReminderItem>,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scheduled & Reminders") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        if (scheduled.isEmpty() && reminders.isEmpty()) {
            The98EmptyState(
                "Nothing scheduled",
                "Schedule messages from the chat attachment sheet or set reminders from any message menu.",
                false,
                Modifier.fillMaxSize().padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (scheduled.isNotEmpty()) {
                    item {
                        Text("Scheduled Messages", style = MaterialTheme.typography.labelMedium, color = The98Emerald, modifier = Modifier.padding(16.dp, 8.dp))
                    }
                    items(scheduled, key = { it.id }) { s ->
                        ListItem(
                            headlineContent = { Text("${s.chatTitle}: ${s.text}") },
                            supportingContent = { Text("Sends at ${fmt.format(Date(s.scheduledAtMs))}") },
                            leadingContent = { Icon(Icons.Filled.Schedule, null, tint = The98Emerald) },
                            modifier = Modifier.clickable { onOpenChat(s.chatId) }
                        )
                    }
                }
                if (reminders.isNotEmpty()) {
                    item {
                        Text("Message Reminders", style = MaterialTheme.typography.labelMedium, color = The98Emerald, modifier = Modifier.padding(16.dp, 8.dp))
                    }
                    items(reminders, key = { it.id }) { r ->
                        ListItem(
                            headlineContent = { Text(r.messagePreview) },
                            supportingContent = { Text("Reminds at ${fmt.format(Date(r.remindAtMs))}") },
                            leadingContent = { Icon(Icons.Filled.Alarm, null, tint = The98Emerald) },
                            modifier = Modifier.clickable { onOpenChat(r.chatId) }
                        )
                    }
                }
            }
        }
    }
}
