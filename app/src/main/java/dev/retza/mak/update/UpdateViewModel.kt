package dev.retza.mak.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.KoinViewModel

enum class UpdateCheckStatus {
    Idle,
    Checking,
    UpToDate,
    Available,
    RequiresNewerAndroid,
    InvalidFile,
    NetworkError
}

enum class UpdateDownloadStatus {
    Idle, Downloading, Ready, NeedsPermission, Installing, NotEnoughSpace, NetworkError,
    Corrupted, WrongPackage, NotNewer, WrongSignature, InstallCancelled, InstallFailed
}

data class UpdateUiState(
    val installedVersionName: String,
    val installedVersionCode: Long,
    val checkStatus: UpdateCheckStatus = UpdateCheckStatus.Idle,
    val availableUpdate: UpdateInfo? = null,
    val requiredMinSdk: Int? = null,
    val releaseHistory: List<ReleaseHistoryEntry> = emptyList(),
    val downloadStatus: UpdateDownloadStatus = UpdateDownloadStatus.Idle,
    val downloadedBytes: Long = 0,
    val downloadTotalBytes: Long? = null,
    val automaticChecks: Boolean = false,
    val showUpdateBanner: Boolean = false,
    val canRetryInstallation: Boolean = false
)

@KoinViewModel
class UpdateViewModel(
    private val checker: UpdateCheckService,
    appInfoProvider: InstalledAppInfoProvider,
    // No default values: the Koin compiler plugin keeps a parameter's default instead of injecting it.
    private val downloader: ApkDownloader,
    private val verifier: ApkVerifier,
    private val installer: UpdateInstaller,
    installEvents: InstallEventStore,
    private val preferences: UpdatePreferences,
    private val availabilityNotifier: UpdateAvailabilityNotification,
    private val clock: Clock,
    releaseNotes: ReleaseNotesProvider
) : ViewModel() {
    private val appInfo = appInfoProvider.get()
    private val mutableState = MutableStateFlow(
        UpdateUiState(
            installedVersionName = appInfo.versionName,
            installedVersionCode = appInfo.versionCode,
            releaseHistory = releaseHistoryFor(appInfo.versionName, releaseNotes.load())
        )
    )
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()
    private var checkJob: Job? = null
    private var automaticCheckActive = false
    private var downloadJob: Job? = null
    private data class VerifiedApk(val file: File, val versionCode: Int, val sha256: String)
    private var verifiedApk: VerifiedApk? = null
    private var retryUntilMillis: Long? = null
    private var retryJob: Job? = null
    private var installationJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.state.collect { preferenceState ->
                mutableState.update { current ->
                    current.copy(
                        automaticChecks = preferenceState.automaticChecks,
                        showUpdateBanner = showsBanner(current.availableUpdate, preferenceState.dismissedVersionCode)
                    )
                }
            }
        }
        viewModelScope.launch {
            installEvents.events.collect { event ->
                if (mutableState.value.downloadStatus != UpdateDownloadStatus.Installing) return@collect
                when (event) {
                    InstallEvent.Cancelled -> {
                        val apk = verifiedApk
                        val file = apk?.file
                        if (apk != null && file != null && mutableState.value.availableUpdate?.let {
                                matchesAvailableApk(apk, file, it)
                            } == true) {
                            retryUntilMillis = clock.millis() + RETRY_WINDOW_MILLIS
                            retryJob?.cancel()
                            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.InstallCancelled, canRetryInstallation = true) }
                            retryJob = viewModelScope.launch {
                                delay(RETRY_WINDOW_MILLIS)
                                expireRetry()
                            }
                        } else {
                            clearVerifiedFile(delete = true)
                            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.InstallCancelled, canRetryInstallation = false) }
                        }
                    }
                    InstallEvent.Success -> {
                        clearVerifiedFile(delete = true)
                        mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.Idle, canRetryInstallation = false) }
                    }
                    is InstallEvent.Failure -> {
                        clearVerifiedFile(delete = true)
                        mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.InstallFailed, canRetryInstallation = false) }
                    }
                }
            }
        }
    }

    fun checkAutomatically() {
        if (checkJob?.isActive == true || mutableState.value.downloadStatus == UpdateDownloadStatus.Installing) return
        automaticCheckActive = true
        checkJob = viewModelScope.launch {
            val pref = preferences.state.first()
            val now = clock.millis()
            if (!shouldCheckAutomatically(pref, now)) return@launch
            preferences.recordAutomaticCheck(now)
            val previousUpdate = mutableState.value.availableUpdate
            val result = checker.check()
            val installationInProgress = mutableState.value.downloadStatus == UpdateDownloadStatus.Installing
            mutableState.update { current ->
                val checked = current.withCheckResult(result, hideAutomaticError = true)
                checked.copy(
                    showUpdateBanner = showsBanner(checked.availableUpdate, pref.dismissedVersionCode)
                )
            }
            if (!installationInProgress && !sameApk(previousUpdate, mutableState.value.availableUpdate)) {
                clearVerifiedFile(delete = true)
                mutableState.update { it.copy(canRetryInstallation = false, downloadStatus = UpdateDownloadStatus.Idle) }
            }
            val available = (result as? UpdateCheckResult.Checked)?.availability as? UpdateAvailability.Available
            if (available != null) {
                try {
                    availabilityNotifier.notifyIfNeeded(available.info)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Notification failures do not change the update check result.
                }
            }
        }
    }

    fun setAutomaticChecks(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutomaticChecks(enabled) }
    }

    fun dismissAvailableUpdate() {
        val code = mutableState.value.availableUpdate?.versionCode?.toLong() ?: return
        viewModelScope.launch { preferences.dismiss(code) }
    }

    fun checkNow() {
        if (checkJob?.isActive == true || mutableState.value.downloadStatus == UpdateDownloadStatus.Installing) return
        automaticCheckActive = false
        val currentAvailableUpdate = mutableState.value.availableUpdate
        checkJob = viewModelScope.launch {
            mutableState.update {
                it.copy(
                    checkStatus = UpdateCheckStatus.Checking,
                    availableUpdate = null,
                    requiredMinSdk = null
                )
            }
            val result = checker.check()
            mutableState.update { current -> current.withCheckResult(result) }
            if (!sameApk(currentAvailableUpdate, mutableState.value.availableUpdate)) {
                clearVerifiedFile(delete = true)
                mutableState.update { it.copy(canRetryInstallation = false, downloadStatus = UpdateDownloadStatus.Idle) }
            }
        }
    }

    fun checkNowImmediately() {
        if (checkJob?.isActive == true) {
            if (!automaticCheckActive) return
            checkJob?.cancel()
        }
        checkNow()
    }

    fun downloadUpdate() {
        if (installationJob?.isActive == true || mutableState.value.downloadStatus == UpdateDownloadStatus.Installing) return
        val info = mutableState.value.availableUpdate ?: return
        if (downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            clearVerifiedFile(delete = true)
            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.Downloading, downloadedBytes = 0, canRetryInstallation = false) }
            when (val result = downloader.download(info) { read, total ->
                mutableState.update { it.copy(downloadedBytes = read, downloadTotalBytes = total) }
            }) {
                ApkDownloadResult.NetworkError -> finishDownload(info, UpdateDownloadStatus.NetworkError)
                ApkDownloadResult.NotEnoughSpace -> finishDownload(info, UpdateDownloadStatus.NotEnoughSpace)
                is ApkDownloadResult.Success -> {
                    val verification = verifyApk(result.file, info.sha256)
                    if (!sameApk(mutableState.value.availableUpdate, info)) {
                        result.file.delete()
                        mutableState.update {
                            if (it.downloadStatus == UpdateDownloadStatus.Downloading) it.copy(downloadStatus = UpdateDownloadStatus.Idle)
                            else it
                        }
                        return@launch
                    }
                    when (verification) {
                        ApkVerificationResult.Valid -> {
                            verifiedApk = VerifiedApk(result.file, info.versionCode, info.sha256)
                            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.Ready) }
                        }
                        ApkVerificationResult.Corrupted -> failVerification(result.file, UpdateDownloadStatus.Corrupted)
                        ApkVerificationResult.WrongPackage -> failVerification(result.file, UpdateDownloadStatus.WrongPackage)
                        ApkVerificationResult.NotNewer -> failVerification(result.file, UpdateDownloadStatus.NotNewer)
                        ApkVerificationResult.WrongSignature -> failVerification(result.file, UpdateDownloadStatus.WrongSignature)
                    }
                }
            }
        }
    }

    fun cancelDownload() {
        if (downloadJob?.isActive != true) return
        downloadJob?.cancel()
        mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.Idle) }
    }

    fun installUpdate() {
        if (installationJob?.isActive == true || mutableState.value.downloadStatus == UpdateDownloadStatus.Installing) return
        val info = mutableState.value.availableUpdate ?: return
        val retry = mutableState.value.downloadStatus == UpdateDownloadStatus.InstallCancelled ||
            (mutableState.value.downloadStatus == UpdateDownloadStatus.NeedsPermission && retryUntilMillis != null)
        val apk = verifiedApk ?: return
        val file = apk.file
        if (retry && !isRetryValid(file, info)) {
            expireRetry()
            return
        }
        if (!matchesAvailableApk(apk, file, info)) {
            clearVerifiedFile(delete = true)
            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.NetworkError, canRetryInstallation = false) }
            return
        }
        if (!installer.canInstallPackages()) {
            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.NeedsPermission) }
            return
        }
        installationJob = viewModelScope.launch {
            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.Installing, canRetryInstallation = false) }
            val result = if (retry) {
                verifyApk(file, info.sha256)
            } else {
                ApkVerificationResult.Valid
            }
            if (retry) {
                if (!sameApk(mutableState.value.availableUpdate, info) || !isRetryValid(file, info) || !matchesAvailableApk(apk, file, info)) {
                    expireRetry()
                    return@launch
                }
            }
            when (result) {
                ApkVerificationResult.Valid -> if (runCatching { installer.install(file) }.isFailure) {
                    clearVerifiedFile(delete = true)
                    mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.InstallFailed) }
                }
                ApkVerificationResult.Corrupted -> failVerification(file, UpdateDownloadStatus.Corrupted)
                ApkVerificationResult.WrongPackage -> failVerification(file, UpdateDownloadStatus.WrongPackage)
                ApkVerificationResult.NotNewer -> failVerification(file, UpdateDownloadStatus.NotNewer)
                ApkVerificationResult.WrongSignature -> failVerification(file, UpdateDownloadStatus.WrongSignature)
            }
        }
    }

    fun permissionIntent() = installer.permissionIntent()
    fun resumeInstallationAfterPermission() {
        val info = mutableState.value.availableUpdate
        val apk = verifiedApk
        val file = apk?.file
        if (mutableState.value.downloadStatus == UpdateDownloadStatus.NeedsPermission && retryUntilMillis != null &&
            (info == null || file == null || !isRetryValid(file, info))) {
            expireRetry()
            return
        }
        if (info != null && apk != null && !matchesAvailableApk(apk, apk.file, info)) {
            clearVerifiedFile(delete = true)
            mutableState.update { it.copy(downloadStatus = UpdateDownloadStatus.NetworkError, canRetryInstallation = false) }
            return
        }
        if (installer.canInstallPackages()) installUpdate()
    }

    private fun failVerification(file: File, status: UpdateDownloadStatus) {
        file.delete()
        clearVerifiedFile(delete = false)
        mutableState.update { it.copy(downloadStatus = status, canRetryInstallation = false) }
    }

    private fun finishDownload(info: UpdateInfo, status: UpdateDownloadStatus) {
        mutableState.update { current ->
            when {
                sameApk(current.availableUpdate, info) -> current.copy(downloadStatus = status)
                current.downloadStatus == UpdateDownloadStatus.Downloading -> current.copy(downloadStatus = UpdateDownloadStatus.Idle)
                else -> current
            }
        }
    }

    private fun isRetryValid(file: File, info: UpdateInfo): Boolean =
        retryUntilMillis?.let { clock.millis() < it } == true && file.isFile &&
            verifiedApk?.let { matchesAvailableApk(it, file, info) } == true

    private fun matchesAvailableApk(apk: VerifiedApk, file: File, info: UpdateInfo): Boolean =
        apk.file == file && file.isFile &&
            apk.versionCode == info.versionCode && apk.sha256 == info.sha256

    private fun sameApk(first: UpdateInfo?, second: UpdateInfo?): Boolean = when {
        first == null || second == null -> first == second
        else -> first.versionCode == second.versionCode && first.sha256 == second.sha256
    }

    private suspend fun verifyApk(file: File, expectedSha256: String): ApkVerificationResult = try {
        verifier.verify(file, expectedSha256)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        ApkVerificationResult.Corrupted
    }

    private fun expireRetry() {
        clearVerifiedFile(delete = true)
        mutableState.update { current ->
            val status = if (current.downloadStatus in setOf(
                    UpdateDownloadStatus.Installing,
                    UpdateDownloadStatus.InstallCancelled,
                    UpdateDownloadStatus.NeedsPermission
                )) UpdateDownloadStatus.InstallCancelled else current.downloadStatus
            current.copy(downloadStatus = status, canRetryInstallation = false)
        }
    }

    private fun clearVerifiedFile(delete: Boolean) {
        if (delete) verifiedApk?.file?.delete()
        verifiedApk = null
        retryUntilMillis = null
        retryJob?.cancel()
        retryJob = null
    }

    private companion object { const val RETRY_WINDOW_MILLIS = 180_000L }
}

