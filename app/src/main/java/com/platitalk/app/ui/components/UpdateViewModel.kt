package com.platitalk.app.ui.components

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.BuildConfig
import com.platitalk.app.data.update.AppUpdateManager
import com.platitalk.app.data.update.UpdateCheckResult
import com.platitalk.app.data.update.UpdateInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val info: UpdateInfo) : UpdateStatus
    data class Downloading(
        val info: UpdateInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus
    data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : UpdateStatus
    data class Error(val info: UpdateInfo?, val message: String) : UpdateStatus
}

data class UpdateUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val status: UpdateStatus = UpdateStatus.Idle,
    val bannerDismissed: Boolean = false,
    val showSheet: Boolean = false,
    val needsInstallPermissionHint: Boolean = false,
    val manualStatusMessage: String? = null
) {
    val activeUpdateInfo: UpdateInfo?
        get() = when (val s = status) {
            is UpdateStatus.Available -> s.info
            is UpdateStatus.Downloading -> s.info
            is UpdateStatus.ReadyToInstall -> s.info
            is UpdateStatus.Error -> s.info
            else -> null
        }

    val shouldShowBanner: Boolean
        get() = !bannerDismissed && (
            status is UpdateStatus.Available ||
                status is UpdateStatus.Downloading ||
                status is UpdateStatus.ReadyToInstall
            )
}

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateManager: AppUpdateManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        checkSilently()
    }

    fun checkSilently(openSheetIfAvailable: Boolean = false) {
        viewModelScope.launch {
            when (val result = updateManager.checkForUpdate()) {
                is UpdateCheckResult.Available -> {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.Available(result.info),
                            bannerDismissed = false,
                            showSheet = openSheetIfAvailable || it.showSheet
                        )
                    }
                }
                UpdateCheckResult.UpToDate, UpdateCheckResult.OfflineOrError -> Unit
            }
        }
    }

    fun checkManually() {
        val currentStatus = _uiState.value.status
        if (currentStatus is UpdateStatus.Available ||
            currentStatus is UpdateStatus.Downloading ||
            currentStatus is UpdateStatus.ReadyToInstall
        ) {
            _uiState.update { it.copy(showSheet = true) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(status = UpdateStatus.Checking, manualStatusMessage = null) }
            when (val result = updateManager.checkForUpdate()) {
                is UpdateCheckResult.Available -> {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.Available(result.info),
                            bannerDismissed = false,
                            showSheet = true,
                            manualStatusMessage = "Nueva versión v${result.info.versionName} disponible"
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.UpToDate,
                            manualStatusMessage = "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})"
                        )
                    }
                }
                UpdateCheckResult.OfflineOrError -> {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.Idle,
                            manualStatusMessage = "Sin conexión para buscar actualizaciones"
                        )
                    }
                }
            }
        }
    }

    fun openUpdateSheet() {
        _uiState.update { it.copy(showSheet = true) }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(showSheet = false, needsInstallPermissionHint = false) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerDismissed = true) }
    }

    fun startDownload(context: Context) {
        val info = _uiState.value.activeUpdateInfo ?: return
        if (_uiState.value.status is UpdateStatus.Downloading) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Downloading(info, progress = 0f, downloadedBytes = 0L, totalBytes = -1L),
                    needsInstallPermissionHint = false
                )
            }

            val downloadResult = updateManager.downloadApk(info) { progress, downloaded, total ->
                _uiState.update { state ->
                    if (state.status is UpdateStatus.Downloading) {
                        state.copy(
                            status = UpdateStatus.Downloading(info, progress, downloaded, total)
                        )
                    } else {
                        state
                    }
                }
            }

            downloadResult.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(status = UpdateStatus.ReadyToInstall(info, apkFile))
                }
                triggerInstall(context, apkFile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.Error(
                            info = info,
                            message = err.localizedMessage ?: "No se pudo descargar la actualización"
                        )
                    )
                }
            }
        }
    }

    fun installReadyApk(context: Context) {
        val ready = _uiState.value.status as? UpdateStatus.ReadyToInstall ?: return
        triggerInstall(context, ready.apkFile)
    }

    private fun triggerInstall(context: Context, apkFile: File) {
        if (!updateManager.canRequestPackageInstalls()) {
            _uiState.update { it.copy(needsInstallPermissionHint = true) }
            runCatching {
                context.startActivity(updateManager.createUnknownSourcesSettingsIntent())
            }
            return
        }

        _uiState.update { it.copy(needsInstallPermissionHint = false) }
        runCatching {
            context.startActivity(updateManager.createInstallApkIntent(apkFile))
        }.onFailure { err ->
            val info = _uiState.value.activeUpdateInfo
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Error(
                        info = info,
                        message = "No se pudo abrir el instalador: ${err.localizedMessage ?: "error desconocido"}"
                    )
                )
            }
        }
    }
}
