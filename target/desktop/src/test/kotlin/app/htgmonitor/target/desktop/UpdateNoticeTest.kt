package app.htgmonitor.target.desktop

import app.htgmonitor.target.desktop.ui.components.noticeKey
import app.htgmonitor.updater.UpdateState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdateNoticeTest {

    @Test
    fun `nothing is shown while checking or when up to date`() {
        assertNull(UpdateState.Checking.noticeKey())
        assertNull(UpdateState.UpToDate.noticeKey())
    }

    @Test
    fun `a background check that fails stays silent, a failed click is shown`() {
        assertNull(UpdateState.Failed("offline").noticeKey())
        assertEquals("failed", UpdateState.Failed("download broke", userInitiated = true).noticeKey())
    }

    @Test
    fun `each step of an update is its own notice`() {
        assertEquals("available:1.5.0", UpdateState.Available("1.5.0").noticeKey())
        assertEquals("downloading", UpdateState.Downloading("1.5.0", 0.4f).noticeKey())
        assertEquals("downloaded:1.5.0", UpdateState.Downloaded("1.5.0", File("x.zip")).noticeKey())
        assertEquals("available:1.6.0", UpdateState.Available("1.6.0").noticeKey(), "a newer release is a new notice")
    }
}
