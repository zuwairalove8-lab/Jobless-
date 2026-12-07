package com.careerpilot.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): ConversationEntity?

    @Upsert
    suspend fun upsert(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observe(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun byConversation(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun clearConversation(conversationId: String)
}

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY score DESC, discoveredAt DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE status = :status ORDER BY score DESC")
    fun observeByStatus(status: String): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun byId(id: String): JobEntity?

    @Query("SELECT * FROM jobs ORDER BY score DESC LIMIT :limit")
    suspend fun top(limit: Int): List<JobEntity>

    @Query("SELECT COUNT(*) FROM jobs")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM jobs WHERE status = :status")
    fun observeCountByStatus(status: String): Flow<Int>

    @Upsert
    suspend fun upsert(job: JobEntity)

    @Query("DELETE FROM jobs WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ApplicationDao {
    @Query("SELECT * FROM applications ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ApplicationEntity>>

    @Upsert
    suspend fun upsert(application: ApplicationEntity)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun byId(id: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: DocumentEntity)
}

@Dao
interface WorkflowDao {
    @Query("SELECT * FROM workflows ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WorkflowEntity>>

    @Query("SELECT * FROM workflows WHERE id = :id")
    suspend fun byId(id: String): WorkflowEntity?

    @Query("SELECT * FROM workflows WHERE status = 'active'")
    suspend fun active(): List<WorkflowEntity>

    @Upsert
    suspend fun upsert(workflow: WorkflowEntity)

    @Query("DELETE FROM workflows WHERE id = :id")
    suspend fun delete(id: String)

    @Query("INSERT INTO workflow_runs (id, workflowId, status, startedAt, finishedAt, log) VALUES (:id, :workflowId, :status, :startedAt, :finishedAt, :log)")
    suspend fun insertRun(id: String, workflowId: String, status: String, startedAt: Long, finishedAt: Long?, log: String)

    @Query("SELECT * FROM workflow_runs WHERE workflowId = :workflowId ORDER BY startedAt DESC LIMIT 20")
    fun observeRuns(workflowId: String): Flow<List<WorkflowRunEntity>>

    @Query("SELECT * FROM workflow_runs ORDER BY startedAt DESC LIMIT 20")
    fun observeRecentRuns(): Flow<List<WorkflowRunEntity>>
}

@Dao
interface MemoryDao {
    @Query("SELECT rowid, title, content, tags, kind, createdAt FROM memories ORDER BY rowid DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<MemoryEntity>>

    @Query("SELECT rowid, title, content, tags, kind, createdAt FROM memories WHERE memories MATCH :query ORDER BY rowid DESC LIMIT :limit")
    suspend fun search(query: String, limit: Int = 12): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE rowid = :rowId")
    suspend fun delete(rowId: Int)

    @Query("DELETE FROM memories")
    suspend fun clear()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)
}

@Dao
interface TaskLedgerDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<TaskEntity>>

    @Upsert
    suspend fun upsert(task: TaskEntity)
}

@androidx.room.Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        JobEntity::class,
        ApplicationEntity::class,
        DocumentEntity::class,
        WorkflowEntity::class,
        WorkflowRunEntity::class,
        MemoryEntity::class,
        ProfileEntity::class,
        TaskEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CareerPilotDatabase : androidx.room.RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun jobDao(): JobDao
    abstract fun applicationDao(): ApplicationDao
    abstract fun documentDao(): DocumentDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun memoryDao(): MemoryDao
    abstract fun profileDao(): ProfileDao
    abstract fun taskLedgerDao(): TaskLedgerDao
}
