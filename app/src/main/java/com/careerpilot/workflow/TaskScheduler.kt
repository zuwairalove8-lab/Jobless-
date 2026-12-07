package com.careerpilot.workflow

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.careerpilot.core.database.WorkflowDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<TaskExecutionWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun runNow(workflowId: String) {
        val request = OneTimeWorkRequestBuilder<ImmediateWorkflowWorker>()
            .setInputData(
                androidx.work.workDataOf("workflowId" to workflowId)
            )
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    companion object {
        const val WORK_NAME = "careerpilot_workflow_tick"
    }
}

/** Periodic tick: runs any workflow whose nextExecution has passed. */
@HiltWorker
class TaskExecutionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val workflowDao: WorkflowDao,
    private val engine: WorkflowEngine
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val now = System.currentTimeMillis()
        val due = workflowDao.active().filter { (it.nextExecution ?: 0L) <= now }
        if (due.isEmpty()) return Result.success()
        return try {
            for (workflow in due) {
                engine.run(workflow.id)
                // Avoid a tight loop when the app was asleep for a long time.
                break
            }
            Result.success()
        } catch (error: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

/** Runs one workflow on demand from the Automations screen. */
@HiltWorker
class ImmediateWorkflowWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val engine: WorkflowEngine
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString("workflowId") ?: return Result.failure()
        return runCatching { engine.run(id) }
            .map { if (it.ok) Result.success() else Result.failure() }
            .getOrElse { if (runAttemptCount < 2) Result.retry() else Result.failure() }
    }
}
