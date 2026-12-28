package app.htgmonitor.core.common.hardwaremonitor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SensorDetectionTest {

    private fun hardware(name: String, id: String, type: HardwareMonitorData.HardwareType) =
        HardwareMonitorData.Hardware(name, id, type)

    private fun sensor(
        hardwareId: String,
        name: String,
        type: HardwareMonitorData.SensorType,
        value: Float,
        id: String,
    ) = HardwareMonitorData.Sensor(name, id, hardwareId, type, value)

    private fun data(
        hardwares: List<HardwareMonitorData.Hardware>,
        sensors: List<HardwareMonitorData.Sensor>,
    ) = HardwareMonitorData(0L, hardwares, sensors, emptyList())

    // ---------------------------------------------------------------- CPU

    @Test
    fun `intel cpu sensors are detected`() {
        val cpu = hardware("Intel Core i7-12700K", "/intelcpu/0", HardwareMonitorData.HardwareType.Cpu)
        val sensors = listOf(
            sensor("/intelcpu/0", "CPU Total", HardwareMonitorData.SensorType.Load, 12f, "l0"),
            sensor("/intelcpu/0", "CPU Core _1", HardwareMonitorData.SensorType.Load, 15f, "l1"),
            sensor("/intelcpu/0", "CPU Core _1", HardwareMonitorData.SensorType.Temperature, 41f, "t0"),
            sensor("/intelcpu/0", "CPU Package", HardwareMonitorData.SensorType.Temperature, 45f, "t1"),
            sensor("/intelcpu/0", "Distance to Tcase", HardwareMonitorData.SensorType.Temperature, 60f, "t2"),
            sensor("/intelcpu/0", "CPU Package", HardwareMonitorData.SensorType.Power, 45f, "p0"),
            sensor("/intelcpu/0", "CPU Cores", HardwareMonitorData.SensorType.Power, 30f, "p1"),
            sensor("/intelcpu/0", "CPU Core _1", HardwareMonitorData.SensorType.Power, 5f, "p2"),
        )

        val detected = data(listOf(cpu), sensors).detectSensors()

        assertEquals("t1", detected.cpuTemp?.Identifier)
        assertEquals("l0", detected.cpuUsage?.Identifier)
        assertEquals("p0", detected.cpuPower?.Identifier)
    }

    @Test
    fun `amd cpu sensors are detected`() {
        val cpu = hardware("AMD Ryzen 7 7800X3D", "/amdcpu/0", HardwareMonitorData.HardwareType.Cpu)
        val sensors = listOf(
            sensor("/amdcpu/0", "CPU Total", HardwareMonitorData.SensorType.Load, 10f, "l0"),
            sensor("/amdcpu/0", "Core _1", HardwareMonitorData.SensorType.Load, 12f, "l1"),
            // LibreHardwareMonitor reports "Tctl/Tdie", the backend sanitizer
            // rewrites the slash to an underscore.
            sensor("/amdcpu/0", "Tctl_Tdie", HardwareMonitorData.SensorType.Temperature, 55f, "t0"),
            sensor("/amdcpu/0", "CCD1 _TMAX_", HardwareMonitorData.SensorType.Temperature, 51f, "t1"),
            sensor("/amdcpu/0", "Package Power", HardwareMonitorData.SensorType.Power, 65f, "p0"),
            sensor("/amdcpu/0", "Core _SVI2 TFN_", HardwareMonitorData.SensorType.Power, 40f, "p1"),
            sensor("/amdcpu/0", "SoC _SVI2 TFN_", HardwareMonitorData.SensorType.Power, 10f, "p2"),
        )

        val detected = data(listOf(cpu), sensors).detectSensors()

        assertEquals("t0", detected.cpuTemp?.Identifier)
        assertEquals("l0", detected.cpuUsage?.Identifier)
        assertEquals("p0", detected.cpuPower?.Identifier)
    }

    // ---------------------------------------------------------------- GPU

    private fun nvidiaGpu(): Pair<HardwareMonitorData.Hardware, List<HardwareMonitorData.Sensor>> {
        val gpu = hardware("NVIDIA GeForce RTX 4070", "/gpu-nvidia/0", HardwareMonitorData.HardwareType.GpuNvidia)
        val sensors = listOf(
            sensor("/gpu-nvidia/0", "GPU Core", HardwareMonitorData.SensorType.Temperature, 61f, "gt0"),
            sensor("/gpu-nvidia/0", "GPU Hot Spot", HardwareMonitorData.SensorType.Temperature, 71f, "gt1"),
            sensor("/gpu-nvidia/0", "GPU Core", HardwareMonitorData.SensorType.Load, 55f, "gl0"),
            sensor("/gpu-nvidia/0", "GPU Memory Controller", HardwareMonitorData.SensorType.Load, 40f, "gl1"),
            sensor("/gpu-nvidia/0", "Video Engine", HardwareMonitorData.SensorType.Load, 12f, "gl2"),
            sensor("/gpu-nvidia/0", "D3D 3D", HardwareMonitorData.SensorType.Load, 57f, "gl3"),
            sensor("/gpu-nvidia/0", "GPU Memory", HardwareMonitorData.SensorType.Load, 48f, "gl4"),
            sensor("/gpu-nvidia/0", "GPU Memory Used", HardwareMonitorData.SensorType.SmallData, 8100f, "gs0"),
            sensor("/gpu-nvidia/0", "GPU Memory Total", HardwareMonitorData.SensorType.SmallData, 12288f, "gs1"),
            sensor("/gpu-nvidia/0", "GPU Memory Free", HardwareMonitorData.SensorType.SmallData, 4188f, "gs2"),
            sensor("/gpu-nvidia/0", "Power", HardwareMonitorData.SensorType.Power, 180f, "gp0"),
            sensor("/gpu-nvidia/0", "Board Power", HardwareMonitorData.SensorType.Power, 195f, "gp1"),
        )
        return gpu to sensors
    }

    private fun intelIgpu(): Pair<HardwareMonitorData.Hardware, List<HardwareMonitorData.Sensor>> {
        val gpu = hardware("Intel UHD Graphics 770", "/gpu-intel/0", HardwareMonitorData.HardwareType.GpuIntel)
        val sensors = listOf(
            sensor("/gpu-intel/0", "GPU Core", HardwareMonitorData.SensorType.Temperature, 44f, "it0"),
            sensor("/gpu-intel/0", "GPU Core", HardwareMonitorData.SensorType.Load, 20f, "il0"),
            sensor("/gpu-intel/0", "GPU Memory Used", HardwareMonitorData.SensorType.SmallData, 300f, "is0"),
            sensor("/gpu-intel/0", "GPU Memory Total", HardwareMonitorData.SensorType.SmallData, 512f, "is1"),
        )
        return gpu to sensors
    }

    @Test
    fun `nvidia gpu sensors are detected`() {
        val (gpu, sensors) = nvidiaGpu()
        val detected = data(listOf(gpu), sensors).detectSensors()

        assertEquals(1, detected.gpus.size)
        val nvidia = detected.gpus[0]
        assertEquals("gt0", nvidia.temp?.Identifier)
        assertEquals("gl0", nvidia.usage?.Identifier)
        assertEquals("gl4", nvidia.vramUsage?.Identifier)
        assertEquals("gs0", nvidia.vramUsed?.Identifier)
        assertEquals("gs1", nvidia.vramTotal?.Identifier)
        assertEquals("gp0", nvidia.power?.Identifier)
        assertEquals(48f, nvidia.vramPercent())
    }

    @Test
    fun `dedicated gpu ranks first even when integrated is reported first`() {
        val (iGpu, iSensors) = intelIgpu()
        val (dGpu, dSensors) = nvidiaGpu()

        val detected = data(listOf(iGpu, dGpu), iSensors + dSensors).detectSensors()

        assertEquals(2, detected.gpus.size)
        assertEquals("/gpu-nvidia/0", detected.primaryGpu?.hardware?.Identifier)
        assertEquals("/gpu-intel/0", detected.gpus[1].hardware.Identifier)
    }

    @Test
    fun `gpu selection modes`() {
        val (iGpu, iSensors) = intelIgpu()
        val (dGpu, dSensors) = nvidiaGpu()
        val detected = data(listOf(iGpu, dGpu), iSensors + dSensors).detectSensors()

        // auto -> primary only
        assertEquals(listOf("/gpu-nvidia/0"), detected.selectedGpus("").map { it.hardware.Identifier })
        // all -> every gpu, primary first
        assertEquals(
            listOf("/gpu-nvidia/0", "/gpu-intel/0"),
            detected.selectedGpus(ALL_GPUS).map { it.hardware.Identifier },
        )
        // specific -> that gpu
        assertEquals(listOf("/gpu-intel/0"), detected.selectedGpus("/gpu-intel/0").map { it.hardware.Identifier })
        // unknown id (hardware removed) -> falls back to primary
        assertEquals(listOf("/gpu-nvidia/0"), detected.selectedGpus("/gpu-nvidia/9").map { it.hardware.Identifier })
    }

    @Test
    fun `vram percent falls back to used over total`() {
        // AMD-style GPU without a memory Load sensor.
        val gpu = hardware("AMD Radeon RX 7800 XT", "/gpu-amd/0", HardwareMonitorData.HardwareType.GpuAmd)
        val sensors = listOf(
            sensor("/gpu-amd/0", "GPU Core", HardwareMonitorData.SensorType.Temperature, 58f, "at0"),
            sensor("/gpu-amd/0", "GPU Core", HardwareMonitorData.SensorType.Load, 90f, "al0"),
            sensor("/gpu-amd/0", "Memory Used", HardwareMonitorData.SensorType.SmallData, 8000f, "as0"),
            sensor("/gpu-amd/0", "Memory Total", HardwareMonitorData.SensorType.SmallData, 16384f, "as1"),
        )

        val detected = data(listOf(gpu), sensors).detectSensors()

        assertNull(detected.gpus[0].vramUsage)
        assertEquals(8000f / 16384f * 100f, detected.gpus[0].vramPercent())
    }

    @Test
    fun `no gpu hardware means no gpus`() {
        val cpu = hardware("Intel Core i5", "/intelcpu/0", HardwareMonitorData.HardwareType.Cpu)
        val detected = data(listOf(cpu), emptyList()).detectSensors()
        assertTrue(detected.gpus.isEmpty())
        assertTrue(detected.selectedGpus(ALL_GPUS).isEmpty())
    }

    // ---------------------------------------------------------------- Network

    @Test
    fun `network picks the active physical adapter and skips virtual ones`() {
        val ethernet = hardware("Intel _R_ Ethernet Connection (7) I219-V", "/nic/0", HardwareMonitorData.HardwareType.Network)
        val wifi = hardware("MediaTek Wi-Fi 6 MT7921", "/nic/1", HardwareMonitorData.HardwareType.Network)
        val wanMiniport = hardware("WAN Miniport _Network Monitor_", "/nic/2", HardwareMonitorData.HardwareType.Network)
        val hyperV = hardware("Hyper-V Virtual Ethernet Adapter", "/nic/3", HardwareMonitorData.HardwareType.Network)

        fun nicSensors(id: String, downloaded: Float, downloadSpeed: Float = 0f, uploadSpeed: Float = 0f) = listOf(
            sensor(id, "Download Speed", HardwareMonitorData.SensorType.Throughput, downloadSpeed, "${id}-d"),
            sensor(id, "Upload Speed", HardwareMonitorData.SensorType.Throughput, uploadSpeed, "${id}-u"),
            sensor(id, "Data Downloaded", HardwareMonitorData.SensorType.Data, downloaded, "${id}-dd"),
            sensor(id, "Data Uploaded", HardwareMonitorData.SensorType.Data, 1f, "${id}-du"),
        )

        // The virtual adapters are listed FIRST to prove they are skipped
        // even when they "downloaded" data.
        val sensors =
            nicSensors("/nic/2", 5_000f) +
                nicSensors("/nic/3", 999_000f) +
                nicSensors("/nic/0", 80_000f) +
                nicSensors("/nic/1", 8_000f)

        val detected = data(listOf(ethernet, wifi, wanMiniport, hyperV), sensors).detectSensors()

        assertEquals("/nic/0", detected.netDown?.HardwareIdentifier)
        assertEquals("/nic/0", detected.netUp?.HardwareIdentifier)
    }

    @Test
    fun `wifi wins when it moved more data than an idle ethernet port`() {
        val ethernet = hardware("Realtek Gaming 2.5GbE Family Controller", "/nic/0", HardwareMonitorData.HardwareType.Network)
        val wifi = hardware("Intel _R_ Wi-Fi 6 AX201 160MHz", "/nic/1", HardwareMonitorData.HardwareType.Network)

        fun nicSensors(id: String, downloaded: Float) = listOf(
            sensor(id, "Download Speed", HardwareMonitorData.SensorType.Throughput, 0f, "${id}-d"),
            sensor(id, "Upload Speed", HardwareMonitorData.SensorType.Throughput, 0f, "${id}-u"),
            sensor(id, "Data Downloaded", HardwareMonitorData.SensorType.Data, downloaded, "${id}-dd"),
            sensor(id, "Data Uploaded", HardwareMonitorData.SensorType.Data, 0f, "${id}-du"),
        )

        val sensors = nicSensors("/nic/0", 100f) + nicSensors("/nic/1", 900_000f)
        val detected = data(listOf(ethernet, wifi), sensors).detectSensors()

        assertEquals("/nic/1", detected.netDown?.HardwareIdentifier)
    }

    @Test
    fun `missing hardware yields null sensors instead of crashing`() {
        val detected = data(emptyList(), emptyList()).detectSensors()

        assertNull(detected.cpuTemp)
        assertNull(detected.cpuUsage)
        assertNull(detected.cpuPower)
        assertNull(detected.netDown)
        assertNull(detected.netUp)
        assertTrue(detected.gpus.isEmpty())
        assertTrue(detected.selectedGpus("").isEmpty())
    }

    // ------------------------------------------------------- full real dump

    /**
     * A realistic dump of what the LibreHardwareMonitor backend reports on a
     * desktop with an NVIDIA card, an Intel iGPU, SuperIO/motherboard noise,
     * storage and PresentMon sensors mixed in. Nothing but the intended
     * sensors may be picked.
     */
    @Test
    fun `full hardware dump is detected end to end`() {
        val hardwares = listOf(
            hardware("Intel Core i7-12700K", "/intelcpu/0", HardwareMonitorData.HardwareType.Cpu),
            hardware("Nuvoton NCT6798D", "/lpc/nuvoton-nct6798d/0", HardwareMonitorData.HardwareType.SuperIO),
            hardware("Intel UHD Graphics 770", "/gpu-intel/0", HardwareMonitorData.HardwareType.GpuIntel),
            hardware("NVIDIA GeForce RTX 4070", "/gpu-nvidia/0", HardwareMonitorData.HardwareType.GpuNvidia),
            hardware("Samsung SSD 980 PRO 1TB", "/nvme/0", HardwareMonitorData.HardwareType.Storage),
            hardware("Intel _R_ Ethernet Connection (7) I219-V", "/nic/intelnce_7_i219v/0", HardwareMonitorData.HardwareType.Network),
            hardware("PresentMon", "/presentmon", HardwareMonitorData.HardwareType.EmbeddedController),
        )

        val sensors = listOf(
            // CPU
            sensor("/intelcpu/0", "CPU Total", HardwareMonitorData.SensorType.Load, 8f, "c-l0"),
            sensor("/intelcpu/0", "CPU Core _1", HardwareMonitorData.SensorType.Load, 10f, "c-l1"),
            sensor("/intelcpu/0", "CPU Package", HardwareMonitorData.SensorType.Temperature, 42f, "c-t0"),
            sensor("/intelcpu/0", "CPU Core _1", HardwareMonitorData.SensorType.Temperature, 40f, "c-t1"),
            sensor("/intelcpu/0", "CPU Package", HardwareMonitorData.SensorType.Power, 28f, "c-p0"),
            // SuperIO noise - must never be picked as CPU temperature
            sensor("/lpc/nuvoton-nct6798d/0", "Temperature 1", HardwareMonitorData.SensorType.Temperature, 35f, "s-t0"),
            sensor("/lpc/nuvoton-nct6798d/0", "Temperature 2", HardwareMonitorData.SensorType.Temperature, 38f, "s-t1"),
            sensor("/lpc/nuvoton-nct6798d/0", "CPU Fan", HardwareMonitorData.SensorType.Fan, 900f, "s-f0"),
            // iGPU (integrated)
            sensor("/gpu-intel/0", "GPU Core", HardwareMonitorData.SensorType.Temperature, 41f, "i-t0"),
            sensor("/gpu-intel/0", "GPU Core", HardwareMonitorData.SensorType.Load, 8f, "i-l0"),
            sensor("/gpu-intel/0", "GPU Memory Used", HardwareMonitorData.SensorType.SmallData, 210f, "i-s0"),
            sensor("/gpu-intel/0", "GPU Memory Total", HardwareMonitorData.SensorType.SmallData, 512f, "i-s1"),
            // dGPU (dedicated, wins the ranking)
            sensor("/gpu-nvidia/0", "GPU Core", HardwareMonitorData.SensorType.Temperature, 59f, "n-t0"),
            sensor("/gpu-nvidia/0", "GPU Hot Spot", HardwareMonitorData.SensorType.Temperature, 69f, "n-t1"),
            sensor("/gpu-nvidia/0", "GPU Core", HardwareMonitorData.SensorType.Load, 62f, "n-l0"),
            sensor("/gpu-nvidia/0", "GPU Memory Controller", HardwareMonitorData.SensorType.Load, 35f, "n-l1"),
            sensor("/gpu-nvidia/0", "GPU Memory", HardwareMonitorData.SensorType.Load, 51f, "n-l2"),
            sensor("/gpu-nvidia/0", "GPU Memory Used", HardwareMonitorData.SensorType.SmallData, 7800f, "n-s0"),
            sensor("/gpu-nvidia/0", "GPU Memory Total", HardwareMonitorData.SensorType.SmallData, 12288f, "n-s1"),
            sensor("/gpu-nvidia/0", "Power", HardwareMonitorData.SensorType.Power, 172f, "n-p0"),
            sensor("/gpu-nvidia/0", "Board Power", HardwareMonitorData.SensorType.Power, 186f, "n-p1"),
            // Storage noise
            sensor("/nvme/0", "Temperature", HardwareMonitorData.SensorType.Temperature, 44f, "d-t0"),
            sensor("/nvme/0", "Used Percentage", HardwareMonitorData.SensorType.Load, 55f, "d-l0"),
            // Network
            sensor("/nic/intelnce_7_i219v/0", "Download Speed", HardwareMonitorData.SensorType.Throughput, 1.2f, "e-dl"),
            sensor("/nic/intelnce_7_i219v/0", "Upload Speed", HardwareMonitorData.SensorType.Throughput, 0.3f, "e-ul"),
            sensor("/nic/intelnce_7_i219v/0", "Data Downloaded", HardwareMonitorData.SensorType.Data, 1_800_000f, "e-dd"),
            // PresentMon
            sensor("/presentmon", "Frametime", HardwareMonitorData.SensorType.SmallData, 6.9f, "pm-0"),
            sensor("/presentmon", "Fps Avg", HardwareMonitorData.SensorType.SmallData, 145f, "pm-1"),
        )

        val detected = data(hardwares, sensors).detectSensors()

        // CPU - SuperIO and SSD temperatures must not leak in
        assertEquals("c-t0", detected.cpuTemp?.Identifier)
        assertEquals("c-l0", detected.cpuUsage?.Identifier)
        assertEquals("c-p0", detected.cpuPower?.Identifier)

        // GPU - dedicated first, iGPU second
        assertEquals(2, detected.gpus.size)
        assertEquals("/gpu-nvidia/0", detected.primaryGpu?.hardware?.Identifier)
        assertEquals("n-t0", detected.primaryGpu?.temp?.Identifier)
        assertEquals("n-l0", detected.primaryGpu?.usage?.Identifier)
        assertEquals("n-l2", detected.primaryGpu?.vramUsage?.Identifier)
        assertEquals("n-s0", detected.primaryGpu?.vramUsed?.Identifier)
        assertEquals("n-s1", detected.primaryGpu?.vramTotal?.Identifier)
        assertEquals("n-p0", detected.primaryGpu?.power?.Identifier)
        assertEquals("i-t0", detected.gpus[1].temp?.Identifier)

        // Network
        assertEquals("e-dl", detected.netDown?.Identifier)
        assertEquals("e-ul", detected.netUp?.Identifier)
    }
}
