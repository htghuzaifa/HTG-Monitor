package app.htgmonitor.target.desktop

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.application
import androidx.lifecycle.viewmodel.compose.viewModel
import app.htgmonitor.core.os.ProcessManager
import app.htgmonitor.target.desktop.ui.overlay.OverlayWindow
import app.htgmonitor.target.desktop.ui.settings.SettingsWindow
import kotlin.system.exitProcess

fun composeApp() = application {
    val viewModel: MainViewModel = viewModel(ApplicationViewModelStoreOwner)

    val state by viewModel.state.collectAsState(MainState())

    var overlayPosition by remember {
        mutableStateOf(
            IntOffset(
                state.overlaySettings.positionX,
                state.overlaySettings.positionY
            )
        )
    }

    // The one way to leave the app: stop everything it started, then end the process
    // for real. Closing a window alone does not end a desktop app that has a tray icon.
    val quitApplication: () -> Unit = {
        runCatching { ProcessManager.stop() }
        exitProcess(0)
    }

    OverlayWindow(
        onPositionChanged = {
            if (!state.overlaySettings.isPositionLocked) {
                overlayPosition = it
            }
        },
        onQuitRequest = quitApplication,
    )

    SettingsWindow(
        isDarkTheme = state.overlaySettings.isDarkTheme,
        getOverlayPosition = { overlayPosition },
        onQuitRequest = quitApplication,
    )
}