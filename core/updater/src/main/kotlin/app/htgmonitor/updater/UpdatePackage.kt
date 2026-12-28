package app.htgmonitor.updater

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Checks and launch-arguments for applying an update package. Pure logic,
 * so it can be tested without network or a Windows machine.
 */
object UpdatePackage {

    /** File every HTG Monitor package has, right below its top-level folder. */
    private const val MARKER = "app/htgmonitor.cfg"

    /**
     * A package is usable when it is a zip archive holding the app. This
     * rejects the usual failure modes before anything is installed: an HTML
     * error page saved as ".zip", a truncated download, or a different file.
     */
    fun isValid(file: File): Boolean {
        if (!file.isFile || file.length() == 0L) return false
        return runCatching {
            ZipFile(file).use { zip ->
                zip.entries().asSequence()
                    .filterNot { it.isDirectory }
                    .map { it.name.replace('\\', '/') }
                    .any { it.endsWith(MARKER, ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** The helper that swaps the files while the app itself is not running. */
    fun updaterExecutable(installDir: File): File = File(installDir, "app${File.separator}resources${File.separator}Updater.exe")

    /**
     * Command line for Updater.exe:
     * --package the downloaded zip, --path the folder holding the launcher,
     * --pid the app process to wait for, --launch the launcher's file name,
     * --autostart whether the app was started in service mode.
     */
    fun updaterCommand(
        updater: File,
        packageFile: File,
        installDir: File,
        appPid: Long,
        autostart: Boolean,
        launcherName: String,
    ): List<String> = listOf(
        updater.absolutePath,
        "--package=${packageFile.absolutePath}",
        "--path=${installDir.absolutePath}",
        "--pid=$appPid",
        "--launch=$launcherName",
        "--autostart=$autostart",
    )
}
