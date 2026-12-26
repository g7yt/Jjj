package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ConversationDoc
import com.example.data.model.MessageDoc
import com.example.data.model.ProjectDoc
import com.example.data.model.ProjectFileDoc
import com.example.data.model.TemplateFileSpec
import com.example.data.model.UserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OpenForgeRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun unwrapFirestoreFailure(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    // --- User Profile & Preferences ---

    fun observeProfile(uid: String): Flow<UserProfileDoc?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreFailure(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val user = auth.currentUser
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user?.displayName?.take(120)?.ifBlank { "Developer" } ?: "Developer"),
                    "email" to user?.email?.take(254),
                    "photoUrl" to user?.photoUrl?.toString()?.take(1000),
                    "defaultModelId" to "openrouter/free",
                    "preferredCodingModelId" to "qwen/qwen-2.5-coder-32b-instruct:free",
                    "fallbackEnabled" to true,
                    "defaultSystemPrompt" to "You are OpenForge AI, a concise, accurate senior software engineer and helpful assistant.",
                    "defaultTemperature" to 0.7,
                    "defaultMaxTokens" to 2048L,
                    "themeMode" to "OBSIDIAN",
                    "favoriteModelIds" to listOf("openrouter/free", "qwen/qwen-2.5-coder-32b-instruct:free"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(updates: Map<String, Any?>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val allowed = setOf(
                "displayName", "defaultModelId", "preferredCodingModelId",
                "fallbackEnabled", "defaultSystemPrompt", "defaultTemperature",
                "defaultMaxTokens", "themeMode", "favoriteModelIds"
            )
            val payload = updates
                .filterKeys { it in allowed }
                .filterValues { it != null }
                .toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---

    fun observeConversations(uid: String): Flow<List<ConversationDoc>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreFailure(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<MessageDoc>> = flow {
        if (uid.isBlank() || conversationId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreFailure(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(
        title: String,
        modelIds: List<String>,
        mode: String,
        systemPrompt: String?,
        temperature: Double,
        maxTokens: Long
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val safeModels = modelIds.filter { it.isNotBlank() }.take(4).ifEmpty { listOf("openrouter/free") }
            val docRef = db.collection("users").document(uid).collection("conversations").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(200).ifBlank { "New conversation" },
                "modelIds" to safeModels,
                "mode" to if (mode == "MULTI") "MULTI" else "SINGLE",
                "systemPrompt" to systemPrompt?.take(8000),
                "temperature" to temperature.coerceIn(0.0, 2.0),
                "maxTokens" to maxTokens.coerceIn(64L, 32768L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversation(
        conversationId: String,
        updates: Map<String, Any?>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val allowed = setOf(
                "title", "modelIds", "mode", "systemPrompt",
                "temperature", "maxTokens", "lastMessagePreview", "fallbackNotice"
            )
            val payload = updates.filterKeys { it in allowed }.filterValues { it != null }.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = docRef.path
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val messages = convRef.collection("messages").get().await()
            if (!messages.isEmpty) {
                val batch = db.batch()
                messages.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        content: String,
        modelId: String? = null,
        providerName: String? = null,
        attachmentName: String? = null,
        attachmentPreview: String? = null,
        fallbackUsed: Boolean = false,
        demoMode: Boolean = false
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val safeRole = if (role in listOf("user", "assistant", "system")) role else "user"
            val safeContent = content.take(200_000)
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "content" to safeContent,
                "modelId" to modelId?.take(200),
                "providerName" to providerName?.take(100),
                "attachmentName" to attachmentName?.take(255),
                "attachmentPreview" to attachmentPreview?.take(10_000),
                "tokenEstimate" to (safeContent.length / 4L).coerceAtLeast(1L),
                "fallbackUsed" to fallbackUsed,
                "demoMode" to demoMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(payload).await()
            convRef.update(
                mapOf(
                    "lastMessagePreview" to safeContent.replace('\n', ' ').take(140),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageContent(
        conversationId: String,
        messageId: String,
        content: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeContent = content.take(200_000)
            val docRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "content" to safeContent,
                    "tokenEstimate" to (safeContent.length / 4L).coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Projects & Files ---

    fun observeProjects(uid: String): Flow<List<ProjectDoc>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreFailure(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProjectFiles(uid: String, projectId: String): Flow<List<ProjectFileDoc>> = flow {
        if (uid.isBlank() || projectId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/projects/$projectId/files"
        emitAll(
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files")
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectFileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreFailure(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProjectWithFiles(
        name: String,
        description: String,
        category: String,
        techStack: String,
        templateId: String?,
        entryFile: String,
        files: List<TemplateFileSpec>
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document()
            path = projRef.path
            val batch = db.batch()
            val projPayload = mapOf(
                "userId" to uid,
                "name" to name.trim().take(120).ifBlank { "Untitled Project" },
                "description" to description.trim().take(1000),
                "category" to category.take(80).ifBlank { "Web Apps" },
                "techStack" to techStack.take(240).ifBlank { "HTML, CSS, JS" },
                "templateId" to templateId?.take(120),
                "entryFile" to entryFile.take(300).ifBlank { "index.html" },
                "fileCount" to files.size.toLong().coerceAtMost(500L),
                "lastOpenedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(projRef, projPayload)
            files.take(60).forEach { file ->
                val fileRef = projRef.collection("files").document()
                val filePayload = mapOf(
                    "userId" to uid,
                    "path" to file.path.trim().trimStart('/').take(300),
                    "language" to file.language.take(40).ifBlank { "text" },
                    "content" to file.content.take(400_000),
                    "entryType" to "FILE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(fileRef, filePayload)
            }
            batch.commit().await()
            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProjectFile(
        projectId: String,
        existingFileId: String?,
        filePath: String,
        language: String,
        content: String,
        entryType: String = "FILE"
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            val cleanPath = filePath.trim().trimStart('/').replace("\\", "/").take(300)
            require(cleanPath.isNotBlank() && !cleanPath.contains("..")) { "Invalid file path." }
            val safeLang = language.take(40).ifBlank { "text" }
            val safeContent = content.take(400_000)
            val safeType = if (entryType == "FOLDER") "FOLDER" else "FILE"
            val resultId: String
            if (!existingFileId.isNullOrBlank()) {
                val fileRef = projRef.collection("files").document(existingFileId)
                path = fileRef.path
                fileRef.update(
                    mapOf(
                        "path" to cleanPath,
                        "language" to safeLang,
                        "content" to safeContent,
                        "entryType" to safeType,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                resultId = existingFileId
            } else {
                val fileRef = projRef.collection("files").document()
                path = fileRef.path
                fileRef.set(
                    mapOf(
                        "userId" to uid,
                        "path" to cleanPath,
                        "language" to safeLang,
                        "content" to safeContent,
                        "entryType" to safeType,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                resultId = fileRef.id
            }
            projRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(resultId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectFile(projectId: String, fileId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            val fileRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files").document(fileId)
            path = fileRef.path
            fileRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectMeta(projectId: String, updates: Map<String, Any?>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val allowed = setOf("name", "description", "category", "techStack", "entryFile", "fileCount", "lastOpenedAt")
            val payload = updates.filterKeys { it in allowed }.filterValues { it != null }.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = docRef.path
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = projRef.path
            val files = projRef.collection("files").get().await()
            if (!files.isEmpty) {
                val batch = db.batch()
                files.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            projRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
