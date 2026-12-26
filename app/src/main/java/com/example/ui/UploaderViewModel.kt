package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkFileInfo
import com.example.data.ApkMetadataExtractor
import com.example.data.NetworkMonitor
import com.example.data.github.GitHubUploader
import com.example.data.github.UploadOutcome
import com.example.data.github.UploadProgress
import com.example.data.github.UploadRequestParams
import com.example.data.github.UploadSuccessResult
import com.example.data.local.AppDatabase
import com.example.data.local.RepoDefaults
import com.example.data.local.SecureTokenStore
import com.example.data.local.UploadHistoryEntity
import com.example.data.local.UploadHistoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UploadUiStatus {
    data object Idle : UploadUiStatus
    data class Uploading(val progress: UploadProgress) : UploadUiStatus
    data class Success(val result: UploadSuccessResult, val fileName: String) : UploadUiStatus
    data class Error(
        val httpCode: Int?,
        val title: String,
        val message: String,
        val githubDetail: String? = null,
    ) : UploadUiStatus
    data object Cancelled : UploadUiStatus
}

data class ValidationErrors(
    val apkError: String? = null,
    val tokenError: String? = null,
    val ownerError: String? = null,
    val repoError: String? = null,
    val branchError: String? = null,
    val pathError: String? = null,
    val commitError: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(apkError, tokenError, ownerError, repoError, branchError, pathError, commitError)
            .any { it != null }
}

data class UploaderUiState(
    val selectedApk: ApkFileInfo? = null,
    val isInspectingApk: Boolean = false,
    val token: String = "",
    val hasSavedToken: Boolean = false,
    val owner: String = RepoDefaults.DEFAULT_OWNER,
    val repo: String = RepoDefaults.DEFAULT_REPO,
    val branch: String = RepoDefaults.DEFAULT_BRANCH,
    val destinationPath: String = "",
    val commitMessage: String = "",
    val isOnline: Boolean = true,
    val uploadStatus: UploadUiStatus = UploadUiStatus.Idle,
    val validationErrors: ValidationErrors = ValidationErrors(),
    val userEditedPathManually: Boolean = false,
    val userEditedCommitManually: Boolean = false,
    val showClearHistoryDialog: Boolean = false,
    val showTokenGuideSheet: Boolean = false,
) {
    val isUploading: Boolean
        get() = uploadStatus is UploadUiStatus.Uploading

    val previewGitHubUrl: String
        get() {
            val cleanOwner = owner.trim().ifEmpty { RepoDefaults.DEFAULT_OWNER }
            val cleanRepo = repo.trim().ifEmpty { RepoDefaults.DEFAULT_REPO }
            val cleanBranch = branch.trim().ifEmpty { RepoDefaults.DEFAULT_BRANCH }
            val cleanPath = GitHubUploader.normalizeRepoPath(destinationPath) ?: "apps/your-app.apk"
            return "https://github.com/$cleanOwner/$cleanRepo/blob/$cleanBranch/$cleanPath"
        }
}

class UploaderViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val tokenStore = SecureTokenStore(appContext)
    private val uploader = GitHubUploader(appContext)
    private val historyRepository = UploadHistoryRepository(
        AppDatabase.getInstance(appContext).uploadHistoryDao(),
    )

    private val initialDefaults = tokenStore.loadRepoDefaults()
    private val initialToken = tokenStore.loadToken()

    private val _uiState = MutableStateFlow(
        UploaderUiState(
            token = initialToken,
            hasSavedToken = initialToken.isNotBlank(),
            owner = initialDefaults.owner,
            repo = initialDefaults.repo,
            branch = initialDefaults.branch,
            isOnline = NetworkMonitor.isOnline(appContext),
        ),
    )
    val uiState: StateFlow<UploaderUiState> = _uiState.asStateFlow()

    val historyList: StateFlow<List<UploadHistoryEntity>> = historyRepository.allHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private var uploadJob: Job? = null

    init {
        viewModelScope.launch {
            NetworkMonitor.observeOnline(appContext).collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    fun onApkSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInspectingApk = true,
                    validationErrors = it.validationErrors.copy(apkError = null),
                    uploadStatus = if (it.uploadStatus is UploadUiStatus.Uploading) {
                        it.uploadStatus
                    } else {
                        UploadUiStatus.Idle
                    },
                )
            }
            val info = ApkMetadataExtractor.inspect(appContext, uri)
            _uiState.update { state ->
                val folderPrefix = extractFolderPrefix(state.destinationPath)
                val nextPath = if (!state.userEditedPathManually || state.destinationPath.isBlank()) {
                    val prefix = folderPrefix.ifEmpty { "apps/" }
                    "$prefix${info.fileName}"
                } else {
                    state.destinationPath
                }
                val nextCommit = if (!state.userEditedCommitManually || state.commitMessage.isBlank()) {
                    "Upload APK: ${info.fileName}"
                } else {
                    state.commitMessage
                }
                state.copy(
                    selectedApk = info,
                    isInspectingApk = false,
                    destinationPath = nextPath,
                    commitMessage = nextCommit,
                    validationErrors = state.validationErrors.copy(
                        apkError = null,
                        pathError = null,
                        commitError = null,
                    ),
                )
            }
        }
    }

    fun clearSelectedApk() {
        _uiState.update { state ->
            state.copy(
                selectedApk = null,
                destinationPath = if (state.userEditedPathManually) state.destinationPath else "",
                commitMessage = if (state.userEditedCommitManually) state.commitMessage else "",
                uploadStatus = UploadUiStatus.Idle,
                validationErrors = state.validationErrors.copy(apkError = null),
            )
        }
    }

    fun onTokenChanged(value: String) {
        val saved = tokenStore.saveToken(value)
        _uiState.update {
            it.copy(
                token = value,
                hasSavedToken = value.trim().isNotEmpty() && saved,
                validationErrors = it.validationErrors.copy(tokenError = null),
            )
        }
    }

    fun clearToken() {
        tokenStore.clearToken()
        _uiState.update {
            it.copy(
                token = "",
                hasSavedToken = false,
            )
        }
        _snackbarMessage.tryEmit("Saved token removed from this device")
    }

    fun onOwnerChanged(value: String) {
        _uiState.update {
            it.copy(
                owner = value,
                validationErrors = it.validationErrors.copy(ownerError = null),
            )
        }
        persistRepoDefaults()
    }

    fun onRepoChanged(value: String) {
        _uiState.update {
            it.copy(
                repo = value,
                validationErrors = it.validationErrors.copy(repoError = null),
            )
        }
        persistRepoDefaults()
    }

    fun onBranchChanged(value: String) {
        _uiState.update {
            it.copy(
                branch = value,
                validationErrors = it.validationErrors.copy(branchError = null),
            )
        }
        persistRepoDefaults()
    }

    fun resetRepoDefaults() {
        tokenStore.saveRepoDefaults(
            RepoDefaults.DEFAULT_OWNER,
            RepoDefaults.DEFAULT_REPO,
            RepoDefaults.DEFAULT_BRANCH,
        )
        _uiState.update {
            it.copy(
                owner = RepoDefaults.DEFAULT_OWNER,
                repo = RepoDefaults.DEFAULT_REPO,
                branch = RepoDefaults.DEFAULT_BRANCH,
                validationErrors = it.validationErrors.copy(
                    ownerError = null,
                    repoError = null,
                    branchError = null,
                ),
            )
        }
        _snackbarMessage.tryEmit("Reset to amitshingod/AMITKODE-APPS (main)")
    }

    fun onDestinationPathChanged(value: String) {
        _uiState.update {
            it.copy(
                destinationPath = value,
                userEditedPathManually = true,
                validationErrors = it.validationErrors.copy(pathError = null),
            )
        }
    }

    fun onCommitMessageChanged(value: String) {
        _uiState.update {
            it.copy(
                commitMessage = value,
                userEditedCommitManually = true,
                validationErrors = it.validationErrors.copy(commitError = null),
            )
        }
    }

    fun setTokenGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showTokenGuideSheet = visible) }
    }

    fun setClearHistoryDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showClearHistoryDialog = visible) }
    }

    fun startUpload() {
        val state = _uiState.value
        if (state.isUploading) return

        val apk = state.selectedApk
        val trimmedToken = state.token.trim()
        val trimmedOwner = state.owner.trim()
        val trimmedRepo = state.repo.trim()
        val trimmedBranch = state.branch.trim()
        val normalizedPath = GitHubUploader.normalizeRepoPath(state.destinationPath)
        val trimmedCommit = state.commitMessage.trim()

        val errors = ValidationErrors(
            apkError = when {
                apk == null -> "Please select an .apk file to upload."
                apk.exceedsGitHubContentsLimit ->
                    "File is ${ApkMetadataExtractor.formatFileSize(apk.sizeBytes)}, which exceeds GitHub's ~100 MB Contents API limit."
                else -> null
            },
            tokenError = if (trimmedToken.isEmpty()) {
                "Enter your GitHub Personal Access Token (Contents: Read and write)."
            } else null,
            ownerError = if (trimmedOwner.isEmpty()) "Owner is required." else null,
            repoError = if (trimmedRepo.isEmpty()) "Repository name is required." else null,
            branchError = if (trimmedBranch.isEmpty()) "Branch name is required." else null,
            pathError = if (normalizedPath == null) {
                "Enter a valid destination path (e.g. apps/MyApp.apk)."
            } else null,
            commitError = if (trimmedCommit.isEmpty()) "Enter a commit message." else null,
        )

        if (errors.hasErrors) {
            _uiState.update { it.copy(validationErrors = errors) }
            val firstMsg = errors.apkError ?: errors.tokenError ?: errors.pathError
                ?: errors.ownerError ?: errors.repoError ?: errors.branchError ?: errors.commitError
            if (firstMsg != null) _snackbarMessage.tryEmit(firstMsg)
            return
        }

        if (!NetworkMonitor.isOnline(appContext)) {
            _uiState.update {
                it.copy(
                    isOnline = false,
                    uploadStatus = UploadUiStatus.Error(
                        httpCode = null,
                        title = "You Are Offline",
                        message = "Internet connection is required to upload to GitHub. Reconnect to Wi-Fi or mobile data and try again.",
                    ),
                )
            }
            return
        }

        val validApk = apk!!
        val validPath = normalizedPath!!
        tokenStore.saveRepoDefaults(trimmedOwner, trimmedRepo, trimmedBranch)
        tokenStore.saveToken(trimmedToken)

        uploadJob = viewModelScope.launch {
            try {
                val outcome = uploader.uploadApk(
                    params = UploadRequestParams(
                        apkUri = validApk.uri,
                        fileSizeBytes = validApk.sizeBytes,
                        token = trimmedToken,
                        owner = trimmedOwner,
                        repo = trimmedRepo,
                        branch = trimmedBranch,
                        destinationPath = validPath,
                        commitMessage = trimmedCommit,
                    ),
                    onProgress = { progress ->
                        _uiState.update { it.copy(uploadStatus = UploadUiStatus.Uploading(progress)) }
                    },
                )

                when (outcome) {
                    is UploadOutcome.Success -> {
                        val result = outcome.result
                        historyRepository.recordUpload(
                            UploadHistoryEntity(
                                fileName = validApk.fileName,
                                repoOwner = trimmedOwner,
                                repoName = trimmedRepo,
                                branch = trimmedBranch,
                                repoPath = result.normalizedPath,
                                fileSizeBytes = validApk.sizeBytes,
                                packageName = validApk.packageName,
                                versionName = validApk.versionName,
                                commitMessage = trimmedCommit,
                                status = if (result.wasUpdate) "UPDATED" else "SUCCESS",
                                htmlUrl = result.htmlUrl,
                                commitSha = result.commitSha,
                            ),
                        )
                        _uiState.update {
                            it.copy(
                                uploadStatus = UploadUiStatus.Success(
                                    result = result,
                                    fileName = validApk.fileName,
                                ),
                            )
                        }
                        _snackbarMessage.tryEmit(
                            if (result.wasUpdate) "APK updated on GitHub" else "APK uploaded to GitHub",
                        )
                    }

                    is UploadOutcome.Failure -> {
                        historyRepository.recordUpload(
                            UploadHistoryEntity(
                                fileName = validApk.fileName,
                                repoOwner = trimmedOwner,
                                repoName = trimmedRepo,
                                branch = trimmedBranch,
                                repoPath = validPath,
                                fileSizeBytes = validApk.sizeBytes,
                                packageName = validApk.packageName,
                                versionName = validApk.versionName,
                                commitMessage = trimmedCommit,
                                status = "FAILED",
                                errorSummary = buildString {
                                    append(outcome.title)
                                    outcome.githubDetail?.let { append(": ").append(it) }
                                },
                            ),
                        )
                        _uiState.update {
                            it.copy(
                                uploadStatus = UploadUiStatus.Error(
                                    httpCode = outcome.httpCode,
                                    title = outcome.title,
                                    message = outcome.message,
                                    githubDetail = outcome.githubDetail,
                                ),
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(uploadStatus = UploadUiStatus.Cancelled) }
                _snackbarMessage.tryEmit("Upload cancelled")
            }
        }
    }

    fun cancelUpload() {
        uploader.cancelActiveUpload()
        uploadJob?.cancel()
        uploadJob = null
    }

    fun dismissStatusCard() {
        if (!_uiState.value.isUploading) {
            _uiState.update { it.copy(uploadStatus = UploadUiStatus.Idle) }
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
            _uiState.update { it.copy(showClearHistoryDialog = false) }
            _snackbarMessage.tryEmit("Upload history cleared")
        }
    }

    fun notifyCopied(label: String = "URL copied to clipboard") {
        _snackbarMessage.tryEmit(label)
    }

    private fun persistRepoDefaults() {
        val state = _uiState.value
        if (state.owner.isNotBlank() && state.repo.isNotBlank() && state.branch.isNotBlank()) {
            tokenStore.saveRepoDefaults(state.owner, state.repo, state.branch)
        }
    }

    private fun extractFolderPrefix(path: String): String {
        val lastSlash = path.lastIndexOf('/')
        return if (lastSlash >= 0) path.substring(0, lastSlash + 1).trimStart('/') else ""
    }

    override fun onCleared() {
        uploader.cancelActiveUpload()
        super.onCleared()
    }
}
