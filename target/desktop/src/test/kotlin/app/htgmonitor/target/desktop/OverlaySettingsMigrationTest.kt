package app.htgmonitor.target.desktop

import app.htgmonitor.target.desktop.data.overlaySettingsJson
import app.htgmonitor.target.desktop.model.OverlaySettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Settings written by versions before auto-detection contain per-sensor
 * "customReadingId" keys. They must still load, keeping the user's toggles.
 */
class OverlaySettingsMigrationTest {

    @Test
    fun `old settings with custom reading ids still load`() {
        val oldJson = """
            {
                "isDarkTheme": true,
                "isHorizontal": false,
                "isCompact": false,
                "positionIndex": 3,
                "selectedDisplayIndex": 1,
                "netGraph": true,
                "progressType": "Bar",
                "positionX": 120,
                "positionY": 80,
                "isPositionLocked": false,
                "opacity": 0.8,
                "fontScale": 1.2,
                "pollingRate": 250,
                "isLoggingEnabled": false,
                "fullscreenFix": true,
                "sensors": {
                    "framerate": {"isEnabled": true, "customReadingId": "", "onePercentLow": false},
                    "frametime": {"isEnabled": false, "customReadingId": ""},
                    "cpuTemp": {"isEnabled": true, "customReadingId": "/intelcpu/0/temperature/1", "boundaries": {"low": 50, "medium": 70, "high": 90}},
                    "cpuUsage": {"isEnabled": true, "customReadingId": "/intelcpu/0/load/0", "boundaries": {"low": 40, "medium": 70, "high": 90}},
                    "cpuConsumption": {"isEnabled": false, "customReadingId": "/intelcpu/0/power/0"},
                    "gpuTemp": {"isEnabled": true, "customReadingId": "/gpu-nvidia/0/temperature/0", "boundaries": {"low": 55, "medium": 75, "high": 90}},
                    "gpuUsage": {"isEnabled": true, "customReadingId": "/gpu-nvidia/0/load/0", "boundaries": {"low": 50, "medium": 80, "high": 95}},
                    "vramUsage": {"isEnabled": true, "customReadingId": "/gpu-nvidia/0/load/4", "boundaries": {"low": 50, "medium": 80, "high": 95}},
                    "gpuConsumption": {"isEnabled": true, "customReadingId": "/gpu-nvidia/0/power/0"},
                    "totalVramUsed": {"isEnabled": true, "customReadingId": "/gpu-nvidia/0/smalldata/0"},
                    "ramUsage": {"isEnabled": true, "customReadingId": "", "boundaries": {"low": 60, "medium": 80, "high": 90}},
                    "upRate": {"isEnabled": true, "customReadingId": "/nic/0/throughput/1"},
                    "downRate": {"isEnabled": true, "customReadingId": "/nic/0/throughput/0"}
                }
            }
        """.trimIndent()

        val settings = overlaySettingsJson.decodeFromString<OverlaySettings>(oldJson)

        // the user's actual preferences survive the upgrade
        assertTrue(settings.isDarkTheme)
        assertFalse(settings.isHorizontal)
        assertEquals(3, settings.positionIndex)
        assertTrue(settings.netGraph)
        assertEquals(0.8f, settings.opacity)
        assertEquals(250, settings.pollingRate)
        assertFalse(settings.sensors.framerate.onePercentLow)
        assertTrue(settings.sensors.cpuTemp.isEnabled)
        assertEquals(50, settings.sensors.cpuTemp.boundaries.low)
        assertTrue(settings.sensors.gpuConsumption.isEnabled)
        assertFalse(settings.sensors.cpuConsumption.isEnabled)

        // the new gpu selection starts in auto mode
        assertEquals("", settings.selectedGpuIdentifier)

        // the old fullscreen "fix" touched other programs' windows; everyone moves to safe mode
        assertFalse(settings.borderlessCompatibility)
    }

    @Test
    fun `new settings round trip`() {
        val settings = OverlaySettings(selectedGpuIdentifier = "/gpu-intel/0")

        val decoded = overlaySettingsJson.decodeFromString<OverlaySettings>(
            overlaySettingsJson.encodeToString(OverlaySettings.serializer(), settings)
        )

        assertEquals(settings, decoded)
    }
}
