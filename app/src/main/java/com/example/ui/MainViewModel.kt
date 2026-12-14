package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PasteDatabase
import com.example.data.local.PasteEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.UserPreferencesState
import com.example.data.model.AppThemeMode
import com.example.data.model.PasteExpiration
import com.example.data.model.PastePrivacy
import com.example.data.remote.PastebinApiService
import com.example.data.repository.PastebinRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VaultFilter(val label: String) {
    ALL("All"),
    CLOUD("My Pastebin"),
    FAVORITES("Starred")
}

data class EditorUiState(
    val title: String = "",
    val content: String = "",
    val formatShort: String = "kotlin",
    val privacy: PastePrivacy = PastePrivacy.UNLISTED,
    val expiration: PasteExpiration = PasteExpiration.NEVER,
    val isPublishing: Boolean = false,
    val publishedPaste: PasteEntity? = null
)

data class VaultUiState(
    val searchQuery: String = "",
    val filter: VaultFilter = VaultFilter.ALL,
    val isSyncing: Boolean = false
)

data class LookupUiState(
    val inputKeyOrUrl: String = "",
    val isFetching: Boolean = false,
    val errorMessage: String? = null
)

data class AccountUiState(
    val usernameInput: String = "",
    val passwordInput: String = "",
    val isSigningIn: Boolean = false,
    val loginError: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PastebinRepository

    init {
        val db = PasteDatabase.getInstance(application)
        val prefs = SessionPreferences(application)
        val api = PastebinApiService.create()
        repository = PastebinRepository(api, db.pasteDao(), prefs)
    }

    val isApiKeyConfigured: Boolean = repository.isApiKeyConfigured()

    val userPreferences: StateFlow<UserPreferencesState> = repository.userPreferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferencesState()
        )

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState

    private val _vaultState = MutableStateFlow(VaultUiState())
    val vaultState: StateFlow<VaultUiState> = _vaultState

    private val _lookupState = MutableStateFlow(LookupUiState())
    val lookupState: StateFlow<LookupUiState> = _lookupState

    private val _accountState = MutableStateFlow(AccountUiState())
    val accountState: StateFlow<AccountUiState> = _accountState

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val filteredPastes: StateFlow<List<PasteEntity>> = combine(
        repository.allPastes,
        _vaultState
    ) { pastes, vault ->
        val query = vault.searchQuery.trim().lowercase()
        pastes.filter { paste ->
            val matchesFilter = when (vault.filter) {
                VaultFilter.ALL -> true
                VaultFilter.CLOUD -> paste.isOwnedByUser
                VaultFilter.FAVORITES -> paste.isFavorite
            }
            val matchesQuery = query.isEmpty() ||
                paste.title.lowercase().contains(query) ||
                paste.pasteKey.lowercase().contains(query) ||
                paste.formatLong.lowercase().contains(query) ||
                paste.content.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentPastes: StateFlow<List<PasteEntity>> = repository.allPastes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            val prefs = repository.userPreferences.first()
            _editorState.update {
                it.copy(
                    formatShort = prefs.defaultFormat,
                    privacy = PastePrivacy.fromInt(prefs.defaultPrivacy),
                    expiration = PasteExpiration.fromApiValue(prefs.defaultExpire)
                )
            }
        }
    }

    fun observePaste(pasteKey: String): StateFlow<PasteEntity?> =
        repository.observePaste(pasteKey).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // --- Editor Actions ---
    fun updateEditorTitle(title: String) {
        _editorState.update { it.copy(title = title) }
    }

    fun updateEditorContent(content: String) {
        _editorState.update { it.copy(content = content, publishedPaste = null) }
    }

    fun updateEditorFormat(formatShort: String) {
        _editorState.update { it.copy(formatShort = formatShort) }
    }

    fun updateEditorPrivacy(privacy: PastePrivacy) {
        _editorState.update { it.copy(privacy = privacy) }
    }

    fun updateEditorExpiration(expiration: PasteExpiration) {
        _editorState.update { it.copy(expiration = expiration) }
    }

    fun dismissPublishedBanner() {
        _editorState.update { it.copy(publishedPaste = null) }
    }

    fun resetEditor() {
        _editorState.update { it.copy(title = "", content = "", publishedPaste = null) }
    }

    fun publishPaste() {
        val current = _editorState.value
        if (current.content.isBlank()) {
            viewModelScope.launch { _snackbarEvents.emit("Paste content cannot be empty.") }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isPublishing = true, publishedPaste = null) }
            val result = repository.createPaste(
                title = current.title,
                content = current.content,
                format = current.formatShort,
                privacy = current.privacy,
                expiration = current.expiration
            )
            result.onSuccess { entity ->
                _editorState.update {
                    it.copy(
                        isPublishing = false,
                        publishedPaste = entity
                    )
                }
                _snackbarEvents.emit("Published ${entity.pasteKey} to Pastebin!")
            }.onFailure { err ->
                _editorState.update { it.copy(isPublishing = false) }
                _snackbarEvents.emit(err.message ?: "Could not publish paste.")
            }
        }
    }

    // --- Vault Actions ---
    fun updateSearchQuery(query: String) {
        _vaultState.update { it.copy(searchQuery = query) }
    }

    fun updateVaultFilter(filter: VaultFilter) {
        _vaultState.update { it.copy(filter = filter) }
    }

    fun syncCloudPastes() {
        viewModelScope.launch {
            _vaultState.update { it.copy(isSyncing = true) }
            val result = repository.syncUserPastes()
            _vaultState.update { it.copy(isSyncing = false) }
            result.onSuccess { count ->
                _snackbarEvents.emit("Synced $count paste(s) from your Pastebin account.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "Sync failed.")
            }
        }
    }

    fun toggleFavorite(pasteKey: String, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(pasteKey, !currentlyFavorite)
        }
    }

    // --- Lookup & Detail Actions ---
    fun updateLookupInput(value: String) {
        _lookupState.update { it.copy(inputKeyOrUrl = value, errorMessage = null) }
    }

    fun fetchPasteAndOpen(keyOrUrl: String, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            _lookupState.update { it.copy(isFetching = true, errorMessage = null) }
            val result = repository.fetchRawPaste(keyOrUrl, forceRefresh = true)
            _lookupState.update { it.copy(isFetching = false) }
            result.onSuccess { entity ->
                _lookupState.update { it.copy(inputKeyOrUrl = "", errorMessage = null) }
                onLoaded(entity.pasteKey)
            }.onFailure { err ->
                _lookupState.update { it.copy(errorMessage = err.message ?: "Failed to fetch paste.") }
            }
        }
    }

    fun ensurePasteContentLoaded(pasteKey: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val result = repository.fetchRawPaste(pasteKey, forceRefresh = forceRefresh)
            result.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "Could not load paste content.")
            }
        }
    }

    fun deletePaste(pasteKey: String, deleteFromCloud: Boolean, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val result = repository.deletePaste(pasteKey, deleteFromCloud)
            result.onSuccess {
                _snackbarEvents.emit(
                    if (deleteFromCloud) "Deleted from Pastebin and local vault."
                    else "Removed from local vault."
                )
                onDeleted()
            }.onFailure { err ->
                _snackbarEvents.emit(err.message ?: "Delete failed.")
            }
        }
    }

    fun loadIntoEditor(paste: PasteEntity) {
        _editorState.update {
            it.copy(
                title = "${paste.title} (Copy)",
                content = paste.content,
                formatShort = paste.formatShort,
                publishedPaste = null
            )
        }
    }

    // --- Account Actions ---
    fun updateUsernameInput(value: String) {
        _accountState.update { it.copy(usernameInput = value, loginError = null) }
    }

    fun updatePasswordInput(value: String) {
        _accountState.update { it.copy(passwordInput = value, loginError = null) }
    }

    fun signIn() {
        val current = _accountState.value
        viewModelScope.launch {
            _accountState.update { it.copy(isSigningIn = true, loginError = null) }
            val result = repository.login(current.usernameInput, current.passwordInput)
            result.onSuccess {
                _accountState.update {
                    it.copy(
                        passwordInput = "",
                        isSigningIn = false,
                        loginError = null
                    )
                }
                _snackbarEvents.emit("Signed in to Pastebin!")
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isSigningIn = false,
                        loginError = err.message ?: "Sign in failed."
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.logout()
            _snackbarEvents.emit("Signed out of Pastebin.")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }
}
