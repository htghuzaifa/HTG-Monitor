package app.htgmonitor.core.common.reporting

import java.io.File

object ApplicationParams {


    private var _isAutoStart = false
    val isAutostart: Boolean
        get() = _isAutoStart

    fun parse(args: Array<out String>) {
        _isAutoStart = args.contains("--autostart")
    }

    /**
     * The folder that holds the launcher: "Program Files\htgmonitor" for an
     * installed copy, or wherever a portable copy was unpacked. Both have the
     * same layout, so updates treat them identically.
     */
    val installDirectory: File
        get() = System.getProperty("jpackage.app-path")?.let { File(it).parentFile }
            ?: File("").absoluteFile
}