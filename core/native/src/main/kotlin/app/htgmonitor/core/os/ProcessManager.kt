package app.htgmonitor.core.os

import app.htgmonitor.core.os.hardwaremonitor.HardwareMonitorProcessManager

object ProcessManager {

    fun start() {
        HardwareMonitorProcessManager.start()
    }

    /** Ends everything HTG Monitor started, including leftovers from earlier runs. */
    fun stop() {
        HardwareMonitorProcessManager.stopEverything()
    }
}
