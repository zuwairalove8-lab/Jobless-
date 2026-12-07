package com.careerpilot.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.core.database.ApplicationDao
import com.careerpilot.core.database.DocumentDao
import com.careerpilot.core.database.JobDao
import com.careerpilot.core.database.JobEntity
import com.careerpilot.core.database.ProfileDao
import com.careerpilot.core.database.ProfileEntity
import com.careerpilot.core.database.WorkflowDao
import com.careerpilot.core.database.WorkflowEntity
import com.careerpilot.workflow.WorkflowEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    jobDao: JobDao,
    applicationDao: ApplicationDao,
    documentDao: DocumentDao,
    workflowDao: WorkflowDao,
    profileDao: ProfileDao,
    private val workflowEngine: WorkflowEngine
) : ViewModel() {

    val jobs: StateFlow<List<JobEntity>> = jobDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val applications = applicationDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val documents = documentDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val workflows: StateFlow<List<WorkflowEntity>> = workflowDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val profile: StateFlow<ProfileEntity?> = profileDao.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { runCatching { workflowEngine.ensureStarterFlows() } }
    }
}
