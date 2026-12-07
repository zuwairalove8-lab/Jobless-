package com.careerpilot.core.database

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "messages",
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val toolName: String? = null,
    val toolCallId: String? = null,
    val createdAt: Long
)

@Entity(
    tableName = "jobs",
    indices = [Index(value = ["url"], unique = true), Index("status"), Index("score")]
)
data class JobEntity(
    @PrimaryKey val id: String,
    val title: String,
    val company: String,
    val location: String,
    val remote: Boolean,
    val salary: String?,
    val url: String,
    val description: String,
    val source: String,
    val score: Int,
    val scoreBreakdown: String,
    val status: String,
    val discoveredAt: Long,
    val appliedAt: Long? = null,
    val notes: String? = null
)

@Entity(tableName = "applications")
data class ApplicationEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val jobTitle: String,
    val company: String,
    val stage: String,
    val createdAt: Long,
    val updatedAt: Long,
    val nextFollowUpAt: Long? = null
)

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val jobId: String? = null,
    val createdAt: Long
)

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val triggerType: String,
    val schedule: String?,
    val status: String,
    val stepsJson: String,
    val lastExecution: Long? = null,
    val nextExecution: Long? = null,
    val retryCount: Int = 0,
    val lastCompletedStep: Int = 0,
    val createdAt: Long
)

@Entity(tableName = "workflow_runs", indices = [Index("workflowId")])
data class WorkflowRunEntity(
    @PrimaryKey val id: String,
    val workflowId: String,
    val status: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val log: String
)

/** Long-term memory is an SQLite FTS4 table so retrieval stays local and cheap. */
@Fts4
@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey @androidx.room.ColumnInfo(name = "rowid") val rowId: Int,
    val title: String,
    val content: String,
    val tags: String,
    val kind: String,
    val createdAt: String
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val status: String,
    val detail: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val headline: String = "",
    val summary: String = "",
    val skills: String = "",
    val education: String = "",
    val experience: String = "",
    val projects: String = "",
    val links: String = "",
    val preferredRoles: String = "",
    val preferredLocations: String = "",
    val salaryExpectation: String = "",
    val employmentType: String = "",
    val remotePreference: String = ""
)
