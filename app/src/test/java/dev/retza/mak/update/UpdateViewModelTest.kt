package dev.retza.mak.update

import dev.retza.mak.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.Clock

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    @Test
    fun exposesInstalledVersionAndKnownHistory() {
        val releases = listOf(
            ReleaseHistoryEntry("0.2.0", "2026-09-27", listOf("Nowość")),
            ReleaseHistoryEntry("0.1.0", "2026-09-19", listOf("Start", "Plan", "Notatki"))
        )
        val viewModel = testUpdateViewModel(
            UpdateCheckService { UpdateCheckResult.NetworkError },
            appInfo("0.1.0"),
            releaseNotes = ReleaseNotesProvider { releases }
        )

        assertEquals("0.1.0", viewModel.state.value.installedVersionName)
        assertEquals(listOf("0.1.0"), viewModel.state.value.releaseHistory.map { it.versionName })
        assertEquals(3, viewModel.state.value.releaseHistory.first().changes.size)
    }

    @Test
    fun mapsAvailableAndErrorResults() = runTest {
        val info = validInfo()
        val available = viewModel(UpdateCheckResult.Checked(UpdateAvailability.Available(info)))
        available.checkNow()
        advanceUntilIdle()

        assertEquals(UpdateCheckStatus.Available, available.state.value.checkStatus)
        assertEquals(info, available.state.value.availableUpdate)

        val failed = viewModel(UpdateCheckResult.NetworkError)
        failed.checkNow()
        advanceUntilIdle()

        assertEquals(UpdateCheckStatus.NetworkError, failed.state.value.checkStatus)
        assertNull(failed.state.value.availableUpdate)
    }

    @Test
    fun automaticAvailableCheckDelegatesNotificationAfterResult() = runTest {
        val info = validInfo()
        val preferences = InMemoryUpdatePreferences().apply { state.value = UpdatePreferenceState(automaticChecks = true) }
        val sent = mutableListOf<UpdateInfo>()
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(info)) },
            appInfoProvider = appInfo("0.1.0"),
            preferences = preferences,
            availabilityNotification = UpdateAvailabilityNotification {
                sent += it
                true
            }
        )

        viewModel.checkAutomatically()
        advanceUntilIdle()
        assertEquals(listOf(info), sent)
    }

    @Test
    fun ignoresSecondCheckWhileFirstIsRunning() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService {
                calls += 1
                gate.await()
                UpdateCheckResult.Checked(UpdateAvailability.UpToDate)
            },
            appInfoProvider = appInfo("0.1.0")
        )

        viewModel.checkNow()
        viewModel.checkNow()
        assertEquals(1, calls)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(UpdateCheckStatus.UpToDate, viewModel.state.value.checkStatus)
    }

    @Test
    fun manualLookupSupersedesAnInFlightAutomaticLookup() = runTest {
        val autoGate = CompletableDeferred<Unit>()
        val firstInfo = validInfo()
        val manualInfo = firstInfo.copy(versionCode = firstInfo.versionCode + 1)
        var calls = 0
        val preferences = InMemoryUpdatePreferences().apply {
            state.value = UpdatePreferenceState(automaticChecks = true)
        }
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService {
                calls++
                if (calls == 1) {
                    autoGate.await()
                    UpdateCheckResult.Checked(UpdateAvailability.Available(firstInfo))
                } else {
                    UpdateCheckResult.Checked(UpdateAvailability.Available(manualInfo))
                }
            },
            appInfoProvider = appInfo("0.1.0"),
            preferences = preferences
        )

        viewModel.checkAutomatically()
        assertEquals(1, calls)
        viewModel.checkNowImmediately()
        mainDispatcher.scheduler.runCurrent()

        assertEquals(2, calls)
        assertEquals(manualInfo, viewModel.state.value.availableUpdate)
        autoGate.complete(Unit)
    }

    @Test
    fun cancelledInstallCanRetrySameFileWithoutDownloadingAndReverifies() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk").apply { writeText("apk") }
        val events = InstallEventStore()
        var downloads = 0
        var verifications = 0
        var installs = 0
        val clock = MutableClock(mainDispatcher.scheduler)
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(info)) },
            appInfoProvider = appInfo("0.1.0"),
            downloader = ApkDownloader { _, _ ->
                downloads++
                ApkDownloadResult.Success(file)
            },
            verifier = ApkVerifier { _, _ ->
                verifications++
                ApkVerificationResult.Valid
            },
            installer = fakeInstaller(canInstall = true) { installs++ },
            installEvents = events,
            clock = clock
        )

        viewModel.checkNow()
        advanceUntilIdle()
        viewModel.downloadUpdate()
        advanceUntilIdle()
        viewModel.installUpdate()
        advanceUntilIdle()
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(true, viewModel.state.value.canRetryInstallation)
        mainDispatcher.scheduler.advanceTimeBy(179_999L)
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()

        assertEquals(1, downloads)
        assertEquals(2, verifications)
        assertEquals(2, installs)
        file.delete()
    }

    @Test
    fun retryExpiresAtExactly180Seconds() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk")
        val events = InstallEventStore()
        var installs = 0
        val clock = MutableClock(mainDispatcher.scheduler)
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(info)) },
            appInfoProvider = appInfo("0.1.0"),
            downloader = ApkDownloader { _, _ -> ApkDownloadResult.Success(file) },
            verifier = ApkVerifier { _, _ -> ApkVerificationResult.Valid },
            installer = fakeInstaller(canInstall = true) { installs++ },
            installEvents = events,
            clock = clock
        )
        viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
        viewModel.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(true, viewModel.state.value.canRetryInstallation)

        mainDispatcher.scheduler.advanceTimeBy(180_000L)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(false, viewModel.state.value.canRetryInstallation)
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        assertEquals(1, installs)
        file.delete()
    }

    @Test
    fun retryVerificationAndSystemSessionCannotBeStartedTwice() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk")
        val events = InstallEventStore()
        val gate = CompletableDeferred<Unit>()
        var verifications = 0
        var installs = 0
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(info)) },
            appInfoProvider = appInfo("0.1.0"),
            downloader = ApkDownloader { _, _ -> ApkDownloadResult.Success(file) },
            verifier = ApkVerifier { _, _ ->
                verifications++
                if (verifications == 2) gate.await()
                ApkVerificationResult.Valid
            },
            installer = fakeInstaller(canInstall = true) { installs++ },
            installEvents = events,
            clock = MutableClock(mainDispatcher.scheduler)
        )
        viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
        viewModel.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
        viewModel.installUpdate()
        viewModel.installUpdate()
        assertEquals(2, verifications)
        assertEquals(1, installs)
        gate.complete(Unit)
        mainDispatcher.scheduler.runCurrent()
        viewModel.installUpdate()
        assertEquals(2, installs)
        file.delete()
    }

    @Test
    fun missingOrChangedApkIsNotInstalledOnRetry() = runTest {
        val info = validInfo()
        val missing = File.createTempFile("update", ".apk")
        val missingEvents = InstallEventStore()
        var missingInstalls = 0
        val missingVm = retryHarness(info, missing, missingEvents, ApkVerifier { _, _ -> ApkVerificationResult.Valid }, fakeInstaller(true) { missingInstalls++ })
        prepareForRetry(missingVm, missingEvents)
        missing.delete()
        missingVm.installUpdate()
        assertEquals(false, missingVm.state.value.canRetryInstallation)
        assertEquals(UpdateDownloadStatus.InstallCancelled, missingVm.state.value.downloadStatus)
        assertEquals(1, missingInstalls)

        val changed = File.createTempFile("update", ".apk")
        val changedEvents = InstallEventStore()
        var checks = 0
        var changedInstalls = 0
        val changedVm = retryHarness(
            info, changed, changedEvents,
            ApkVerifier { _, _ -> if (++checks == 1) ApkVerificationResult.Valid else ApkVerificationResult.Corrupted },
            fakeInstaller(true) { changedInstalls++ }
        )
        prepareForRetry(changedVm, changedEvents)
        changed.writeText("changed")
        changedVm.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        assertEquals(UpdateDownloadStatus.Corrupted, changedVm.state.value.downloadStatus)
        assertEquals(1, changedInstalls)
        changed.delete()
    }

    @Test
    fun firstInstallPermissionDoesNotStartRetryWindow() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk")
        var canInstall = false
        var installs = 0
        val vm = retryHarness(
            info, file, InstallEventStore(), ApkVerifier { _, _ -> ApkVerificationResult.Valid },
            object : UpdateInstaller {
                override fun canInstallPackages() = canInstall
                override fun permissionIntent() = android.content.Intent()
                override fun install(file: File) { installs++ }
            }
        )
        vm.checkNow()
        mainDispatcher.scheduler.runCurrent()
        vm.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
        vm.installUpdate()
        assertEquals(UpdateDownloadStatus.NeedsPermission, vm.state.value.downloadStatus)
        assertEquals(false, vm.state.value.canRetryInstallation)
        canInstall = true
        vm.resumeInstallationAfterPermission()
        mainDispatcher.scheduler.runCurrent()
        assertEquals(UpdateDownloadStatus.Installing, vm.state.value.downloadStatus)
        assertEquals(1, installs)
        file.delete()
    }

    @Test
    fun repeatedCancellationRestartsWindowAndNewReleaseInvalidatesOldApk() = runTest {
        val firstInfo = validInfo()
        var nextInfo = firstInfo
        val file = File.createTempFile("update", ".apk")
        val events = InstallEventStore()
        var installs = 0
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(nextInfo)) },
            appInfoProvider = appInfo("0.1.0"),
            downloader = ApkDownloader { _, _ -> ApkDownloadResult.Success(file) },
            verifier = ApkVerifier { _, _ -> ApkVerificationResult.Valid },
            installer = fakeInstaller(canInstall = true) { installs++ },
            installEvents = events,
            clock = MutableClock(mainDispatcher.scheduler)
        )
        prepareForRetry(viewModel, events)
        mainDispatcher.scheduler.advanceTimeBy(100_000L)
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
        mainDispatcher.scheduler.advanceTimeBy(80_000L)
        assertEquals(true, viewModel.state.value.canRetryInstallation)

        nextInfo = firstInfo.copy(versionCode = firstInfo.versionCode + 1, sha256 = "b".repeat(64))
        viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
        assertEquals(false, viewModel.state.value.canRetryInstallation)
        assertEquals(UpdateDownloadStatus.Idle, viewModel.state.value.downloadStatus)
        assertEquals(false, file.exists())
        viewModel.installUpdate()
        assertEquals(2, installs)
    }

    @Test
    fun deadlineReachedWhileRetryVerificationSuspendsPreventsInstall() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk")
        val events = InstallEventStore()
        val gate = CompletableDeferred<Unit>()
        var verifyCalls = 0
        var installs = 0
        val viewModel = retryHarness(
            info, file, events,
            ApkVerifier { _, _ ->
                if (++verifyCalls == 2) gate.await()
                ApkVerificationResult.Valid
            },
            fakeInstaller(true) { installs++ }
        )
        prepareForRetry(viewModel, events)
        viewModel.installUpdate()
        assertEquals(2, verifyCalls)
        mainDispatcher.scheduler.advanceTimeBy(180_000L)
        gate.complete(Unit)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(1, installs)
        assertEquals(false, viewModel.state.value.canRetryInstallation)
        assertEquals(UpdateDownloadStatus.InstallCancelled, viewModel.state.value.downloadStatus)
        file.delete()
    }

    @Test
    fun retryPermissionRoundTripExpiresWithOriginalDeadline() = runTest {
        val info = validInfo()
        val file = File.createTempFile("update", ".apk")
        val events = InstallEventStore()
        var canInstall = true
        var installs = 0
        val installer = object : UpdateInstaller {
            override fun canInstallPackages() = canInstall
            override fun permissionIntent() = android.content.Intent()
            override fun install(file: File) { installs++ }
        }
        val viewModel = retryHarness(info, file, events, ApkVerifier { _, _ -> ApkVerificationResult.Valid }, installer)
        prepareForRetry(viewModel, events)
        canInstall = false
        viewModel.installUpdate()
        assertEquals(UpdateDownloadStatus.NeedsPermission, viewModel.state.value.downloadStatus)
        mainDispatcher.scheduler.advanceTimeBy(180_000L)
        mainDispatcher.scheduler.runCurrent()
        canInstall = true
        viewModel.resumeInstallationAfterPermission()
        mainDispatcher.scheduler.runCurrent()
        assertEquals(1, installs)
        assertEquals(false, viewModel.state.value.canRetryInstallation)
        assertEquals(UpdateDownloadStatus.InstallCancelled, viewModel.state.value.downloadStatus)
        file.delete()
    }

    @Test
    fun automaticCheckFinishingDuringInstallPreservesSessionAndDropsObsoleteApkOnCancel() = runTest {
        val originalInfo = validInfo()
        val changedInfo = originalInfo.copy(
            versionCode = originalInfo.versionCode + 1,
            sha256 = "b".repeat(64)
        )
        val file = File.createTempFile("update", ".apk")
        val automaticCheck = CompletableDeferred<Unit>()
        var checks = 0
        var installs = 0
        val events = InstallEventStore()
        val preferences = InMemoryUpdatePreferences().apply {
            state.value = UpdatePreferenceState(automaticChecks = true)
        }
        val viewModel = testUpdateViewModel(
            checker = UpdateCheckService {
                if (++checks == 1) {
                    UpdateCheckResult.Checked(UpdateAvailability.Available(originalInfo))
                } else {
                    automaticCheck.await()
                    UpdateCheckResult.Checked(UpdateAvailability.Available(changedInfo))
                }
            },
            appInfoProvider = appInfo("0.1.0"),
            downloader = ApkDownloader { _, _ -> ApkDownloadResult.Success(file) },
            verifier = ApkVerifier { _, _ -> ApkVerificationResult.Valid },
            installer = fakeInstaller(true) { installs++ },
            installEvents = events,
            clock = MutableClock(mainDispatcher.scheduler),
            preferences = preferences
        )

        viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
        viewModel.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
        viewModel.checkAutomatically()
        viewModel.installUpdate()
        assertEquals(UpdateDownloadStatus.Installing, viewModel.state.value.downloadStatus)
        automaticCheck.complete(Unit)
        mainDispatcher.scheduler.runCurrent()

        assertEquals(UpdateDownloadStatus.Installing, viewModel.state.value.downloadStatus)
        assertEquals(changedInfo, viewModel.state.value.availableUpdate)
        assertEquals(true, file.exists())
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
        assertEquals(UpdateDownloadStatus.InstallCancelled, viewModel.state.value.downloadStatus)
        assertEquals(false, viewModel.state.value.canRetryInstallation)
        assertEquals(false, file.exists())
        viewModel.installUpdate()
        assertEquals(1, installs)
    }

    @Test
    fun installSuccessAndFailureEventsDeleteApk() = runTest {
        for (event in listOf(InstallEvent.Success, InstallEvent.Failure("failed"))) {
            val file = File.createTempFile("update", ".apk")
            val events = InstallEventStore()
            val viewModel = retryHarness(
                validInfo(), file, events,
                ApkVerifier { _, _ -> ApkVerificationResult.Valid },
                fakeInstaller(true)
            )
            viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
            viewModel.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
            viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
            events.emit(event)
            mainDispatcher.scheduler.runCurrent()
            assertEquals(false, file.exists())
            assertEquals(false, viewModel.state.value.canRetryInstallation)
        }
    }

    private fun retryHarness(
        info: UpdateInfo,
        file: File,
        events: InstallEventStore,
        verifier: ApkVerifier,
        installer: UpdateInstaller
    ) = testUpdateViewModel(
        checker = UpdateCheckService { UpdateCheckResult.Checked(UpdateAvailability.Available(info)) },
        appInfoProvider = appInfo("0.1.0"),
        downloader = ApkDownloader { _, _ -> ApkDownloadResult.Success(file) },
        verifier = verifier,
        installer = installer,
        installEvents = events,
        clock = MutableClock(mainDispatcher.scheduler)
    )

    private fun prepareForRetry(viewModel: UpdateViewModel, events: InstallEventStore) {
        viewModel.checkNow()
        mainDispatcher.scheduler.runCurrent()
        viewModel.downloadUpdate()
        mainDispatcher.scheduler.runCurrent()
        viewModel.installUpdate()
        mainDispatcher.scheduler.runCurrent()
        events.emit(InstallEvent.Cancelled)
        mainDispatcher.scheduler.runCurrent()
    }

    private fun viewModel(
        result: UpdateCheckResult,
        versionName: String = "0.1.0"
    ) = testUpdateViewModel(UpdateCheckService { result }, appInfo(versionName))
}

