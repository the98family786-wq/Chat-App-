package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    FAVOURITES("Favourites"),
    GROUPS("Groups"),
    ARCHIVED("Archived")
}

enum class MessageType {
    TEXT, IMAGE, VIDEO, DOCUMENT, AUDIO, VOICE, CONTACT, LOCATION, POLL, EVENT, SYSTEM;
    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class MessageDeliveryStatus {
    SENT, DELIVERED, READ;
    companion object {
        fun fromRaw(raw: String?): MessageDeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

enum class PrivacyLevel(val label: String) {
    EVERYONE("Everyone"),
    CONTACTS("My Contacts"),
    NOBODY("Nobody");
    companion object {
        fun fromRaw(raw: String?): PrivacyLevel =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val the98Id: String = "",
    val username: String = "",
    val displayName: String = "",
    val about: String = "Hey there! I am using THE98 CHAT.",
    val photoUrl: String = "",
    val online: Boolean = false,
    val lastSeen: Timestamp? = null,
    val privacyLastSeen: String = "EVERYONE",
    val privacyPhoto: String = "EVERYONE",
    val privacyAbout: String = "EVERYONE",
    val privacyStatus: String = "CONTACTS",
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = "SYSTEM",
    val darkStartHour: Long = 20L,
    val darkEndHour: Long = 7L,
    val accentColorHex: String = "#00A884",
    val defaultWallpaper: String = "doodle_dark",
    val fontSizeScale: String = "MEDIUM",
    val enterIsSend: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val mediaCompression: String = "AUTO",
    val messageNotifications: Boolean = true,
    val groupNotifications: Boolean = true,
    val callNotifications: Boolean = true,
    val notificationPreviews: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val messageTone: String = "Default",
    val groupTone: String = "Default",
    val turnServerUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contactUid: String = "",
    val the98Id: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val about: String = "",
    val favourite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val chatType: String = "DIRECT",
    val title: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val typingUids: List<String> = emptyList(),
    val communityId: String = "",
    val inviteCode: String = "",
    val announcementsOnly: Boolean = false,
    val lastMessageText: String = "",
    val lastMessageType: String = "TEXT",
    val lastMessageSenderUid: String = "",
    val lastMessageStatus: String = "SENT",
    val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatUserPrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chatId: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    val markedUnread: Boolean = false,
    val unreadCount: Long = 0L,
    val folder: String = "All",
    val wallpaperId: String = "default",
    val accentHex: String = "#00A884",
    val draftText: String = "",
    val disappearingSeconds: Long = 0L,
    val clearedAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val text: String = "",
    val translatedText: String = "",
    val mediaUrl: String = "",
    val mediaName: String = "",
    val mediaSizeBytes: Long = 0L,
    val mediaDurationMs: Long = 0L,
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToPreview: String = "",
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val pinned: Boolean = false,
    val status: String = "SENT",
    val deliveredToUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val deletedForUids: List<String> = emptyList(),
    val starredByUids: List<String> = emptyList(),
    val reactionSummary: String = "",
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: String = "",
    val eventTitle: String = "",
    val eventLocation: String = "",
    val eventTimeMs: Long = 0L,
    val locationLat: Double = 0.0,
    val locationLng: Double = 0.0,
    val contactSharedName: String = "",
    val contactSharedId: String = "",
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Community(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val announcementChatId: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val groupIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromUsername: String = "",
    val fromThe98Id: String = "",
    val fromPhotoUrl: String = "",
    val toName: String = "",
    val status: String = "PENDING",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerPhotoUrl: String = "",
    val mediaType: String = "TEXT",
    val textContent: String = "",
    val bgColorHex: String = "#008069",
    val mediaUrl: String = "",
    val visibleToUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val calleeUid: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String = "",
    val calleeName: String = "",
    val calleePhotoUrl: String = "",
    val callType: String = "AUDIO",
    val status: String = "RINGING",
    val participantUids: List<String> = emptyList(),
    val offerSdp: String = "",
    val answerSdp: String = "",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceRegistration(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val fcmToken: String = "",
    val platform: String = "Android",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ScheduledMessageItem(
    val id: String,
    val chatId: String,
    val chatTitle: String,
    val text: String,
    val scheduledAtMs: Long
)

data class MessageReminderItem(
    val id: String,
    val chatId: String,
    val messagePreview: String,
    val remindAtMs: Long
)