private fun UpdateUiState.withCheckResult(result: UpdateCheckResult, hideAutomaticError: Boolean = false): UpdateUiState = when (result) {
    UpdateCheckResult.InvalidFile -> copy(checkStatus = if (hideAutomaticError) UpdateCheckStatus.Idle else UpdateCheckStatus.InvalidFile)
    UpdateCheckResult.NetworkError -> copy(checkStatus = if (hideAutomaticError) UpdateCheckStatus.Idle else UpdateCheckStatus.NetworkError)
    is UpdateCheckResult.Checked -> when (val availability = result.availability) {
        UpdateAvailability.UpToDate -> copy(
            checkStatus = UpdateCheckStatus.UpToDate,
            availableUpdate = null,
            requiredMinSdk = null,
            showUpdateBanner = false
        )
        is UpdateAvailability.Available -> copy(
            checkStatus = UpdateCheckStatus.Available,
            availableUpdate = availability.info,
            showUpdateBanner = true
        )
        is UpdateAvailability.RequiresNewerAndroid -> copy(
            checkStatus = UpdateCheckStatus.RequiresNewerAndroid,
            requiredMinSdk = availability.minSdk,
            availableUpdate = null,
            showUpdateBanner = false
        )
    }
}

/** The banner offers an available update until the user dismisses that version. */
private fun showsBanner(update: UpdateInfo?, dismissedVersionCode: Long?): Boolean =
    update != null && update.versionCode.toLong() != dismissedVersionCode
