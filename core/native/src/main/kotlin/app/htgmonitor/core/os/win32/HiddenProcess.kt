package app.htgmonitor.core.os.win32

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.platform.win32.WinDef.DWORD
import com.sun.jna.platform.win32.WinNT.HANDLE
import com.sun.jna.platform.win32.WinNT.HANDLEByReference
import com.sun.jna.ptr.IntByReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/**
 * Starts console programs without a console window.
 *
 * Java's ProcessBuilder gives a console program its own window whenever the
 * parent has none, which is why a black box used to sit on screen while the
 * monitor ran. This uses the Win32 flag that creates no window instead.
 */
object HiddenProcess {

    private const val CREATE_NEW_PROCESS_GROUP = 0x00000200

    /** A started program. [close] releases the Win32 handle; the program keeps running. */
    class Started(val processId: Long, val processHandle: HANDLE) : AutoCloseable {
        val process: ProcessHandle? get() = ProcessHandle.of(processId).orElse(null)

        override fun close() {
            Kernel32.INSTANCE.CloseHandle(processHandle)
        }
    }

    /**
     * Runs [commandLine] (already quoted) with no window and returns it, or
     * null when Windows refuses, so the caller can fall back to ProcessBuilder.
     *
     * @param onOutput receives every complete line the program prints.
     */
    fun start(commandLine: String, workingDirectory: String?, onOutput: ((String) -> Unit)? = null): Started? {
        val childEnd = HANDLEByReference()
        val parentEnd = HANDLEByReference()

        if (onOutput != null) {
            // Both ends start out private; only the child's end is made inheritable.
            // If the parent's end leaked into the child the pipe would never close.
            val privateAttributes = WinBase.SECURITY_ATTRIBUTES().apply {
                dwLength = DWORD(size().toLong())
                bInheritHandle = false
            }
            if (!Kernel32.INSTANCE.CreatePipe(parentEnd, childEnd, privateAttributes, 0)) return null
            Kernel32.INSTANCE.SetHandleInformation(childEnd.value, WinBase.HANDLE_FLAG_INHERIT, WinBase.HANDLE_FLAG_INHERIT)
        }

        val startupInfo = WinBase.STARTUPINFO().apply {
            cb = DWORD(size().toLong())
            dwFlags = if (onOutput != null) WinBase.STARTF_USESTDHANDLES else 0
            hStdInput = null
            hStdOutput = childEnd.value
            hStdError = childEnd.value
        }

        val processInfo = WinBase.PROCESS_INFORMATION()
        val started = Kernel32.INSTANCE.CreateProcessW(
            /* lpApplicationName */ null,
            /* lpCommandLine */ (commandLine + "\u0000").toCharArray(),
            /* lpProcessAttributes */ null,
            /* lpThreadAttributes */ null,
            /* bInheritHandles */ true,
            /* dwCreationFlags */ DWORD((WinBase.CREATE_NO_WINDOW or CREATE_NEW_PROCESS_GROUP).toLong()),
            /* lpEnvironment */ null,
            /* lpCurrentDirectory */ workingDirectory,
            /* lpStartupInfo */ startupInfo,
            /* lpProcessInformation */ processInfo,
        )

        if (!started) {
            closeQuietly(childEnd.value)
            closeQuietly(parentEnd.value)
            return null
        }

        // The parent holds its own copy of the child's end; closing it lets the pipe
        // end when the child exits, instead of staying open forever.
        closeQuietly(childEnd.value)
        Kernel32.INSTANCE.CloseHandle(processInfo.hThread)
        if (onOutput != null) parentEnd.value?.let { readLines(it, onOutput) }

        return Started(processInfo.dwProcessId.toLong(), processInfo.hProcess)
    }

    /** Runs a program to completion with no window and returns its exit code, or null when it could not be started or finish in time. */
    fun runAndWait(commandLine: String, timeoutMillis: Long = 10000): Int? {
        val started = start(commandLine, null) ?: return null
        return try {
            val kernel = Kernel32.INSTANCE
            val wait = kernel.WaitForSingleObject(started.processHandle, timeoutMillis.toInt().coerceAtMost(Int.MAX_VALUE))
            if (wait != 0 /* WAIT_OBJECT_0 */) return null
            val exitCode = IntByReference()
            if (!kernel.GetExitCodeProcess(started.processHandle, exitCode)) return null
            exitCode.value
        } finally {
            started.close()
        }
    }

    private fun readLines(pipe: HANDLE, onOutput: (String) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val buffer = ByteArray(8192)
                val read = IntByReference()
                val pending = ByteArrayOutputStream()
                while (Kernel32.INSTANCE.ReadFile(pipe, buffer, buffer.size, read, null) && read.value > 0) {
                    val chunk = pending.toByteArray() + buffer.copyOf(read.value)
                    pending.reset()
                    var lineStart = 0
                    for (i in chunk.indices) {
                        if (chunk[i] == '\n'.code.toByte()) {
                            onOutput(String(chunk, lineStart, i - lineStart, Charsets.UTF_8).trimEnd('\r'))
                            lineStart = i + 1
                        }
                    }
                    if (lineStart < chunk.size) pending.write(chunk, lineStart, chunk.size - lineStart)
                }
                if (pending.size() > 0) onOutput(pending.toString("UTF-8"))
            } catch (_: Exception) {
                // the program ended or the pipe broke; nothing more to read
            } finally {
                closeQuietly(pipe)
            }
        }
    }

    private fun closeQuietly(handle: HANDLE?) {
        if (handle != null) runCatching { Kernel32.INSTANCE.CloseHandle(handle) }
    }
}
