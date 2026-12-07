package com.careerpilot.ui.screens.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.core.database.MemoryDao
import com.careerpilot.core.database.MemoryEntity
import com.careerpilot.core.database.ProfileDao
import com.careerpilot.core.database.ProfileEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val profileDao: ProfileDao,
    private val memoryDao: MemoryDao
) : ViewModel() {

    val profile: StateFlow<ProfileEntity?> = profileDao.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val memories: StateFlow<List<MemoryEntity>> = memoryDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun save(profile: ProfileEntity) {
        viewModelScope.launch {
            profileDao.upsert(profile.copy(id = 1))
            _message.value = "Profile saved locally. The agent only uses these facts."
        }
    }

    fun addMemory(title: String, content: String, tags: String) {
        if (title.isBlank() || content.isBlank()) {
            _message.value = "A memory needs a title and content."
            return
        }
        viewModelScope.launch {
            memoryDao.insert(
                MemoryEntity(
                    rowId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
                    title = title.trim(),
                    content = content.trim(),
                    tags = tags.trim(),
                    kind = "fact",
                    createdAt = System.currentTimeMillis().toString()
                )
            )
            _message.value = "Remembered."
        }
    }

    fun delete(memory: MemoryEntity) {
        viewModelScope.launch { memoryDao.delete(memory.rowId) }
    }

    fun clearAll() {
        viewModelScope.launch {
            memoryDao.clear()
            _message.value = "All agent memories deleted."
        }
    }

    fun dismissMessage() {
        _message.value = null
    }

    fun toggleEditing() {
        _editing.value = !_editing.value
    }

    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()

    fun updateDraft(transform: (ProfileEntity) -> ProfileEntity) {
        _draft.update { transform(it) }
    }

    private val _draft = MutableStateFlow(ProfileEntity())
    val draft: StateFlow<ProfileEntity> = _draft.asStateFlow()

    fun loadDraft(profile: ProfileEntity?) {
        if (profile != null && _draft.value == ProfileEntity()) {
            _draft.value = profile
        }
    }
}
