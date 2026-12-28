package app.htgmonitor.core.common.reporting

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ApplicationParamsTest {

    @AfterTest
    fun reset() {
        System.clearProperty("jpackage.app-path")
    }

    @Test
    fun `installed copy - the folder the launcher runs from, whatever the working folder is`() {
        val install = File("C:/Program Files/htgmonitor").absoluteFile

        System.setProperty("jpackage.app-path", File(install, "htgmonitor.exe").path)

        assertEquals(install, ApplicationParams.installDirectory)
    }

    @Test
    fun `portable copy - same rule, wherever it was unpacked`() {
        val portable = File("D:/Downloads/htgmonitor").absoluteFile

        System.setProperty("jpackage.app-path", File(portable, "htgmonitor.exe").path)

        assertEquals(portable, ApplicationParams.installDirectory)
    }

    @Test
    fun `both layouts put the updater in the same place`() {
        val installed = File("C:/Program Files/htgmonitor").absoluteFile
        val portable = File("D:/Downloads/htgmonitor").absoluteFile

        val installedUpdater = File(installed, "app").resolve("resources").resolve("Updater.exe")
        val portableUpdater = File(portable, "app").resolve("resources").resolve("Updater.exe")

        assertEquals("app/resources/Updater.exe", installedUpdater.relativeTo(installed).path.replace(File.separatorChar, '/'))
        assertEquals(installedUpdater.relativeTo(installed), portableUpdater.relativeTo(portable))
    }

    @Test
    fun `without a launcher (development) the working folder is used`() {
        System.clearProperty("jpackage.app-path")

        assertEquals(File("").absoluteFile, ApplicationParams.installDirectory)
    }
}
