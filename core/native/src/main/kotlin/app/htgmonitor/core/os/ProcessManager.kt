package app.htgmonitor.core.os

import app.htgmonitor.core.os.hardwaremonitor.HardwareMonitorProcessManager

object ProcessManager {

    fun start() {
        HardwareMonitorProcessManager.start()
    }

    fun stop() {
        HardwareMonitorProcessManager.stop()
    }
}