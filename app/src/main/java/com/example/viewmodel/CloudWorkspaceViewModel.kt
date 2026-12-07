package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudDjRepository
import com.example.model.DjProject
import com.example.model.SavedCrate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudWorkspaceViewModel(
    private val repository: CloudDjRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val projectsState: StateFlow<CloudUiState<List<DjProject>>> = repository.observeProjects(currentUserId)
        .map<List<DjProject>, CloudUiState<List<DjProject>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Failed to load saved mixes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading
        )

    val cratesState: StateFlow<CloudUiState<List<SavedCrate>>> = repository.observeCrates(currentUserId)
        .map<List<SavedCrate>, CloudUiState<List<SavedCrate>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing crates", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Failed to load saved crates"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading
        )

    fun syncProfile(displayName: String, email: String?) {
        viewModelScope.launch {
            repository.ensureUserProfile(displayName, email)
        }
    }

    fun saveProject(project: DjProject, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            repository.saveProject(project).fold(
                onSuccess = {
                    val msg = "Saved \"${project.name}\" to your Google Cloud Vault."
                    _statusMessage.value = msg
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to save project to cloud."
                    _statusMessage.value = msg
                    onComplete(false, msg)
                }
            )
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newName).fold(
                onSuccess = { _statusMessage.value = "Project renamed to \"$newName\"." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Rename failed." }
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId).fold(
                onSuccess = { _statusMessage.value = "Deleted project from Cloud Vault." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Delete failed." }
            )
        }
    }

    fun saveCrate(name: String, trackTitles: List<String>, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            repository.saveCrate(name, trackTitles).fold(
                onSuccess = {
                    val msg = "Synced crate \"$name\" (${trackTitles.size} tracks) to Google Cloud."
                    _statusMessage.value = msg
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Failed to save crate."
                    _statusMessage.value = msg
                    onComplete(false, msg)
                }
            )
        }
    }

    fun deleteCrate(crateId: String) {
        viewModelScope.launch {
            repository.deleteCrate(crateId).fold(
                onSuccess = { _statusMessage.value = "Removed crate from Cloud Vault." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Delete failed." }
            )
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "CloudWorkspaceVM"
    }
}
