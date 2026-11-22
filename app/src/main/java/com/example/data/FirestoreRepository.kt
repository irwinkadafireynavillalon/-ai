package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val email: String? = null,
    val displayName: String? = null,
    val darkMode: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val floatingButtonEnabled: Boolean = false,
    val highThinkingEnabled: Boolean = false,
    val masterSecretCode: String = "*#007#*",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "GEMINI",
    val text: String = "",
    val hasImage: Boolean = false,
    val videoUri: String? = null,
    val modelUsed: String? = null,
    val highThinking: Boolean = false,
    val autoExecutedAction: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toChatMessage(): ChatMessage {
        val parsedSender = enumValues<MessageSender>().firstOrNull { it.name == sender } ?: MessageSender.GEMINI
        val parsedAction = autoExecutedAction?.let { actionStr ->
            enumValues<ActionType>().firstOrNull { it.name == actionStr }
        }
        return ChatMessage(
            id = id.ifBlank { java.util.UUID.randomUUID().toString() },
            sender = parsedSender,
            text = text,
            imageBase64 = null,
            videoUri = videoUri,
            timestamp = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            modelUsed = modelUsed,
            isHighThinking = highThinking,
            autoExecutedAction = parsedAction
        )
    }
}

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a Firestore.")
    }

    suspend fun syncUserProfile(
        email: String?,
        displayName: String?,
        prefs: SecurityPreferences
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email?.take(256),
                    "displayName" to displayName?.take(128),
                    "darkMode" to prefs.isDarkMode,
                    "biometricLockEnabled" to prefs.isBiometricLockEnabled,
                    "floatingButtonEnabled" to prefs.isFloatingButtonEnabled,
                    "highThinkingEnabled" to prefs.isHighThinkingEnabled,
                    "masterSecretCode" to prefs.masterSecretCode.ifBlank { "*#007#*" }.take(32),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "email" to email?.take(256),
                    "displayName" to displayName?.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        darkMode: Boolean? = null,
        biometricLockEnabled: Boolean? = null,
        floatingButtonEnabled: Boolean? = null,
        highThinkingEnabled: Boolean? = null,
        masterSecretCode: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            darkMode?.let { updates["darkMode"] = it }
            biometricLockEnabled?.let { updates["biometricLockEnabled"] = it }
            floatingButtonEnabled?.let { updates["floatingButtonEnabled"] = it }
            highThinkingEnabled?.let { updates["highThinkingEnabled"] = it }
            masterSecretCode?.takeIf { it.length in 3..32 }?.let { updates["masterSecretCode"] = it }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/messages"
        emitAll(
            db.collection("users").document(uid).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toChatMessage() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveMessage(msg: ChatMessage): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages/${msg.id}"
        return try {
            val uid = requireUserId()
            val safeId = msg.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
                .ifBlank { java.util.UUID.randomUUID().toString() }
            val docRef = db.collection("users").document(uid).collection("messages").document(safeId)
            docPath = docRef.path
            val safeText = msg.text.ifBlank { "[Mensaje multimedia]" }.take(32000)
            val payload = mapOf(
                "userId" to uid,
                "sender" to msg.sender.name,
                "text" to safeText,
                "hasImage" to (!msg.imageBase64.isNullOrBlank()),
                "videoUri" to msg.videoUri?.take(1024),
                "modelUsed" to msg.modelUsed?.take(100),
                "highThinking" to msg.isHighThinking,
                "autoExecutedAction" to msg.autoExecutedAction?.name,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllMessages(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val collRef = db.collection("users").document(uid).collection("messages")
            path = collRef.path
            val docs = collRef.get().await()
            if (!docs.isEmpty) {
                val batch = db.batch()
                docs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
