package app.htgmonitor.core.os.win32

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import java.awt.Component
import kotlin.math.abs

object FullscreenService {

    private val HWND_TOPMOST = HWND(Pointer.createConstant(-1))

    private val excludedClasses = listOf(
        "Windows.UI.Core.CoreWindow",
        "ApplicationFrameWindow",
        "Progman",
        "WorkerW",
    )

    private var overlayWindow: Component? = null
    private var watcher: Thread? = null

    /** Safe mode default: only ever touch our own overlay window. */
    @Volatile
    private var borderlessEnabled = false

    private class WindowState(
        val style: Int,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )

    private val tracked = HashMap<HWND, WindowState>()
    private val failures = HashMap<HWND, Int>()

    fun start(overlay: Component) {
        overlayWindow = overlay
        if (watcher?.isAlive == true) return

        watcher = Thread {
            while (!Thread.currentThread().isInterrupted) {
                try {
                    runCycle()
                } catch (_: Exception) {
                }
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        }.apply {
            name = "fullscreen-watcher"
            isDaemon = true
            start()
        }
    }

    /** Opt-in compatibility mode: restyle the fullscreen window in front so it becomes borderless. */
    fun setBorderlessEnabled(value: Boolean) {
        borderlessEnabled = value
    }

    fun stop() {
        watcher?.interrupt()
        watcher = null
        tracked.clear()
        failures.clear()
    }

    private fun runCycle() {
        val overlay = overlayWindow ?: return
        if (!overlay.isShowing) return

        val hwnd = User32.INSTANCE.GetForegroundWindow() ?: return
        if (isSameProcess(hwnd)) return
        if (!isFullscreenWindow(hwnd)) return

        // Always: keep our own window above the fullscreen app in front.
        keepOverlayOnTop(overlay)
        // Opt-in only: this changes another program's window.
        if (borderlessEnabled) convertToBorderless(hwnd)
    }

    private fun keepOverlayOnTop(overlay: Component) {
        val overlayPointer = Native.getComponentPointer(overlay) ?: return
        if (overlayPointer == Pointer.NULL) return

        val hwnd = HWND(overlayPointer)
        User32.INSTANCE.SetWindowPos(
            hwnd,
            HWND_TOPMOST,
            0,
            0,
            0,
            0,
            WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or WinUser.SWP_NOACTIVATE
        )
    }

    private fun convertToBorderless(hwnd: HWND) {
        val style = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_STYLE)
        val windowRect = RECT()
        if (!User32.INSTANCE.GetWindowRect(hwnd, windowRect)) return

        val known = tracked[hwnd]
        if (known != null && known.style == style &&
            known.left == windowRect.left && known.top == windowRect.top &&
            known.right == windowRect.right && known.bottom == windowRect.bottom
        ) {
            return
        }

        if ((failures[hwnd] ?: 0) >= 3) return

        val monitor = User32.INSTANCE.MonitorFromWindow(hwnd, WinUser.MONITOR_DEFAULTTONEAREST) ?: return
        val info = WinUser.MONITORINFO().apply { cbSize = size() }
        if (!User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) return

        val monitorRect = info.rcMonitor
        val newStyle = (style and (WinUser.WS_CAPTION or WinUser.WS_THICKFRAME).inv()) or WinUser.WS_VISIBLE
        val previousStyle = User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_STYLE, newStyle)
        if (previousStyle == 0) {
            failures[hwnd] = (failures[hwnd] ?: 0) + 1
            return
        }

        User32.INSTANCE.SetWindowPos(
            hwnd,
            null,
            monitorRect.left,
            monitorRect.top,
            monitorRect.right - monitorRect.left,
            monitorRect.bottom - monitorRect.top,
            WinUser.SWP_NOZORDER or WinUser.SWP_NOACTIVATE or WinUser.SWP_FRAMECHANGED
        )

        tracked[hwnd] = WindowState(
            newStyle,
            monitorRect.left,
            monitorRect.top,
            monitorRect.right,
            monitorRect.bottom,
        )
        failures.remove(hwnd)
    }

    private fun isSameProcess(hwnd: HWND): Boolean {
        val processId = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, processId)
        return processId.value == Kernel32.INSTANCE.GetCurrentProcessId()
    }

    private fun isFullscreenWindow(hwnd: HWND): Boolean {
        val className = CharArray(128)
        val classNameLength = User32.INSTANCE.GetClassName(hwnd, className, className.size)
        if (classNameLength > 0) {
            val name = String(className, 0, classNameLength)
            if (excludedClasses.any { it.equals(name, ignoreCase = true) }) return false
        }

        val style = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_STYLE)
        if (style and WinUser.WS_VISIBLE == 0) return false
        if (style and WinUser.WS_CHILD != 0) return false
        if (style and WinUser.WS_CAPTION != 0) return false

        val windowRect = RECT()
        if (!User32.INSTANCE.GetWindowRect(hwnd, windowRect)) return false

        val monitor = User32.INSTANCE.MonitorFromWindow(hwnd, WinUser.MONITOR_DEFAULTTONEAREST) ?: return false
        val info = WinUser.MONITORINFO().apply { cbSize = size() }
        if (!User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) return false

        val monitorRect = info.rcMonitor
        return abs(windowRect.left - monitorRect.left) <= 8 &&
                abs(windowRect.top - monitorRect.top) <= 8 &&
                abs(windowRect.right - monitorRect.right) <= 8 &&
                abs(windowRect.bottom - monitorRect.bottom) <= 8
    }
}
