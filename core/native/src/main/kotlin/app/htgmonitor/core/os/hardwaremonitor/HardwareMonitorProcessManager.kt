package app.htgmonitor.core.os.hardwaremonitor

import app.htgmonitor.core.common.reporting.ApplicationParams
import app.htgmonitor.core.os.util.isDev
import app.htgmonitor.core.os.win32.HiddenProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.*

object HardwareMonitorProcessManager {
    private const val SERVICE_NAME = "svhtgmonitor"
    private const val MONITOR_EXE = "HardwareMonitor.exe"
    private const val FRAME_COUNTER_EXE = "presentmon.exe"

    /** Set while the monitor is starting, so two starts cannot race each other. */
    @Volatile
    private var starting = false
    private var hidden: HiddenProcess.Started? = null
    private var visible: Process? = null

    /** The monitor executable inside this installation. */
    fun monitorExecutable(): File {
        val installed = File(ApplicationParams.installDirectory, "app${File.separator}resources${File.separator}$MONITOR_EXE")
        if (!isDev() || installed.isFile) return installed
        return File(
            ApplicationParams.installDirectory,
            "HardwareMonitor${File.separator}HardwareMonitor${File.separator}bin${File.separator}Release${File.separator}net8.0${File.separator}win-x64${File.separator}native${File.separator}$MONITOR_EXE",
        )
    }

    fun start() {
        if (starting) return
        starting = true
        try {
            stop()
            val executable = monitorExecutable()

            // Preferred: no console window. The monitor's log lines still reach the app's log view.
            hidden = HiddenProcess.start("\"${executable.absolutePath}\"", executable.parentFile?.absolutePath) { System.out.println(it) }
            if (hidden != null) return

            // Fallback for when the hidden start is refused.
            val process = ProcessBuilder().command("cmd.exe", "/c", executable.absolutePath).start()
            visible = process
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    Scanner(process.inputStream).use { scanner -> while (scanner.hasNextLine()) System.out.println(scanner.nextLine()) }
                } catch (_: Exception) {
                }
            }
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    Scanner(process.errorStream).use { scanner -> while (scanner.hasNextLine()) System.err.println(scanner.nextLine()) }
                } catch (_: Exception) {
                }
            }
        } finally {
            starting = false
        }
    }

    /**
     * Ends everything this installation started: the monitor and the frame
     * counter it runs, plus any copy left behind by an earlier run that did
     * not shut down cleanly.
     */
    fun stop() {
        hidden?.process?.let { endProcessTree(it) }
        hidden?.close()
        hidden = null
        visible?.let { endProcessTree(it.toHandle()) }
        visible = null
        endLeftovers()
    }

    /** [stop] plus the background service, when the app is not running in service mode. */
    fun stopEverything() {
        stop()
        if (!ApplicationParams.isAutostart) stopService()
    }

    private fun endProcessTree(root: ProcessHandle) {
        val tree = root.descendants().toList() + root
        tree.forEach { runCatching { it.destroy() } }
        waitForExit(tree)
        tree.filter { it.isAlive }.forEach { runCatching { it.destroyForcibly() } }
    }

    /** Programs of this installation that are still running although we did not start them. */
    private fun endLeftovers() {
        val installDirectory = ApplicationParams.installDirectory
        val names = setOf(MONITOR_EXE, FRAME_COUNTER_EXE)
        val leftovers = ProcessHandle.allProcesses()
            .filter { process ->
                val command = runCatching { process.info().command() }.getOrNull()
                command?.isPresent == true && isOurs(command.get(), names, installDirectory)
            }
            .toList()
        leftovers.forEach { runCatching { it.destroy() } }
        waitForExit(leftovers)
        leftovers.filter { it.isAlive }.forEach { runCatching { it.destroyForcibly() } }
    }

    private fun isOurs(command: String, names: Set<String>, installDirectory: File): Boolean {
        val executable = File(command)
        val inThisInstall = executable.absolutePath.startsWith(installDirectory.absolutePath, ignoreCase = true)
        return names.any { it.equals(executable.name, ignoreCase = true) } && inThisInstall
    }

    private fun waitForExit(processes: List<ProcessHandle>) {
        val deadline = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < deadline && processes.any { it.isAlive }) {
            Thread.sleep(50)
        }
    }

    fun createService() {
        val executable = monitorExecutable()
        runHidden("sc.exe create $SERVICE_NAME displayname= \"HTG Monitor Service\" binPath= \"${executable.absolutePath}\" start= auto group= LocalServiceNoNetworkFirewall")
    }

    fun stopService() {
        runHidden("sc.exe stop $SERVICE_NAME")
    }

    fun deleteService() {
        runHidden("sc.exe delete $SERVICE_NAME")
    }

    private fun runHidden(commandLine: String) {
        if (HiddenProcess.runAndWait(commandLine) != null) return
        runCatching { ProcessBuilder().command("cmd.exe", "/c", commandLine).start() }
    }
}
