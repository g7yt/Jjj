package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Developer",
    val email: String? = null,
    val photoUrl: String? = null,
    val defaultModelId: String = "openrouter/free",
    val preferredCodingModelId: String = "qwen/qwen-2.5-coder-32b-instruct:free",
    val fallbackEnabled: Boolean = true,
    val defaultSystemPrompt: String = "You are OpenForge AI, a concise, accurate senior software engineer and helpful assistant.",
    val defaultTemperature: Double = 0.7,
    val defaultMaxTokens: Long = 2048L,
    val themeMode: String = "OBSIDIAN",
    val favoriteModelIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New conversation",
    val modelIds: List<String> = listOf("openrouter/free"),
    val mode: String = "SINGLE",
    val systemPrompt: String? = null,
    val temperature: Double? = null,
    val maxTokens: Long? = null,
    val lastMessagePreview: String? = null,
    val fallbackNotice: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val modelId: String? = null,
    val providerName: String? = null,
    val attachmentName: String? = null,
    val attachmentPreview: String? = null,
    val tokenEstimate: Long? = null,
    val fallbackUsed: Boolean = false,
    val demoMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Untitled Project",
    val description: String = "",
    val category: String = "Web Apps",
    val techStack: String = "HTML, CSS, JS",
    val templateId: String? = null,
    val entryFile: String = "index.html",
    val fileCount: Long = 0L,
    @ServerTimestamp val lastOpenedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectFileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val path: String = "index.html",
    val language: String = "html",
    val content: String = "",
    val entryType: String = "FILE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
