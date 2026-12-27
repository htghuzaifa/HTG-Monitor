package app.htgmonitor.target.desktop

import app.htgmonitor.core.common.process.singleInstance
import app.htgmonitor.core.common.reporting.ApplicationParams
import app.htgmonitor.core.os.ProcessManager
import app.htgmonitor.core.os.util.isDev
import app.htgmonitor.core.os.win32.WindowsService
import app.htgmonitor.core.os.PREFERENCE_PERMISSION_CONSENT
import app.htgmonitor.core.os.PreferencesRepository

fun main(vararg args: String) = singleInstance(args) {
    if (PreferencesRepository.getPreferenceBoolean(PREFERENCE_PERMISSION_CONSENT, false)) {
        WindowsService.tryElevateProcess(ApplicationParams.isAutostart)

        if (isDev()) {
            Runtime.getRuntime().addShutdownHook(Thread {
                ProcessManager.stop()
            })
        } else {
            KeyboardManager.registerKeyboardHook()
        }

        if (!ApplicationParams.isAutostart) {
            ProcessManager.start()
        }
    }

    composeApp()
}
