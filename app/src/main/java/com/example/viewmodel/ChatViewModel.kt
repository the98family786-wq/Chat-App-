package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.repository.AiTranslationRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.MediaUploadProgress
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class UploadItemState(
    val fileName: String,
    val messageType: String,
    val progress: Float,
    val error: String? = null,
    val retryUri: Uri? = null,
    val retryFile: File? = null,
    val durationMs: Long = 0L
)

class ChatViewModel(
    val chatId: String,
    val currentUserId: String,
    private val chatRepo: ChatRepository,
    private val aiRepo: AiTranslationRepository
) : ViewModel() {

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = chatRepo.observeMessages(chatId, currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { list ->
            UiState.Success(list.filter { !it.deletedForUids.contains(currentUserId) })
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load messages"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _uploadState = MutableStateFlow<UploadItemState?>(null)
    val uploadState: StateFlow<UploadItemState?> = _uploadState.asStateFlow()

    private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
    val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

    private val _translatingMessageId = MutableStateFlow<String?>(null)
    val translatingMessageId: StateFlow<String?> = _translatingMessageId.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun setReplyTo(message: ChatMessage?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun setEditing(message: ChatMessage?) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun clearError() { _actionError.value = null }
    fun clearUpload() { _uploadState.value = null }

    fun sendTextOrSaveEdit(
        chat: ChatThread,
        senderName: String,
        text: String,
        disappearingSeconds: Long
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val editing = _editingMessage.value
        if (editing != null) {
            _editingMessage.value = null
            viewModelScope.launch {
                chatRepo.editMessage(chat.id, editing.id, clean)
                    .onFailure { _actionError.value = it.localizedMessage ?: "Failed to edit message" }
            }
            return
        }
        val reply = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            chatRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = "TEXT",
                text = clean,
                replyTo = reply,
                disappearingSeconds = disappearingSeconds
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to send message" }
            chatRepo.setTyping(chat, false)
            chatRepo.updateChatPrefs(chat.id, mapOf("draftText" to ""))
        }
    }

    fun uploadAndSendMedia(
        chat: ChatThread,
        senderName: String,
        messageType: String,
        uri: Uri?,
        file: File?,
        fileName: String,
        durationMs: Long = 0L,
        disappearingSeconds: Long = 0L
    ) {
        viewModelScope.launch {
            _uploadState.value = UploadItemState(
                fileName = fileName,
                messageType = messageType,
                progress = 0f,
                retryUri = uri,
                retryFile = file,
                durationMs = durationMs
            )
            chatRepo.uploadChatMedia(chat.id, uri, file, fileName).collect { progress ->
                when (progress) {
                    is MediaUploadProgress.InProgress -> {
                        _uploadState.value = _uploadState.value?.copy(progress = progress.fraction, error = null)
                    }
                    is MediaUploadProgress.Success -> {
                        _uploadState.value = null
                        chatRepo.sendMessage(
                            chat = chat,
                            senderName = senderName,
                            messageType = messageType,
                            mediaUrl = progress.downloadUrl,
                            mediaName = fileName,
                            mediaSizeBytes = progress.sizeBytes,
                            mediaDurationMs = durationMs,
                            disappearingSeconds = disappearingSeconds
                        ).onFailure {
                            _actionError.value = it.localizedMessage ?: "Failed to deliver media message"
                        }
                    }
                    is MediaUploadProgress.Failed -> {
                        _uploadState.value = _uploadState.value?.copy(error = progress.error)
                    }
                }
            }
        }
    }

    fun retryLastUpload(chat: ChatThread, senderName: String, disappearingSeconds: Long) {
        val last = _uploadState.value ?: return
        uploadAndSendMedia(
            chat = chat,
            senderName = senderName,
            messageType = last.messageType,
            uri = last.retryUri,
            file = last.retryFile,
            fileName = last.fileName,
            durationMs = last.durationMs,
            disappearingSeconds = disappearingSeconds
        )
    }

    fun sendPoll(chat: ChatThread, senderName: String, question: String, options: List<String>) {
        if (question.isBlank() || options.size < 2) return
        viewModelScope.launch {
            chatRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = "POLL",
                pollQuestion = question.trim(),
                pollOptions = options.map { it.trim() }.filter { it.isNotBlank() }.take(10)
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to create poll" }
        }
    }

    fun sendEvent(chat: ChatThread, senderName: String, title: String, location: String, timeMs: Long) {
        if (title.isBlank()) return
        viewModelScope.launch {
            chatRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = "EVENT",
                eventTitle = title.trim(),
                eventLocation = location.trim(),
                eventTimeMs = timeMs
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to create event" }
        }
    }

    fun sendLocation(chat: ChatThread, senderName: String, lat: Double, lng: Double) {
        viewModelScope.launch {
            chatRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = "LOCATION",
                text = "Pinned Location ($lat, $lng)",
                locationLat = lat,
                locationLng = lng
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to share location" }
        }
    }

    fun sendContactCard(chat: ChatThread, senderName: String, contactName: String, contactId: String) {
        viewModelScope.launch {
            chatRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                messageType = "CONTACT",
                contactSharedName = contactName,
                contactSharedId = contactId
            ).onFailure { _actionError.value = it.localizedMessage ?: "Failed to share contact" }
        }
    }

    fun translateMessage(message: ChatMessage, targetLanguage: String) {
        if (message.text.isBlank()) return
        viewModelScope.launch {
            _translatingMessageId.value = message.id
            val res = aiRepo.translateMessage(message.text, targetLanguage)
            res.onSuccess { translated ->
                chatRepo.saveTranslation(chatId, message.id, translated)
            }.onFailure {
                _actionError.value = it.localizedMessage ?: "AI translation failed"
            }
            _translatingMessageId.value = null
        }
    }

    fun refreshSmartReplies(messages: List<ChatMessage>) {
        val recent = messages.takeLast(5).joinToString("\n") { "${it.senderName}: ${it.text}" }
        if (recent.isBlank()) return
        viewModelScope.launch {
            aiRepo.suggestSmartReplies(recent).onSuccess {
                _smartReplies.value = it
            }
        }
    }

    fun markVisibleRead(chat: ChatThread, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            chatRepo.markMessagesRead(chat, messages, readReceiptsEnabled)
            chatRepo.updateChatPrefs(chat.id, mapOf("unreadCount" to 0L, "markedUnread" to false))
        }
    }
}
