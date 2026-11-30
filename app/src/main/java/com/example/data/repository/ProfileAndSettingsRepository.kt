package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ContactEntry
import com.example.data.model.DeviceRegistration
import com.example.data.model.FriendRequest
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.messaging
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileAndSettingsRepository(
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

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePrivateInfo(uid: String): Flow<UserPrivateInfo?> = flow {
        val path = "users/$uid/private/info"
        emitAll(
            db.collection("users").document(uid).collection("private").document("info").snapshots()
                .map { it.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeSettings(uid: String): Flow<UserSettings> = flow {
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("preferences").snapshots()
                .map { snap ->
                    snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(userId = uid)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeContacts(uid: String): Flow<List<ContactEntry>> = flow {
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users").document(uid).collection("contacts").snapshots()
                .map { snap ->
                    snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBlockedUsers(uid: String): Flow<List<ContactEntry>> = flow {
        val path = "users/$uid/blocked_users"
        emitAll(
            db.collection("users").document(uid).collection("blocked_users").snapshots()
                .map { snap -> snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDevices(uid: String): Flow<List<DeviceRegistration>> = flow {
        val path = "users/$uid/devices"
        emitAll(
            db.collection("users").document(uid).collection("devices").snapshots()
                .map { snap -> snap.toObjects(DeviceRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        displayName: String,
        username: String,
        about: String,
        phoneNumber: String,
        photoUri: Uri?
    ): Result<UserProfile> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "")
        if (cleanUsername.length < 3 || displayName.isBlank()) {
            return Result.failure(IllegalArgumentException("Display name and a 3+ character username are required."))
        }
        return try {
            val existingSnap = db.collection("users").document(uid).get().await()
            val existing = existingSnap.toObject(UserProfile::class.java)

            // Ensure username isn't claimed by another UID
            val usernameDoc = db.collection("usernames").document(cleanUsername).get().await()
            if (usernameDoc.exists() && usernameDoc.getString("uid") != uid) {
                return Result.failure(IllegalStateException("Username @$cleanUsername is already taken."))
            }

            var finalPhotoUrl = existing?.photoUrl ?: (auth.currentUser?.photoUrl?.toString() ?: "")
            if (photoUri != null) {
                val ref = storage.reference.child("avatars/$uid/avatar_${System.currentTimeMillis()}.jpg")
                ref.putFile(photoUri).await()
                finalPhotoUrl = ref.downloadUrl.await().toString()
            }

            val the98Id = existing?.the98Id?.takeIf { it.isNotBlank() }
                ?: "THE98-${uid.take(4).uppercase()}${(1000..9999).random()}"

            if (existing == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "the98Id" to the98Id,
                    "username" to cleanUsername,
                    "displayName" to displayName.trim().take(60),
                    "about" to about.trim().take(200),
                    "photoUrl" to finalPhotoUrl,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "privacyLastSeen" to "EVERYONE",
                    "privacyPhoto" to "EVERYONE",
                    "privacyAbout" to "EVERYONE",
                    "privacyStatus" to "CONTACTS",
                    "readReceiptsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(uid).set(payload).await()
            } else {
                db.collection("users").document(uid).update(
                    mapOf(
                        "username" to cleanUsername,
                        "displayName" to displayName.trim().take(60),
                        "about" to about.trim().take(200),
                        "photoUrl" to finalPhotoUrl,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val lookupPayload = mapOf(
                "uid" to uid,
                "the98Id" to the98Id,
                "displayName" to displayName.trim().take(60),
                "photoUrl" to finalPhotoUrl,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!usernameDoc.exists()) {
                db.collection("usernames").document(cleanUsername).set(lookupPayload).await()
            } else {
                db.collection("usernames").document(cleanUsername).update(
                    mapOf("displayName" to displayName.trim().take(60), "photoUrl" to finalPhotoUrl)
                ).await()
            }

            val idDoc = db.collection("the98ids").document(the98Id).get().await()
            if (!idDoc.exists()) {
                db.collection("the98ids").document(the98Id).set(lookupPayload).await()
            }

            // Save private PII info
            val privateRef = db.collection("users").document(uid).collection("private").document("info")
            val privSnap = privateRef.get().await()
            if (!privSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "phoneNumber" to phoneNumber.trim().take(32),
                        "email" to (auth.currentUser?.email ?: ""),
                        "appLockEnabled" to false,
                        "biometricEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (phoneNumber.isNotBlank()) {
                privateRef.update(
                    mapOf(
                        "phoneNumber" to phoneNumber.trim().take(32),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Ensure default settings doc exists
            val settingsRef = db.collection("users").document(uid).collection("settings").document("preferences")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(
                    mapOf(
                        "userId" to uid,
                        "themeMode" to "SYSTEM",
                        "darkStartHour" to 20L,
                        "darkEndHour" to 7L,
                        "accentColorHex" to "#00A884",
                        "defaultWallpaper" to "doodle_dark",
                        "fontSizeScale" to "MEDIUM",
                        "enterIsSend" to false,
                        "dataSaverEnabled" to false,
                        "mediaCompression" to "AUTO",
                        "messageNotifications" to true,
                        "groupNotifications" to true,
                        "callNotifications" to true,
                        "notificationPreviews" to true,
                        "vibrationEnabled" to true,
                        "messageTone" to "Default",
                        "groupTone" to "Default",
                        "turnServerUrl" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            registerCurrentDevice(uid)
            val updatedSnap = db.collection("users").document(uid).get().await()
            Result.success(updatedSnap.toObject(UserProfile::class.java) ?: UserProfile(userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun registerCurrentDevice(uid: String) {
        try {
            val token = try {
                Firebase.messaging.token.await()
            } catch (_: Exception) {
                "fcm_unavailable"
            }
            val deviceId = "${Build.MANUFACTURER}_${Build.MODEL}".replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val ref = db.collection("users").document(uid).collection("devices").document(deviceId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}",
                        "fcmToken" to token,
                        "platform" to "Android ${Build.VERSION.RELEASE}",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun updatePresence(online: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val docRef = db.collection("users").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun updatePrivacy(
        lastSeen: String,
        photo: String,
        about: String,
        status: String,
        readReceipts: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "privacyLastSeen" to lastSeen,
                    "privacyPhoto" to photo,
                    "privacyAbout" to about,
                    "privacyStatus" to status,
                    "readReceiptsEnabled" to readReceipts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateSettings(updates: Map<String, Any>): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val ref = db.collection("users").document(uid).collection("settings").document("preferences")
            val mutable = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (ref.get().await().exists()) {
                ref.update(mutable).await()
            } else {
                mutable["userId"] = uid
                mutable["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutable, SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/settings/preferences")
            Result.failure(e)
        }
    }

    suspend fun updateAppLock(enabled: Boolean, biometric: Boolean, pinHash: String? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val payload = mutableMapOf<String, Any>(
                "appLockEnabled" to enabled,
                "biometricEnabled" to biometric,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pinHash != null) payload["pinHash"] = pinHash
            db.collection("users").document(uid).collection("private").document("info")
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/private/info")
            Result.failure(e)
        }
    }

    suspend fun findUserByHandle(query: String): Result<UserProfile?> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return Result.success(null)
        return try {
            val targetUid: String? = when {
                trimmed.uppercase().startsWith("THE98-") -> {
                    db.collection("the98ids").document(trimmed.uppercase()).get().await().getString("uid")
                }
                trimmed.startsWith("@") -> {
                    db.collection("usernames").document(trimmed.removePrefix("@").lowercase()).get().await().getString("uid")
                }
                else -> {
                    db.collection("usernames").document(trimmed.lowercase()).get().await().getString("uid")
                        ?: db.collection("the98ids").document(trimmed.uppercase()).get().await().getString("uid")
                        ?: trimmed
                }
            }
            if (targetUid.isNullOrBlank()) return Result.success(null)
            val snap = db.collection("users").document(targetUid).get().await()
            Result.success(snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users")
            Result.failure(e)
        }
    }

    suspend fun getUserProfile(uid: String): UserProfile? {
        return try {
            db.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun sendFriendRequest(targetUser: UserProfile, myProfile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (targetUser.userId == uid) return Result.failure(IllegalArgumentException("Cannot add yourself."))
        return try {
            val reqId = "${uid}_${targetUser.userId}"
            db.collection("friend_requests").document(reqId).set(
                mapOf(
                    "fromUid" to uid,
                    "toUid" to targetUser.userId,
                    "fromName" to myProfile.displayName,
                    "fromUsername" to myProfile.username,
                    "fromThe98Id" to myProfile.the98Id,
                    "fromPhotoUrl" to myProfile.photoUrl,
                    "toName" to targetUser.displayName,
                    "status" to "PENDING",
                    "participantUids" to listOf(uid, targetUser.userId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "friend_requests")
            Result.failure(e)
        }
    }

    suspend fun respondFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("friend_requests").document(request.id).update(
                mapOf(
                    "status" to if (accept) "ACCEPTED" else "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (accept) {
                addContact(
                    contactUid = request.fromUid,
                    displayName = request.fromName.ifBlank { "THE98 User" },
                    username = request.fromUsername,
                    the98Id = request.fromThe98Id,
                    photoUrl = request.fromPhotoUrl
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "friend_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun addContact(
        contactUid: String,
        displayName: String,
        username: String,
        the98Id: String,
        photoUrl: String,
        about: String = ""
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("contacts").document(contactUid).set(
                mapOf(
                    "userId" to uid,
                    "contactUid" to contactUid,
                    "displayName" to displayName.take(60),
                    "username" to username.take(32),
                    "the98Id" to the98Id.take(32),
                    "photoUrl" to photoUrl.take(1000),
                    "about" to about.take(200),
                    "favourite" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun toggleFavouriteContact(contactUid: String, favourite: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("contacts").document(contactUid)
                .update(mapOf("favourite" to favourite, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String, displayName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("blocked_users").document(targetUid).set(
                mapOf(
                    "userId" to uid,
                    "contactUid" to targetUid,
                    "displayName" to displayName.ifBlank { "Blocked User" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/blocked_users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("blocked_users").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/blocked_users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("reports").document().set(
                mapOf(
                    "reporterUid" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to targetType,
                    "reason" to reason.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun removeDevice(deviceId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("devices").document(deviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/devices/$deviceId")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("private").document("info").delete().await()
            db.collection("users").document(uid).collection("settings").document("preferences").delete().await()
            db.collection("users").document(uid).delete().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
