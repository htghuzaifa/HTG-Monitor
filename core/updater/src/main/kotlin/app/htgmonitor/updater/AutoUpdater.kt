package app.htgmonitor.updater

import app.htgmonitor.core.common.reporting.ApplicationParams
import app.htgmonitor.core.os.hardwaremonitor.HardwareMonitorProcessManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.core.isNotEmpty
import io.ktor.utils.io.core.readBytes
import java.awt.Desktop
import java.io.File
import kotlin.system.exitProcess

sealed class UpdateState {
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data class Available(val version: String) : UpdateState()
    data class Downloading(val version: String, val progress: Float) : UpdateState()
    data class Downloaded(val version: String, val file: File) : UpdateState()
    /** [userInitiated]: the failure followed a click, so it is worth showing; a background check failing is not. */
    data class Failed(val message: String, val userInitiated: Boolean = false) : UpdateState()
}

/**
 * Finds the newest GitHub release, whatever version is installed, downloads
 * it and hands over to Updater.exe, which swaps the files and restarts the
 * app. Every version since 1.1 finds updates through the published
 * gradle.properties file, so that path is kept as the fallback.
 */
object AutoUpdater {

    private val _state: MutableStateFlow<UpdateState> = MutableStateFlow(UpdateState.Checking)
    val state: StateFlow<UpdateState> = _state

    private val client = HttpClient(OkHttp)
    private val scope = CoroutineScope(Dispatchers.IO)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var latest: LatestRelease? = null

    /** The newest version found by the last check. */
    val latestVersion: String? get() = latest?.version

    init {
        checkForUpdates()
    }

    /**
     * Asks GitHub what the newest release is. Safe to call again at any time;
     * [userInitiated] marks the result as something the user asked for.
     */
    fun checkForUpdates(userInitiated: Boolean = false) {
        checkJob?.cancel()
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Downloaded) return
        _state.update { UpdateState.Checking }

        checkJob = scope.launch {
            val release = latestRelease()
            val current = installedVersion()
            latest = release
            _state.update {
                when {
                    release == null -> UpdateState.Failed("Couldn't reach GitHub to check for updates.", userInitiated)
                    current != null && ReleaseFeed.isNewer(release.version, current) -> UpdateState.Available(release.version)
                    else -> UpdateState.UpToDate
                }
            }
        }
    }

    fun downloadUpdate() {
        val release = latest ?: return
        if (_state.value !is UpdateState.Available) return

        val file = packageFile(release.version)
        if (file.exists() && verified(file, release)) {
            _state.update { UpdateState.Downloaded(release.version, file) }
            return
        }
        file.delete()

        _state.update { UpdateState.Downloading(release.version, 0f) }
        downloadJob = scope.launch {
            try {
                client.prepareGet(release.downloadUrl).execute { response ->
                    if (!response.status.isSuccess()) error("Download failed (HTTP ${response.status.value}).")
                    val total = response.contentLength() ?: -1L
                    val channel: ByteReadChannel = response.body()
                    file.outputStream().buffered().use { output ->
                        while (!channel.isClosedForRead) {
                            val packet = channel.readRemaining(DEFAULT_BUFFER_SIZE.toLong())
                            while (packet.isNotEmpty) {
                                val bytes = packet.readBytes()
                                output.write(bytes)
                                if (total > 0) {
                                    _state.update { UpdateState.Downloading(release.version, file.length().toFloat() / total) }
                                }
                            }
                        }
                    }
                }

                if (!UpdatePackage.isValid(file)) {
                    file.delete()
                    error("The downloaded file is not a valid HTG Monitor package.")
                }
                if (!verified(file, release)) {
                    file.delete()
                    error("The download did not match the published checksum.")
                }
                _state.update { UpdateState.Downloaded(release.version, file) }
            } catch (ex: CancellationException) {
                file.delete()
            } catch (ex: Exception) {
                file.delete()
                _state.update { UpdateState.Failed(ex.message ?: "The download failed.", userInitiated = true) }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val release = latest
        _state.update { release?.let { UpdateState.Available(it.version) } ?: UpdateState.UpToDate }
    }

    /**
     * Hands the package to Updater.exe, which waits for this process to exit,
     * replaces the files and starts the new version.
     */
    fun installUpdate() {
        val state = _state.value
        if (state !is UpdateState.Downloaded) return

        // The folder the launcher runs from, whether that is "Program Files\htgmonitor" (installed)
        // or a folder the portable zip was unpacked to; both share the same layout.
        val installDir = ApplicationParams.installDirectory
        val updater = UpdatePackage.updaterExecutable(installDir)
        if (!updater.isFile) {
            openPackageForManualInstall(state.file)
            return
        }

        // stop the monitor so its files can be replaced
        if (ApplicationParams.isAutostart) {
            HardwareMonitorProcessManager.stopService()
        } else {
            HardwareMonitorProcessManager.stop()
        }

        val launcherName = ProcessHandle.current().info().command().map { File(it).name }.orElse("htgmonitor.exe")
        val command = UpdatePackage.updaterCommand(
            updater = updater,
            packageFile = state.file,
            installDir = installDir,
            appPid = ProcessHandle.current().pid(),
            autostart = ApplicationParams.isAutostart,
            launcherName = launcherName,
        )

        try {
            ProcessBuilder(command).directory(installDir).start()
        } catch (ex: Exception) {
            _state.update { UpdateState.Failed("Couldn't start the updater: ${ex.message}", userInitiated = true) }
            return
        }

        exitProcess(0)
    }

    /** Newest release from the GitHub API, else the properties file, else null. */
    private suspend fun latestRelease(): LatestRelease? {
        runCatching {
            val body = client.get(Links.API_LATEST) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "HTG-Monitor")
            }.bodyAsText()
            ReleaseFeed.fromGitHubApi(body)
        }.getOrNull()?.let { return it }

        return runCatching {
            ReleaseFeed.fromProperties(client.get(Links.PROPERTIES_URL).bodyAsText())
        }.getOrNull()
    }

    private fun packageFile(version: String): File =
        File(File(System.getProperty("java.io.tmpdir"), "htgmonitor-update"), "${Links.PACKAGE_ASSET.removeSuffix(".zip")}-$version.zip")
            .apply { parentFile.mkdirs() }

    private fun verified(file: File, release: LatestRelease): Boolean =
        UpdatePackage.isValid(file) && (release.sha256 == null || release.sha256.equals(UpdatePackage.sha256(file), ignoreCase = true))

    /** Used only when the updater helper is missing: show the package so it can be extracted by hand. */
    private fun openPackageForManualInstall(file: File) {
        runCatching { Desktop.getDesktop().open(file.parentFile) }
        _state.update { UpdateState.Failed("Extract the opened zip over the installation folder to update by hand.", userInitiated = true) }
    }
}
