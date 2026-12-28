package app.htgmonitor.target.desktop.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import app.htgmonitor.core.os.PREFERENCE_START_MINIMIZED
import app.htgmonitor.core.os.PreferencesRepository
import java.awt.GraphicsEnvironment
import kotlin.math.min

@Composable
fun ApplicationScope.SettingsWindow(
    isDarkTheme: Boolean,
    getOverlayPosition: () -> IntOffset,
    onQuitRequest: () -> Unit,
) {
    val maximumWindowBounds = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.height }
    val minimumHeight = remember { min(800, maximumWindowBounds) }
    var isVisible by remember {
        mutableStateOf(!PreferencesRepository.getPreferenceBoolean(PREFERENCE_START_MINIMIZED, false))
    }
    val icon = painterResource("imgs/logo.png")
    val state = rememberWindowState().apply {
        size = DpSize(650.dp, minimumHeight.dp)
    }

    Window(
        state = state,
        onCloseRequest = { isVisible = false },
        icon = icon,
        visible = isVisible,
        title = "HTG Monitor",
        // The window has a fixed size; allowing a resize only produced a snap-back jitter.
        resizable = false,
        undecorated = true,
        transparent = true,
    ) {
        // Coming back from the tray must put the window in front, not just make it visible somewhere behind.
        LaunchedEffect(isVisible) {
            if (isVisible) {
                window.toFront()
                window.requestFocus()
            }
        }

        Settings(
            isDarkTheme = isDarkTheme,
            onCloseRequest = { isVisible = false },
            onMinimizeRequest = { state.isMinimized = true },
            onQuitRequest = onQuitRequest,
            getOverlayPosition = getOverlayPosition,
        )
    }

    if (!isVisible) {
        Tray(
            icon = icon,
            tooltip = "HTG Monitor",
            onAction = { isVisible = true },
            menu = {
                Item("Open HTG Monitor", onClick = { isVisible = true })
                Item("Quit HTG Monitor", onClick = onQuitRequest)
            },
        )
    }
}
