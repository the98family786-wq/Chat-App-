package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CallSession
import com.example.data.model.ChatFilter
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.example.data.model.Community
import com.example.data.model.ContactEntry
import com.example.data.model.DeviceRegistration
import com.example.data.model.FriendRequest
import com.example.data.model.MessageReminderItem
import com.example.data.model.ScheduledMessageItem
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.repository.ChatRepository
import com.example.data.repository.ProfileAndSettingsRepository
import com.example.data.repository.SocialAndCallRepository
import com.example.util.NetworkMonitor
import com.example.util.NetworkQuality
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(
    val currentUserId: String,
    val profileRepo: ProfileAndSettingsRepository,
    val chatRepo: ChatRepository,
    val socialRepo: SocialAndCallRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private fun <T> FlowErrorHandler(flow: kotlinx.coroutines.flow.Flow<T>, label: String): StateFlow<UiState<T>> =
        flow.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error((fe ?: error).message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        FlowErrorHandler(profileRepo.observeMyProfile(currentUserId), "profile")

    val privateInfoState: StateFlow<UiState<UserPrivateInfo?>> =
        FlowErrorHandler(profileRepo.observePrivateInfo(currentUserId), "private info")

    val settingsState: StateFlow<UserSettings> = profileRepo.observeSettings(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UserSettings(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings(userId = currentUserId))

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        FlowErrorHandler(chatRepo.observeChats(currentUserId), "chats")

    val chatPrefsState: StateFlow<Map<String, ChatUserPrefs>> = chatRepo.observeChatPrefs(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyMap())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val contactsState: StateFlow<UiState<List<ContactEntry>>> =
        FlowErrorHandler(profileRepo.observeContacts(currentUserId), "contacts")

    val blockedUsersState: StateFlow<UiState<List<ContactEntry>>> =
        FlowErrorHandler(profileRepo.observeBlockedUsers(currentUserId), "blocked users")

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        FlowErrorHandler(profileRepo.observeFriendRequests(currentUserId), "friend requests")

    val devicesState: StateFlow<UiState<List<DeviceRegistration>>> =
        FlowErrorHandler(profileRepo.observeDevices(currentUserId), "devices")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        FlowErrorHandler(socialRepo.observeStatuses(currentUserId), "statuses")

    val communitiesState: StateFlow<UiState<List<Community>>> =
        FlowErrorHandler(socialRepo.observeCommunities(currentUserId), "communities")

    val callsState: StateFlow<UiState<List<CallSession>>> =
        FlowErrorHandler(socialRepo.observeCalls(currentUserId), "calls")

    val incomingCall: StateFlow<CallSession?> = callsState.map { state ->
        (state as? UiState.Success)?.data?.firstOrNull {
            it.status == "RINGING" && it.calleeUid == currentUserId
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val networkQuality: StateFlow<NetworkQuality> = networkMonitor.observeNetworkQuality()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NetworkQuality.GOOD)

    private val _peerProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val peerProfiles: StateFlow<Map<String, UserProfile>> = _peerProfiles.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _selectedFolder = MutableStateFlow("All")
    val selectedFolder: StateFlow<String> = _selectedFolder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _appUnlocked = MutableStateFlow(false)
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    private val _scheduledMessages = MutableStateFlow<List<ScheduledMessageItem>>(emptyList())
    val scheduledMessages: StateFlow<List<ScheduledMessageItem>> = _scheduledMessages.asStateFlow()

    private val _reminders = MutableStateFlow<List<MessageReminderItem>>(emptyList())
    val reminders: StateFlow<List<MessageReminderItem>> = _reminders.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepo.updatePresence(true)
            profileRepo.registerCurrentDevice(currentUserId)
        }
        viewModelScope.launch {
            chatsState.collect { state ->
                if (state is UiState.Success) {
                    val uids = state.data.flatMap { it.memberUids }.filter { it != currentUserId }.distinct()
                    fetchMissingPeerProfiles(uids)
                }
            }
        }
        viewModelScope.launch {
            contactsState.collect { state ->
                if (state is UiState.Success) {
                    fetchMissingPeerProfiles(state.data.map { it.contactUid })
                }
            }
        }
        // Scheduled message & reminder dispatcher loop
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                val now = System.currentTimeMillis()
                val due = _scheduledMessages.value.filter { it.scheduledAtMs <= now }
                if (due.isNotEmpty()) {
                    val remaining = _scheduledMessages.value.filter { it.scheduledAtMs > now }
                    _scheduledMessages.value = remaining
                    val chats = (chatsState.value as? UiState.Success)?.data.orEmpty()
                    val myName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Me"
                    due.forEach { item ->
                        val chat = chats.firstOrNull { it.id == item.chatId }
                        if (chat != null) {
                            chatRepo.sendMessage(chat = chat, senderName = myName, text = item.text)
                        }
                    }
                }
                val dueRem = _reminders.value.filter { it.remindAtMs <= now }
                if (dueRem.isNotEmpty()) {
                    _reminders.value = _reminders.value.filter { it.remindAtMs > now }
                    _statusMessage.value = "Reminder: ${dueRem.first().messagePreview}"
                }
            }
        }
    }

    private fun fetchMissingPeerProfiles(uids: List<String>) {
        val current = _peerProfiles.value
        val missing = uids.filter { it.isNotBlank() && !current.containsKey(it) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val loaded = current.toMutableMap()
            missing.take(25).forEach { uid ->
                profileRepo.getUserProfile(uid)?.let { loaded[uid] = it }
            }
            _peerProfiles.value = loaded
        }
    }

    fun setFilter(filter: ChatFilter) { _selectedFilter.value = filter }
    fun setFolder(folder: String) { _selectedFolder.value = folder }
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun clearStatusMessage() { _statusMessage.value = null }
    fun postStatusMessage(msg: String) { _statusMessage.value = msg }
    fun unlockApp() { _appUnlocked.value = true }

    fun scheduleMessage(chatId: String, chatTitle: String, text: String, delayMinutes: Int) {
        if (text.isBlank()) return
        val item = ScheduledMessageItem(
            id = UUID.randomUUID().toString(),
            chatId = chatId,
            chatTitle = chatTitle,
            text = text,
            scheduledAtMs = System.currentTimeMillis() + delayMinutes * 60_000L
        )
        _scheduledMessages.value = _scheduledMessages.value + item
        _statusMessage.value = "Message scheduled for $delayMinutes min from now"
    }

    fun addReminder(chatId: String, preview: String, delayMinutes: Int) {
        val item = MessageReminderItem(
            id = UUID.randomUUID().toString(),
            chatId = chatId,
            messagePreview = preview.take(80),
            remindAtMs = System.currentTimeMillis() + delayMinutes * 60_000L
        )
        _reminders.value = _reminders.value + item
        _statusMessage.value = "Reminder set for $delayMinutes min"
    }

    fun saveProfile(
        displayName: String,
        username: String,
        about: String,
        phoneNumber: String,
        photoUri: Uri?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = profileRepo.saveUserProfile(displayName, username, about, phoneNumber, photoUri)
            res.onSuccess {
                _statusMessage.value = "Profile saved"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun openOrCreateDirectChat(otherUid: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val res = chatRepo.createOrGetDirectChat(otherUid)
            res.onSuccess { chat -> onReady(chat.id) }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not open chat" }
        }
    }

    fun createGroup(
        title: String,
        description: String,
        memberUids: List<String>,
        photoUri: Uri?,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = chatRepo.createGroupChat(title, description, memberUids, photoUri)
            res.onSuccess { onCreated(it.id) }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Group creation failed" }
        }
    }

    fun createCommunity(name: String, description: String, memberUids: List<String>, groupIds: List<String>) {
        viewModelScope.launch {
            val res = socialRepo.createCommunity(name, description, memberUids, groupIds, chatRepo)
            res.onSuccess { _statusMessage.value = "Community '$name' created" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to create community" }
        }
    }

    fun postStatus(mediaType: String, text: String, bgHex: String, mediaUri: Uri?) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        val contacts = (contactsState.value as? UiState.Success)?.data.orEmpty().map { it.contactUid }
        viewModelScope.launch {
            val res = socialRepo.postStatus(
                ownerName = profile.displayName,
                ownerPhotoUrl = profile.photoUrl,
                mediaType = mediaType,
                textContent = text,
                bgColorHex = bgHex,
                mediaUri = mediaUri,
                contactUids = contacts
            )
            res.onSuccess { _statusMessage.value = "Status published (24h)" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Status upload failed" }
        }
    }

    fun respondToRequest(req: FriendRequest, accept: Boolean) {
        viewModelScope.launch {
            val res = profileRepo.respondFriendRequest(req, accept)
            res.onSuccess {
                _statusMessage.value = if (accept) "Connection accepted" else "Request declined"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update request"
            }
        }
    }

    fun startCall(
        calleeUid: String,
        calleeName: String,
        calleePhotoUrl: String,
        callType: String,
        onReady: (String) -> Unit
    ) {
        val myProfile = (myProfileState.value as? UiState.Success)?.data
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        viewModelScope.launch {
            val res = socialRepo.createCallSession(
                callId = callId,
                callerName = myProfile?.displayName ?: "THE98 User",
                callerPhotoUrl = myProfile?.photoUrl ?: "",
                calleeUid = calleeUid,
                calleeName = calleeName,
                calleePhotoUrl = calleePhotoUrl,
                callType = callType
            )
            res.onSuccess { onReady(callId) }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to start call" }
        }
    }

    fun declineIncomingCall(callId: String) {
        viewModelScope.launch {
            socialRepo.updateCallSdpOrStatus(callId, mapOf("status" to "DECLINED"))
        }
    }

    fun clearCallHistory() {
        val calls = (callsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            socialRepo.clearCallHistory(calls)
                .onSuccess { _statusMessage.value = "Call history cleared" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to clear call history" }
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}
