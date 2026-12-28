package app.htgmonitor.target.desktop.ui.settings.tabs

import FilledButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.htgmonitor.core.designsystem.LocalColorScheme
import app.htgmonitor.core.designsystem.LocalTypography
import app.htgmonitor.target.desktop.model.OverlaySettings
import app.htgmonitor.target.desktop.ui.components.HotKeySymbol
import app.htgmonitor.target.desktop.ui.components.section.CollapsibleSection
import app.htgmonitor.target.desktop.ui.components.section.ToggleSection
import app.htgmonitor.target.desktop.ui.settings.SettingsEvent
import app.htgmonitor.updater.Links
import java.io.File

@Composable
internal fun HelpSettingsUi(
    logSink: String,
    overlaySettings: OverlaySettings,
    onEvent: (SettingsEvent) -> Unit
) {
    Column(
        modifier = Modifier.padding(bottom = 8.dp, top = 20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CollapsibleSection(
            title = "HOW TO SETUP",
        ) {
            StyledNumberedList(
                "Run it. Your CPU, graphics card, memory and network adapter are detected on their own",
                "Pick what the overlay shows in the Stats tab",
                "Enjoy"
            )
        }

        CollapsibleSection(title = "GAME SAFETY") {
            BulletList(
                listOf(
                    "HTG Monitor never injects anything into a game: no DLLs, no hooks, no reading or writing of game memory.",
                    "Frame rates come from Intel PresentMon, which only listens to the Windows event trace that every program can read.",
                    "The overlay is an ordinary always-on-top window of its own. Safe mode is on by default, which means HTG Monitor never touches another program's window.",
                    "Hardware sensors are read by LibreHardwareMonitor, the same library many monitoring tools use. A few anti-cheats block the kernel driver it needs (Vanguard, FACEIT) - then temperatures simply stay empty. That is a block, not a ban.",
                )
            )
        }

        CollapsibleSection(title = "CURRENT LIMITATIONS") {
            BulletList(
                listOf(
                    "Games running in true exclusive fullscreen cannot be covered by any overlay. Use borderless or windowed mode, which every modern game offers.",
                    "Anti-cheat protected games may hide their frame rate from every monitoring tool. Nothing is bypassed; the counter stays at 0 for those titles.",
                )
            )
        }

        CollapsibleSection(
            title = "FREQUENTLY ASKED QUESTIONS",
        ) {
            FrequentlyAskedQuestions(
                "A sensor shows \"Not detected on this PC\"" to buildAnnotatedString {
                    append("Nothing is wrong with the app: that piece of hardware does not publish that reading (some CPUs have no temperature sensor, some graphics cards no power draw). Uncheck it in Stats and the overlay skips it.")
                },
                "The overlay is hidden by a specific game" to buildAnnotatedString {
                    append("Switch the game to borderless or windowed mode. If that is not possible, turn on \"Borderless mode for games that hide the overlay\" in Settings.")
                },
                "Nothing shows up at all" to buildAnnotatedString {
                    append("Run HTG Monitor as administrator. If that does not help, launch the app with ")
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                        append("--verbose (eg: htgmonitor.exe --verbose)")
                    }
                    append(" and report the problem on ")
                    pushStringAnnotation("click", Links.ISSUES)
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                        append("GitHub Issues")
                    }
                    pop()
                    append(" with the saved logs from Application Logs below.")
                },
                "Still has questions?" to buildAnnotatedString {
                    append("Ask on ")
                    pushStringAnnotation("click", Links.ISSUES)
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                        append("GitHub Issues")
                    }
                    pop()
                },
            )
        }

        CollapsibleSection(title = "HOTKEYS") {
            Hotkey(label = "Toggle the overlay", "F10")
            Hotkey(label = "Toggle data recording", "F11")
        }

        ToggleSection(
            title = "Application Logs",
            isEnabled = overlaySettings.isLoggingEnabled,
            onSwitchToggle = { onEvent(SettingsEvent.ToggleLoggingEnabled) }
        ) {
            FilledButton(label = "Save logs to text") {
                File("htgmonitor.${System.currentTimeMillis()}.log").printWriter()
                    .use { it.print(logSink) }
            }
            SelectionContainer {
                Text(
                    text = logSink,
                    style = LocalTypography.current.labelM,
                    color = LocalColorScheme.current.text.heading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LocalColorScheme.current.background.surfaceSunkenSubtle)
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun Hotkey(label: String, key: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                color = LocalColorScheme.current.text.heading,
                style = LocalTypography.current.labelLMedium,
                modifier = Modifier.wrapContentHeight(),
            )
        }
        HotKeySymbol(listOf("Ctrl", "Alt", key))
    }
}

@Composable
private fun BulletList(
    items: List<String>,
) {
    val bullet = "\u2022"
    val paragraphStyle = ParagraphStyle(textIndent = TextIndent(restLine = 12.sp))
    Text(
        text = buildAnnotatedString {
            items.forEach {
                withStyle(style = paragraphStyle) {
                    append(bullet)
                    append("  ")
                    append(it)
                }
            }
        },
        style = LocalTypography.current.labelLMedium,
        color = LocalColorScheme.current.text.heading,
    )
}

@Composable
private fun StyledNumberedList(
    vararg items: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${index + 1}",
                    style = LocalTypography.current.labelSSemiBold,
                    textAlign = TextAlign.Center,
                    color = LocalColorScheme.current.text.inverse,
                    modifier = Modifier
                        .background(LocalColorScheme.current.background.brand, CircleShape)
                        .size(26.dp)
                        .wrapContentHeight()
                )
                Text(
                    text = item,
                    style = LocalTypography.current.labelLMedium,
                    color = LocalColorScheme.current.text.heading,
                )
            }
        }
    }
}

@Composable
private fun FrequentlyAskedQuestions(
    vararg items: Pair<String, AnnotatedString>
) {
    val uriHandler = LocalUriHandler.current

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEachIndexed { index, pair ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = buildAnnotatedString {
                        append("${index + 1}.")
                        append("  ")
                        append(pair.first)
                    },
                    style = LocalTypography.current.labelLMedium,
                    color = LocalColorScheme.current.text.heading,
                )
                Row {
                    Spacer(modifier = Modifier.width(16.dp))
                    ClickableText(
                        text = pair.second,
                        style = LocalTypography.current.labelL.copy(
                            color = LocalColorScheme.current.text.paragraph1,
                        ),
                        onClick = { offset ->
                            pair.second.getStringAnnotations("click", offset, offset).firstOrNull()?.let {
                                uriHandler.openUri(it.item)
                            }
                        }
                    )
                }
            }
        }
    }
}