private fun testUpdateViewModel(
    checker: UpdateCheckService,
    appInfoProvider: InstalledAppInfoProvider,
    releaseNotes: ReleaseNotesProvider = ReleaseNotesProvider { emptyList() },
    downloader: ApkDownloader = ApkDownloader { _, _ -> ApkDownloadResult.NetworkError },
    verifier: ApkVerifier = ApkVerifier { _, _ -> ApkVerificationResult.Corrupted },
    installer: UpdateInstaller = fakeInstaller(),
    installEvents: InstallEventStore = InstallEventStore(),
    clock: Clock = Clock.systemUTC(),
    preferences: InMemoryUpdatePreferences = InMemoryUpdatePreferences(),
    availabilityNotification: UpdateAvailabilityNotification = UpdateAvailabilityNotification { false }
) = UpdateViewModel(
    checker = checker,
    appInfoProvider = appInfoProvider,
    downloader = downloader,
    verifier = verifier,
    installer = installer,
    installEvents = installEvents,
    preferences = preferences,
    availabilityNotifier = UpdateAvailabilityNotification { info ->
        if (preferences.state.first().automaticChecks) availabilityNotification.notifyIfNeeded(info) else false
    },
    clock = clock,
    releaseNotes = releaseNotes
)

private fun fakeInstaller(canInstall: Boolean = false, onInstall: (File) -> Unit = {}) = object : UpdateInstaller {
    override fun canInstallPackages() = canInstall
    override fun permissionIntent() = android.content.Intent()
    override fun install(file: File) = onInstall(file)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private class MutableClock(private val scheduler: TestCoroutineScheduler) : Clock() {
    private val startMillis = 1_000L
    override fun getZone(): ZoneId = ZoneId.of("UTC")
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(millis())
    override fun millis(): Long = startMillis + scheduler.currentTime
}

private class InMemoryUpdatePreferences : UpdatePreferences {
    override val state = MutableStateFlow(UpdatePreferenceState())
    override suspend fun setAutomaticChecks(enabled: Boolean) = state.update { it.copy(automaticChecks = enabled) }
    override suspend fun recordAutomaticCheck(timeMillis: Long) =
        state.update { it.copy(lastAutomaticCheckMillis = timeMillis) }
    override suspend fun dismiss(versionCode: Long) = state.update { it.copy(dismissedVersionCode = versionCode) }
    override suspend fun recordNotified(versionCode: Long) = state.update {
        it.copy(notifiedVersionCodes = it.notifiedVersionCodes + versionCode)
    }
}

private fun appInfo(versionName: String) = InstalledAppInfoProvider {
    InstalledAppInfo(versionName, 100, "dev.retza.mak", 36)
}
