package com.careerpilot.ui.screens.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.career.documents.DocumentWriter
import com.careerpilot.career.jobs.JobSearchService
import com.careerpilot.core.database.ApplicationDao
import com.careerpilot.core.database.ApplicationEntity
import com.careerpilot.core.database.DocumentDao
import com.careerpilot.core.database.DocumentEntity
import com.careerpilot.core.database.JobDao
import com.careerpilot.core.database.JobEntity
import com.careerpilot.core.database.ProfileDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class JobDocument(val title: String, val body: String)

data class JobsUiState(
    val query: String = "cybersecurity intern",
    val searching: Boolean = false,
    val statusMessage: String? = null,
    val document: JobDocument? = null,
    val error: String? = null
)

@HiltViewModel
class JobsViewModel @Inject constructor(
    private val jobSearch: JobSearchService,
    private val jobDao: JobDao,
    private val documentWriter: DocumentWriter,
    private val profileDao: ProfileDao,
    private val documentDao: DocumentDao,
    private val applicationDao: ApplicationDao
) : ViewModel() {

    val jobs: StateFlow<List<JobEntity>> = jobDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _ui = MutableStateFlow(JobsUiState())
    val ui: StateFlow<JobsUiState> = _ui.asStateFlow()

    fun setQuery(value: String) = _ui.update { it.copy(query = value) }

    fun search() {
        val query = _ui.value.query.trim()
        if (query.isBlank() || _ui.value.searching) return
        _ui.update { it.copy(searching = true, error = null, statusMessage = null) }
        viewModelScope.launch {
            runCatching { jobSearch.search(query, limit = 10) }
                .onSuccess { outcome ->
                    _ui.update {
                        it.copy(
                            searching = false,
                            statusMessage = "Found ${outcome.found} listings · saved ${outcome.saved.size} best matches"
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            searching = false,
                            error = error.message ?: "Search failed. Check your connection."
                        )
                    }
                }
        }
    }

    fun updateStatus(job: JobEntity, status: String) {
        viewModelScope.launch {
            jobDao.upsert(
                job.copy(
                    status = status,
                    appliedAt = if (status == "applied") System.currentTimeMillis() else job.appliedAt
                )
            )
        }
    }

    fun markApplied(job: JobEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            applicationDao.upsert(
                ApplicationEntity(
                    id = UUID.randomUUID().toString(),
                    jobId = job.id,
                    jobTitle = job.title,
                    company = job.company,
                    stage = "applied",
                    createdAt = now,
                    updatedAt = now,
                    nextFollowUpAt = now + 7L * 24 * 60 * 60 * 1000
                )
            )
            jobDao.upsert(job.copy(status = "applied", appliedAt = now))
            _ui.update { it.copy(statusMessage = "Tracked application to ${job.company}. Follow-up in 7 days.") }
        }
    }

    fun generateCv(job: JobEntity) {
        viewModelScope.launch {
            val profile = profileDao.get()
            if (profile == null) {
                _ui.update { it.copy(error = "Add your career profile under Memory first.") }
                return@launch
            }
            val jobText = "${job.title} at ${job.company}\n${job.description.take(1200)}"
            val body = documentWriter.cv(profile, jobText)
            documentDao.insert(
                DocumentEntity(
                    id = UUID.randomUUID().toString(),
                    kind = "cv",
                    title = "CV — ${job.company}",
                    body = body,
                    jobId = job.id,
                    createdAt = System.currentTimeMillis()
                )
            )
            _ui.update { it.copy(document = JobDocument("CV — ${job.company}", body)) }
        }
    }

    fun generateCoverLetter(job: JobEntity) {
        viewModelScope.launch {
            val profile = profileDao.get()
            if (profile == null) {
                _ui.update { it.copy(error = "Add your career profile under Memory first.") }
                return@launch
            }
            val jobText = "${job.title} at ${job.company}\n${job.description.take(1500)}"
            val body = documentWriter.coverLetter(profile, jobText)
            documentDao.insert(
                DocumentEntity(
                    id = UUID.randomUUID().toString(),
                    kind = "cover_letter",
                    title = "Cover letter — ${job.company}",
                    body = body,
                    jobId = job.id,
                    createdAt = System.currentTimeMillis()
                )
            )
            _ui.update { it.copy(document = JobDocument("Cover letter — ${job.company}", body)) }
        }
    }

    fun dismissDocument() = _ui.update { it.copy(document = null) }
    fun dismissError() = _ui.update { it.copy(error = null) }
    fun dismissStatus() = _ui.update { it.copy(statusMessage = null) }
}
