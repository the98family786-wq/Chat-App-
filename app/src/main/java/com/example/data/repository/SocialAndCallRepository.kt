package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CallSession
import com.example.data.model.Community
import com.example.data.model.IceCandidateDoc
import com.example.data.model.StatusUpdate
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialAndCallRepository(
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

    // --- STATUSES (24H) ---
    fun observeStatuses(uid: String): Flow<List<StatusUpdate>> = flow {
        val path = "statuses"
        emitAll(
            db.collection("statuses")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMs > nowMs }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun postStatus(
        ownerName: String,
        ownerPhotoUrl: String,
        mediaType: String,
        textContent: String,
        bgColorHex: String,
        mediaUri: Uri?,
        contactUids: List<String>
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            var mediaUrl = ""
            if (mediaUri != null) {
                val ext = if (mediaType == "VIDEO") "mp4" else "jpg"
                val ref = storage.reference.child("statuses/$uid/${System.currentTimeMillis()}.$ext")
                ref.putFile(mediaUri).await()
                mediaUrl = ref.downloadUrl.await().toString()
            }
            val visible = (contactUids + uid).distinct().take(100)
            val expiresAtMs = System.currentTimeMillis() + 24 * 3600 * 1000L
            db.collection("statuses").document().set(
                mapOf(
                    "ownerUid" to uid,
                    "ownerName" to ownerName.take(80),
                    "ownerPhotoUrl" to ownerPhotoUrl.take(1000),
                    "mediaType" to mediaType,
                    "textContent" to textContent.trim().take(700),
                    "bgColorHex" to bgColorHex,
                    "mediaUrl" to mediaUrl,
                    "visibleToUids" to visible,
                    "viewerUids" to emptyList<String>(),
                    "expiresAtMs" to expiresAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate) {
        val uid = auth.currentUser?.uid ?: return
        if (status.ownerUid == uid || status.viewerUids.contains(uid)) return
        try {
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "viewerUids" to (status.viewerUids + uid).distinct().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    // --- COMMUNITIES ---
    fun observeCommunities(uid: String): Flow<List<Community>> = flow {
        val path = "communities"
        emitAll(
            db.collection("communities")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createCommunity(
        name: String,
        description: String,
        memberUids: List<String>,
        linkedGroupIds: List<String>,
        chatRepo: ChatRepository
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (name.isBlank()) return Result.failure(IllegalArgumentException("Community name required."))
        return try {
            val communityId = "comm_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val allMembers = (memberUids + uid).distinct().take(100)
            // Create dedicated Announcement group chat
            val annRes = chatRepo.createGroupChat(
                title = "${name.trim()} Announcements",
                description = "Community announcements",
                memberUids = allMembers,
                communityId = communityId,
                announcementsOnly = true
            )
            val announcementChatId = annRes.getOrNull()?.id ?: ""
            val inviteCode = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
            db.collection("communities").document(communityId).set(
                mapOf(
                    "ownerUid" to uid,
                    "name" to name.trim().take(100),
                    "description" to description.trim().take(500),
                    "photoUrl" to "",
                    "announcementChatId" to announcementChatId,
                    "inviteCode" to inviteCode,
                    "memberUids" to allMembers,
                    "adminUids" to listOf(uid),
                    "groupIds" to linkedGroupIds.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "communities")
            Result.failure(e)
        }
    }

    suspend fun addGroupToCommunity(community: Community, groupId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("communities").document(community.id).update(
                mapOf(
                    "groupIds" to (community.groupIds + groupId).distinct().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "communities/${community.id}")
            Result.failure(e)
        }
    }

    // --- CALL SIGNALING & HISTORY ---
    fun observeCalls(uid: String): Flow<List<CallSession>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeCallSession(callId: String): Flow<CallSession?> = flow {
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId).snapshots()
                .map { it.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeIceCandidates(callId: String, subcollection: String, uid: String): Flow<List<IceCandidateDoc>> = flow {
        val path = "calls/$callId/$subcollection"
        emitAll(
            db.collection("calls").document(callId).collection(subcollection)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createCallSession(
        callId: String,
        callerName: String,
        callerPhotoUrl: String,
        calleeUid: String,
        calleeName: String,
        calleePhotoUrl: String,
        callType: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("calls").document(callId).set(
                mapOf(
                    "callerUid" to uid,
                    "calleeUid" to calleeUid,
                    "callerName" to callerName.take(80),
                    "callerPhotoUrl" to callerPhotoUrl.take(1000),
                    "calleeName" to calleeName.take(80),
                    "calleePhotoUrl" to calleePhotoUrl.take(1000),
                    "callType" to callType,
                    "status" to "RINGING",
                    "participantUids" to listOf(uid, calleeUid),
                    "durationSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallSdpOrStatus(callId: String, updates: Map<String, Any>): Result<Unit> {
        return try {
            requireUserId()
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("calls").document(callId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        subcollection: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("calls").document(callId).collection(subcollection).document().set(
                mapOf(
                    "senderUid" to uid,
                    "participantUids" to participantUids,
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.toLong(),
                    "candidate" to candidate.take(2000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun clearCallHistory(calls: List<CallSession>): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            calls.take(50).forEach { call ->
                batch.delete(db.collection("calls").document(call.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "calls")
            Result.failure(e)
        }
    }
}
