package app.htgmonitor.target.desktop

import app.htgmonitor.core.common.hardwaremonitor.DetectedGpu
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.target.desktop.ui.settings.tabs.stats.gpuSourceLabels
import kotlin.test.Test
import kotlin.test.assertEquals

class GpuSourceLabelsTest {

    private fun gpu(name: String, integrated: Boolean = false, id: String = "/gpu/0") = DetectedGpu(
        hardware = HardwareMonitorData.Hardware(name, id, HardwareMonitorData.HardwareType.GpuNvidia),
        temp = null, usage = null, vramUsage = null, vramUsed = null, vramTotal = null, power = null,
        isIntegrated = integrated,
    )

    @Test
    fun `integrated graphics are marked so auto makes sense`() {
        val labels = gpuSourceLabels(
            listOf(gpu("NVIDIA GeForce RTX 4070"), gpu("Intel_R_ UHD Graphics 770", integrated = true, id = "/gpu/1"))
        )

        assertEquals(listOf("NVIDIA GeForce RTX 4070", "Intel_R_ UHD Graphics 770 (integrated)"), labels)
    }

    @Test
    fun `two cards with the same name are numbered`() {
        val labels = gpuSourceLabels(
            listOf(gpu("NVIDIA GeForce RTX 3090", id = "/gpu-nvidia/0"), gpu("NVIDIA GeForce RTX 3090", id = "/gpu-nvidia/1"))
        )

        assertEquals(listOf("NVIDIA GeForce RTX 3090 #1", "NVIDIA GeForce RTX 3090 #2"), labels)
    }

    @Test
    fun `a single card keeps its plain name`() {
        assertEquals(listOf("AMD Radeon RX 7900 XTX"), gpuSourceLabels(listOf(gpu("AMD Radeon RX 7900 XTX"))))
    }
}
