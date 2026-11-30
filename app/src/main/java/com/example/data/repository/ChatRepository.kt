package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ChatUserPrefs
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID

sealed interface MediaUploadProgress {
    data class InProgress(val fraction: Float) : MediaUploadProgress
    data class Success(val downloadUrl: String, val sizeBytes: Long) : MediaUploadProgress
    data class Failed(val error: String) : MediaUploadProgress
}

class ChatRepository(
    private val db: FirebaseFirestore,
    private val context: Context
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
        context.applicationContext
    )

    private val auth = Firebase.auth
    private val storage = Firebase.storage

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeChatPrefs(uid: String): Flow<Map<String, ChatUserPrefs>> = flow {
        val path = "users/$uid/chat_prefs"
        emitAll(
            db.collection("users").document(uid).collection("chat_prefs").snapshots()
                .map { snap ->
                    snap.toObjects(ChatUserPrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.chatId.ifBlank { it.id } }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp.now() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createOrGetDirectChat(otherUid: String): Result<ChatThread> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val sorted = listOf(uid, otherUid).sorted()
        val chatId = "${sorted[0]}_${sorted[1]}"
        return try {
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(existing ?: ChatThread(id = chatId, memberUids = sorted))
            }
            val payload = mapOf(
                "chatType" to "DIRECT",
                "title" to "",
                "description" to "",
                "photoUrl" to "",
                "creatorUid" to uid,
                "memberUids" to sorted,
                "adminUids" to sorted,
                "typingUids" to emptyList<String>(),
                "lastMessageText" to "",
                "lastMessageType" to "TEXT",
                "lastMessageSenderUid" to "",
                "lastMessageStatus" to "SENT",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(created ?: ChatThread(id = chatId, memberUids = sorted))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        description: String,
        memberUids: List<String>,
        photoUri: Uri? = null,
        communityId: String = "",
        announcementsOnly: Boolean = false
    ): Result<ChatThread> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        val allMembers = (memberUids + uid).distinct().take(100)
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            var photoUrl = ""
            if (photoUri != null) {
                val ref = storage.reference.child("group_icons/$uid/${chatId}.jpg")
                ref.putFile(photoUri).await()
                photoUrl = ref.downloadUrl.await().toString()
            }
            val inviteCode = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
            val payload = mapOf(
                "chatType" to if (announcementsOnly) "ANNOUNCEMENT" else "GROUP",
                "title" to cleanTitle,
                "description" to description.trim().take(500),
                "photoUrl" to photoUrl,
                "creatorUid" to uid,
                "memberUids" to allMembers,
                "adminUids" to listOf(uid),
                "typingUids" to emptyList<String>(),
                "communityId" to communityId,
                "inviteCode" to inviteCode,
                "announcementsOnly" to announcementsOnly,
                "lastMessageText" to "Group created",
                "lastMessageType" to "SYSTEM",
                "lastMessageSenderUid" to uid,
                "lastMessageStatus" to "READ",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("chats").document(chatId).set(payload).await()
            val created = db.collection("chats").document(chatId).get().await()
                .toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(created ?: ChatThread(id = chatId, title = cleanTitle, memberUids = allMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        messageType: String = "TEXT",
        text: String = "",
        mediaUrl: String = "",
        mediaName: String = "",
        mediaSizeBytes: Long = 0L,
        mediaDurationMs: Long = 0L,
        replyTo: ChatMessage? = null,
        forwarded: Boolean = false,
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        eventTitle: String = "",
        eventLocation: String = "",
        eventTimeMs: Long = 0L,
        locationLat: Double? = null,
        locationLng: Double? = null,
        contactSharedName: String = "",
        contactSharedId: String = "",
        disappearingSeconds: Long = 0L
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val chatId = chat.id
        if (chatId.isBlank()) return Result.failure(IllegalArgumentException("Invalid chat ID."))
        return try {
            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            val expiresAtMs = if (disappearingSeconds > 0L) {
                System.currentTimeMillis() + disappearingSeconds * 1000L
            } else 0L

            val payload = mutableMapOf<String, Any?>(
                "chatId" to chatId,
                "senderUid" to uid,
                "senderName" to senderName.take(80),
                "memberUids" to chat.memberUids,
                "messageType" to messageType,
                "text" to text.take(4000),
                "mediaUrl" to mediaUrl.takeIf { it.isNotBlank() },
                "mediaName" to mediaName.takeIf { it.isNotBlank() },
                "mediaSizeBytes" to mediaSizeBytes,
                "mediaDurationMs" to mediaDurationMs,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() },
                "replyToSenderName" to replyTo?.senderName?.takeIf { it.isNotBlank() },
                "replyToPreview" to replyTo?.let { it.text.ifBlank { "[${it.messageType}]" }.take(120) },
                "forwarded" to forwarded,
                "edited" to false,
                "deletedForEveryone" to false,
                "pinned" to false,
                "status" to "SENT",
                "deliveredToUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "deletedForUids" to emptyList<String>(),
                "starredByUids" to emptyList<String>(),
                "pollQuestion" to pollQuestion.takeIf { it.isNotBlank() },
                "pollOptions" to pollOptions.takeIf { it.isNotEmpty() },
                "eventTitle" to eventTitle.takeIf { it.isNotBlank() },
                "eventLocation" to eventLocation.takeIf { it.isNotBlank() },
                "eventTimeMs" to eventTimeMs.takeIf { it > 0L },
                "locationLat" to locationLat,
                "locationLng" to locationLng,
                "contactSharedName" to contactSharedName.takeIf { it.isNotBlank() },
                "contactSharedId" to contactSharedId.takeIf { it.isNotBlank() },
                "expiresAtMs" to expiresAtMs.takeIf { it > 0L },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()

            val previewText = when (messageType) {
                "IMAGE" -> "Photo"
                "VIDEO" -> "Video"
                "VOICE" -> "Voice message"
                "AUDIO" -> "Audio"
                "DOCUMENT" -> mediaName.ifBlank { "Document" }
                "LOCATION" -> "Shared location"
                "CONTACT" -> "Contact: $contactSharedName"
                "POLL" -> "Poll: $pollQuestion"
                "EVENT" -> "Event: $eventTitle"
                else -> text.take(120)
            }
            db.collection("chats").document(chatId).update(
                mapOf(
                    "lastMessageText" to previewText.take(500),
                    "lastMessageType" to messageType,
                    "lastMessageSenderUid" to uid,
                    "lastMessageStatus" to "SENT",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    fun uploadChatMedia(chatId: String, uri: Uri?, file: File?, fileName: String): Flow<MediaUploadProgress> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(MediaUploadProgress.Failed("Not signed in."))
            close()
            return@callbackFlow
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val ref = storage.reference.child("chat_media/$chatId/$uid/${System.currentTimeMillis()}_$safeName")
        val uploadTask = when {
            file != null -> ref.putFile(Uri.fromFile(file))
            uri != null -> ref.putFile(uri)
            else -> {
                trySend(MediaUploadProgress.Failed("No media file selected."))
                close()
                return@callbackFlow
            }
        }
        uploadTask.addOnProgressListener { snap ->
            val total = snap.totalByteCount.coerceAtLeast(1L)
            trySend(MediaUploadProgress.InProgress(snap.bytesTransferred.toFloat() / total.toFloat()))
        }.addOnSuccessListener { snap ->
            val size = snap.metadata?.sizeBytes ?: 0L
            ref.downloadUrl.addOnSuccessListener { url ->
                trySend(MediaUploadProgress.Success(url.toString(), size))
                close()
            }.addOnFailureListener { err ->
                trySend(MediaUploadProgress.Failed(err.localizedMessage ?: "Failed to resolve media URL."))
                close()
            }
        }.addOnFailureListener { err ->
            trySend(MediaUploadProgress.Failed(err.localizedMessage ?: "Upload failed. Check Storage setup."))
            close()
        }
        awaitClose { uploadTask.cancel() }
    }

    suspend fun markMessagesRead(chat: ChatThread, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val incoming = messages.filter { it.senderUid != uid && (!it.readByUids.contains(uid) || !it.deliveredToUids.contains(uid)) }
        if (incoming.isEmpty()) return
        try {
            val batch = db.batch()
            incoming.takeLast(30).forEach { msg ->
                val ref = db.collection("chats").document(chat.id).collection("messages").document(msg.id)
                val newDelivered = (msg.deliveredToUids + uid).distinct()
                val newRead = if (readReceiptsEnabled) (msg.readByUids + uid).distinct() else msg.readByUids
                val newStatus = if (readReceiptsEnabled) "READ" else "DELIVERED"
                batch.update(
                    ref,
                    mapOf(
                        "deliveredToUids" to newDelivered,
                        "readByUids" to newRead,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (chat.lastMessageSenderUid != uid && readReceiptsEnabled) {
                batch.update(
                    db.collection("chats").document(chat.id),
                    mapOf("lastMessageStatus" to "READ", "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
        } catch (_: Exception) {
        }
    }

    suspend fun setTyping(chat: ChatThread, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val updated = if (typing) (chat.typingUids + uid).distinct() else chat.typingUids.filter { it != uid }
            if (updated != chat.typingUids) {
                db.collection("chats").document(chat.id).update(
                    mapOf("typingUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId).update(
                mapOf(
                    "text" to newText.trim().take(4000),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForMe(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val updated = (message.deletedForUids + uid).distinct()
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf("deletedForUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (message.senderUid != uid) return Result.failure(IllegalAccessException("Only sender can delete for everyone."))
        val createdMs = message.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        if (System.currentTimeMillis() - createdMs > 48 * 3600 * 1000L) {
            return Result.failure(IllegalStateException("Delete for everyone window (48h) expired."))
        }
        return try {
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf(
                    "text" to "",
                    "deletedForEveryone" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val entries = message.reactionSummary.split(",")
                .filter { it.contains(":") }
                .associate {
                    val parts = it.split(":")
                    parts[0] to parts.getOrElse(1) { "" }
                }.toMutableMap()
            if (entries[uid] == emoji) entries.remove(uid) else entries[uid] = emoji
            val summary = entries.entries.joinToString(",") { "${it.key}:${it.value}" }
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf("reactionSummary" to summary, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val updated = if (message.starredByUids.contains(uid)) {
                message.starredByUids - uid
            } else {
                (message.starredByUids + uid).distinct()
            }
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf("starredByUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(chatId: String, message: ChatMessage): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf("pinned" to !message.pinned, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val votes = message.pollVotes.split(",")
                .filter { it.contains(":") }
                .associate {
                    val p = it.split(":")
                    p[0] to p.getOrElse(1) { "0" }
                }.toMutableMap()
            votes[uid] = optionIndex.toString()
            val encoded = votes.entries.joinToString(",") { "${it.key}:${it.value}" }
            db.collection("chats").document(chatId).collection("messages").document(message.id).update(
                mapOf("pollVotes" to encoded, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun saveTranslation(chatId: String, messageId: String, translated: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId).update(
                mapOf("translatedText" to translated.take(4000), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateChatPrefs(chatId: String, updates: Map<String, Any>): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val ref = db.collection("users").document(uid).collection("chat_prefs").document(chatId)
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (ref.get().await().exists()) {
                ref.update(payload).await()
            } else {
                payload["userId"] = uid
                payload["chatId"] = chatId
                ref.set(payload, SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/chat_prefs/$chatId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupDetails(chatId: String, title: String, description: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "title" to title.trim().take(100),
                    "description" to description.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupMembers(chat: ChatThread, newMembers: List<String>, newAdmins: List<String>): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "memberUids" to newMembers.distinct().take(100),
                    "adminUids" to newAdmins.distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(chat: ChatThread): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "memberUids" to chat.memberUids.filter { it != uid },
                    "adminUids" to chat.adminUids.filter { it != uid },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId")
            Result.failure(e)
        }
    }
}
