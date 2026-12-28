package app.htgmonitor.core.common.hardwaremonitor

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private typealias Hardware = HardwareMonitorData.Hardware
private typealias HardwareType = HardwareMonitorData.HardwareType
private typealias Sensor = HardwareMonitorData.Sensor
private typealias SensorType = HardwareMonitorData.SensorType

/**
 * Every sensor and hardware name in this file is the exact string
 * LibreHardwareMonitorLib 0.9.6 (the version the app ships) produces, after
 * the backend's sanitizing step.
 */
class SensorDetectionTest {

    private val hardwares = mutableListOf<Hardware>()
    private val sensors = mutableListOf<Sensor>()
    private val nextIndex = mutableMapOf<String, Int>()

    /** Mirrors the backend's RemoveSpecialCharacters. */
    private fun sanitize(name: String) = Regex("[^a-zA-Z0-9_ .]+").replace(name, "_")

    private fun hardware(rawName: String, id: String, type: HardwareType) =
        Hardware(sanitize(rawName), id, type).also { hardwares += it }

    private fun sensor(hw: Hardware, rawName: String, type: SensorType, value: Float): Sensor {
        val key = "${hw.Identifier}/${type.name.lowercase()}"
        val index = nextIndex.merge(key, 1, Int::plus)!! - 1
        return Sensor(sanitize(rawName), "$key/$index", hw.Identifier, type, value).also { sensors += it }
    }

    private fun data() = HardwareMonitorData(0L, hardwares.toList(), sensors.toList(), emptyList())

    private fun detected() = data().detectSensors()

    // ------------------------------------------------------------ machines

    private fun intelDesktopCpu() = hardware("Intel Core i7-12700K", "/intelcpu/0", HardwareType.Cpu).also { cpu ->
        sensor(cpu, "Bus Speed", SensorType.Clock, 100f)
        sensor(cpu, "CPU Core #1", SensorType.Clock, 4400f)
        sensor(cpu, "CPU Total", SensorType.Load, 9f)
        sensor(cpu, "CPU Core #1", SensorType.Load, 12f)
        sensor(cpu, "CPU Core #1", SensorType.Voltage, 1.1f)
        sensor(cpu, "Core Max", SensorType.Temperature, 46f)
        sensor(cpu, "Core Average", SensorType.Temperature, 41f)
        sensor(cpu, "CPU Core #1", SensorType.Temperature, 40f)
        sensor(cpu, "CPU Core #2", SensorType.Temperature, 41f)
        sensor(cpu, "CPU Package", SensorType.Temperature, 45f)
        sensor(cpu, "CPU Core #1 Distance to TjMax", SensorType.Temperature, 62f)
        sensor(cpu, "CPU Package", SensorType.Power, 32f)
        sensor(cpu, "CPU Cores", SensorType.Power, 20f)
        sensor(cpu, "CPU Memory", SensorType.Power, 4f)
    }

    private fun nvidiaCard(name: String = "NVIDIA GeForce RTX 4070", id: String = "/gpu-nvidia/0", memoryMb: Float = 12288f) =
        hardware(name, id, HardwareType.GpuNvidia).also { gpu ->
            sensor(gpu, "GPU Core", SensorType.Temperature, 58f)
            sensor(gpu, "GPU Hot Spot", SensorType.Temperature, 66f)
            sensor(gpu, "GPU Memory Junction", SensorType.Temperature, 50f)
            sensor(gpu, "GPU Core", SensorType.Load, 37f)
            sensor(gpu, "GPU Memory Controller", SensorType.Load, 21f)
            sensor(gpu, "GPU Video Engine", SensorType.Load, 0f)
            sensor(gpu, "GPU Bus", SensorType.Load, 4f)
            sensor(gpu, "GPU Power", SensorType.Load, 48f)
            sensor(gpu, "GPU Board Power", SensorType.Load, 51f)
            sensor(gpu, "GPU Memory", SensorType.Load, 58f)
            sensor(gpu, "GPU Memory Free", SensorType.SmallData, 5144f)
            sensor(gpu, "GPU Memory Used", SensorType.SmallData, memoryMb - 5144f)
            sensor(gpu, "GPU Memory Total", SensorType.SmallData, memoryMb)
            sensor(gpu, "GPU Package", SensorType.Power, 143f)
            sensor(gpu, "12VHPWR Pin 1", SensorType.Power, 23f)
            sensor(gpu, "12VHPWR Connector", SensorType.Power, 141f)
            sensor(gpu, "GPU PCIe Rx", SensorType.Throughput, 1.2f)
            sensor(gpu, "GPU PCIe Tx", SensorType.Throughput, 0.4f)
        }

    private fun intelIgpu(name: String = "Intel(R) UHD Graphics 770", id: String = "/gpu-intel-integrated/4690") =
        hardware(name, id, HardwareType.GpuIntel).also { gpu ->
            sensor(gpu, "GPU Core", SensorType.Temperature, 39f)
            sensor(gpu, "GPU Core", SensorType.Clock, 300f)
            sensor(gpu, "D3D Dedicated Memory Used", SensorType.SmallData, 68f)
            sensor(gpu, "D3D Shared Memory Used", SensorType.SmallData, 412f)
            sensor(gpu, "D3D Shared Memory Free", SensorType.SmallData, 15972f)
            sensor(gpu, "D3D Shared Memory Total", SensorType.SmallData, 16384f)
            sensor(gpu, "GPU Power", SensorType.Power, 3f)
            sensor(gpu, "3D", SensorType.Load, 6f)
            sensor(gpu, "Copy", SensorType.Load, 0f)
            sensor(gpu, "Video Decode", SensorType.Load, 0f)
            sensor(gpu, "Video Encode", SensorType.Load, 0f)
        }.let { gpu ->
            // The backend prefixes D3D node names, so "3D" arrives as "D3D 3D".
            sensors.indices.filter { sensors[it].HardwareIdentifier == id && sensors[it].SensorType == SensorType.Load }
                .forEach { sensors[it] = sensors[it].copy(Name = "D3D ${sensors[it].Name}") }
            gpu
        }

    private fun nic(rawName: String, id: String, downloadedGb: Float, upGb: Float = 0.5f, speed: Float = 0f) =
        hardware(rawName, id, HardwareType.Network).also { nic ->
            sensor(nic, "Network Utilization", SensorType.Load, 0f)
            sensor(nic, "Data Uploaded", SensorType.Data, upGb)
            sensor(nic, "Data Downloaded", SensorType.Data, downloadedGb)
            sensor(nic, "Upload Speed", SensorType.Throughput, speed)
            sensor(nic, "Download Speed", SensorType.Throughput, speed)
        }

    private fun virtualNicTrash() {
        nic("WAN Miniport (IP)", "/nic/wan-ip", 0f)
        nic("WAN Miniport (IPv6)", "/nic/wan-ipv6", 0f)
        nic("WAN Miniport (Network Monitor)", "/nic/wan-nm", 0f)
        nic("Microsoft Wi-Fi Direct Virtual Adapter", "/nic/wifidirect", 0.001f)
        nic("Hyper-V Virtual Ethernet Adapter", "/nic/hyperv", 999f)
        nic("Bluetooth Device (Personal Area Network)", "/nic/bt", 0f)
        nic("TAP-Windows Adapter V9", "/nic/tap", 500f)
        nic("Microsoft Kernel Debug Network Adapter", "/nic/debug", 0f)
        nic("VMware Virtual Ethernet Adapter for VMnet8", "/nic/vmnet8", 7f)
    }

    // ---------------------------------------------------------------- CPU

    @Test
    fun `intel cpu picks package temperature, total load and package power`() {
        intelDesktopCpu()

        val result = detected()

        assertEquals("CPU Package", result.cpuTemp?.Name)
        assertEquals(HardwareMonitorData.SensorType.Temperature, result.cpuTemp?.SensorType)
        assertEquals("CPU Total", result.cpuUsage?.Name)
        assertEquals("CPU Package", result.cpuPower?.Name)
        assertEquals(HardwareMonitorData.SensorType.Power, result.cpuPower?.SensorType)
    }

    @Test
    fun `zen cpu without offset reports a single combined temperature`() {
        val cpu = hardware("AMD Ryzen 7 7800X3D", "/amdcpu/0", HardwareType.Cpu)
        sensor(cpu, "CPU Total", SensorType.Load, 4f)
        sensor(cpu, "Core #1", SensorType.Load, 8f)
        sensor(cpu, "Core (Tctl/Tdie)", SensorType.Temperature, 52f)
        sensor(cpu, "CCD1 (Tdie)", SensorType.Temperature, 51f)
        sensor(cpu, "Package", SensorType.Power, 38f)
        sensor(cpu, "Core #1 (SMU)", SensorType.Power, 2f)

        val result = detected()

        assertEquals("Core _Tctl_Tdie_", result.cpuTemp?.Name)
        assertEquals("CPU Total", result.cpuUsage?.Name)
        assertEquals("Package", result.cpuPower?.Name)
    }

    @Test
    fun `zen cpu with temperature offset prefers the real die temperature over tctl`() {
        // Threadripper 2nd gen and 1st gen Ryzen X chips report Tctl (inflated by up to 27 degrees) and Tdie separately.
        val cpu = hardware("AMD Ryzen Threadripper 2950X", "/amdcpu/0", HardwareType.Cpu)
        sensor(cpu, "CPU Total", SensorType.Load, 15f)
        sensor(cpu, "Core (Tctl)", SensorType.Temperature, 81f)
        sensor(cpu, "Core (Tdie)", SensorType.Temperature, 54f)
        sensor(cpu, "CCD1 (Tdie)", SensorType.Temperature, 53f)
        sensor(cpu, "CCD2 (Tdie)", SensorType.Temperature, 52f)
        sensor(cpu, "CCDs Max (Tdie)", SensorType.Temperature, 53f)
        sensor(cpu, "CCDs Average (Tdie)", SensorType.Temperature, 52.5f)
        sensor(cpu, "Package", SensorType.Power, 120f)

        val result = detected()

        assertEquals("Core _Tdie_", result.cpuTemp?.Name)
        assertEquals(54f, result.cpuTemp?.Value)
    }

    @Test
    fun `older amd cpu without package sensors falls back to its only temperature and reports no power`() {
        val cpu = hardware("AMD FX-8350 Eight-Core Processor", "/amdcpu/0", HardwareType.Cpu)
        sensor(cpu, "CPU Total", SensorType.Load, 20f)
        sensor(cpu, "Core #1", SensorType.Load, 25f)
        sensor(cpu, "CPU Cores", SensorType.Temperature, 42f)
        sensor(cpu, "CPU Cores", SensorType.Voltage, 1.3f)

        val result = detected()

        assertEquals("CPU Cores", result.cpuTemp?.Name)
        assertEquals("CPU Total", result.cpuUsage?.Name)
        assertNull(result.cpuPower)
    }

    @Test
    fun `cpu without any sensors reports nothing instead of guessing`() {
        hardware("Unknown processor", "/intelcpu/0", HardwareType.Cpu)

        val result = detected()

        assertNull(result.cpuTemp)
        assertNull(result.cpuUsage)
        assertNull(result.cpuPower)
    }

    // ---------------------------------------------------------------- GPU

    @Test
    fun `nvidia card sensors`() {
        nvidiaCard()

        val gpu = assertNotNull(detected().primaryGpu)

        assertEquals("GPU Core", gpu.temp?.Name)
        assertEquals("GPU Core", gpu.usage?.Name)
        assertEquals("GPU Memory", gpu.vramUsage?.Name)
        assertEquals("GPU Memory Used", gpu.vramUsed?.Name)
        assertEquals("GPU Memory Total", gpu.vramTotal?.Name)
        assertEquals("GPU Package", gpu.power?.Name)
        assertEquals((12288f - 5144f) / 12288f * 100f, gpu.vramPercent())
        assertFalse(gpu.isIntegrated)
    }

    @Test
    fun `amd card derives vram percent from used and total because it has no memory load sensor`() {
        // The driver creates a "GPU Memory" Load sensor for AMD cards but never activates it, so it is never sent.
        val gpu = hardware("AMD Radeon RX 7900 XTX", "/gpu-amd/0", HardwareType.GpuAmd)
        sensor(gpu, "GPU Core", SensorType.Temperature, 57f)
        sensor(gpu, "GPU Memory", SensorType.Temperature, 60f)
        sensor(gpu, "GPU Hot Spot", SensorType.Temperature, 70f)
        sensor(gpu, "GPU Core", SensorType.Load, 61f)
        sensor(gpu, "GPU Memory Used", SensorType.SmallData, 9216f)
        sensor(gpu, "GPU Memory Free", SensorType.SmallData, 12288f)
        sensor(gpu, "GPU Memory Total", SensorType.SmallData, 24576f)
        sensor(gpu, "GPU Core", SensorType.Power, 150f)
        sensor(gpu, "GPU PPT", SensorType.Power, 280f)
        sensor(gpu, "GPU SoC", SensorType.Power, 20f)
        sensor(gpu, "GPU Package", SensorType.Power, 301f)

        val result = detected().gpus.single()

        assertEquals("GPU Core", result.temp?.Name)
        assertEquals("GPU Core", result.usage?.Name)
        assertNull(result.vramUsage)
        assertEquals("GPU Memory Used", result.vramUsed?.Name)
        assertEquals("GPU Memory Total", result.vramTotal?.Name)
        assertEquals(9216f / 24576f * 100f, result.vramPercent())
        // total board draw, not the chip-only sensor the driver lists first
        assertEquals("GPU Package", result.power?.Name)
    }

    @Test
    fun `intel arc card sensors`() {
        val gpu = hardware("Intel(R) Arc(TM) A770 Graphics", "/gpu-intel/5690", HardwareType.GpuIntel)
        sensor(gpu, "GPU Core", SensorType.Temperature, 55f)
        sensor(gpu, "GPU Memory", SensorType.Temperature, 50f)
        sensor(gpu, "GPU Core", SensorType.Load, 30f)
        sensor(gpu, "GPU Render/Compute", SensorType.Load, 28f)
        sensor(gpu, "GPU Media", SensorType.Load, 0f)
        sensor(gpu, "GPU Memory Free", SensorType.SmallData, 8000f)
        sensor(gpu, "GPU Memory Used", SensorType.SmallData, 6000f)
        sensor(gpu, "GPU Memory Total", SensorType.SmallData, 16000f)
        sensor(gpu, "GPU Memory", SensorType.Load, 37f)
        sensor(gpu, "GPU Package", SensorType.Power, 120f)
        sensor(gpu, "GPU Total", SensorType.Power, 135f)

        val result = detected().gpus.single()

        assertFalse(result.isIntegrated, "an Arc card is discrete even though it shares the Intel GPU type")
        assertEquals("GPU Core", result.temp?.Name)
        assertEquals("GPU Core", result.usage?.Name)
        assertEquals("GPU Package", result.power?.Name)
        assertEquals(6000f / 16000f * 100f, result.vramPercent())
    }

    @Test
    fun `intel integrated gpu uses d3d sensors`() {
        intelIgpu()

        val gpu = assertNotNull(detected().primaryGpu)

        assertTrue(gpu.isIntegrated)
        assertEquals("GPU Core", gpu.temp?.Name)
        assertEquals("D3D 3D", gpu.usage?.Name)
        assertEquals("GPU Power", gpu.power?.Name)
        assertNull(gpu.vramUsage)
        // integrated graphics have no dedicated memory worth showing, so the shared pair is used
        assertEquals("D3D Shared Memory Used", gpu.vramUsed?.Name)
        assertEquals("D3D Shared Memory Total", gpu.vramTotal?.Name)
        assertEquals(412f / 16384f * 100f, gpu.vramPercent())
    }

    @Test
    fun `dedicated card ranks first when integrated is listed first`() {
        intelIgpu()
        nvidiaCard()

        val result = detected()

        assertEquals(2, result.gpus.size)
        assertEquals("/gpu-nvidia/0", result.primaryGpu?.hardware?.Identifier)
        assertTrue(result.gpus[1].isIntegrated)
    }

    @Test
    fun `nvidia card ranks first over amd apu graphics even when the apu reports lots of memory`() {
        val apu = hardware("AMD Radeon 680M", "/gpu-amd/0", HardwareType.GpuAmd)
        sensor(apu, "GPU Core", SensorType.Temperature, 48f)
        sensor(apu, "GPU Core", SensorType.Load, 5f)
        sensor(apu, "GPU Memory Used", SensorType.SmallData, 700f)
        sensor(apu, "GPU Memory Free", SensorType.SmallData, 15684f)
        sensor(apu, "GPU Memory Total", SensorType.SmallData, 16384f)
        sensor(apu, "GPU Package", SensorType.Power, 9f)
        nvidiaCard("NVIDIA GeForce RTX 4060 Laptop GPU", "/gpu-nvidia/0", memoryMb = 8192f)

        val result = detected()

        assertFalse(result.gpus[0].isIntegrated)
        assertEquals("/gpu-nvidia/0", result.primaryGpu?.hardware?.Identifier)
        assertTrue(result.gpus[1].isIntegrated, "Radeon 680M is the graphics built into a Ryzen APU")
    }

    @Test
    fun `amd card names are not mistaken for integrated graphics`() {
        val cards = listOf(
            "AMD Radeon RX 7900 XTX", "AMD Radeon RX 6600M", "Radeon RX Vega 56", "Radeon RX Vega 64",
            "AMD Radeon RX 580 Series", "AMD Radeon Pro W7800", "AMD Radeon(TM) R9 200 Series",
        )
        cards.forEach { name ->
            hardwares.clear(); sensors.clear(); nextIndex.clear()
            hardware(name, "/gpu-amd/0", HardwareType.GpuAmd)
            assertFalse(detected().gpus.single().isIntegrated, name)
        }
    }

    @Test
    fun `amd apu graphics names are recognised as integrated`() {
        val names = listOf(
            "AMD Radeon(TM) Graphics", "AMD Radeon Graphics", "AMD Radeon 680M", "AMD Radeon(TM) 780M Graphics",
            "AMD Radeon 890M", "AMD Radeon(TM) RX Vega 10 Graphics", "AMD Radeon(TM) R7 Graphics",
        )
        names.forEach { name ->
            hardwares.clear(); sensors.clear(); nextIndex.clear()
            hardware(name, "/gpu-amd/0", HardwareType.GpuAmd)
            assertTrue(detected().gpus.single().isIntegrated, name)
        }
    }

    @Test
    fun `arc card ranks first over the cpu graphics of the same vendor`() {
        intelIgpu("Intel(R) UHD Graphics 730", id = "/gpu-intel-integrated/4693")
        hardware("Intel(R) Arc(TM) A750 Graphics", "/gpu-intel/5691", HardwareType.GpuIntel).also { arc ->
            sensor(arc, "GPU Core", SensorType.Temperature, 50f)
            sensor(arc, "GPU Core", SensorType.Load, 12f)
            sensor(arc, "GPU Memory Used", SensorType.SmallData, 900f)
            sensor(arc, "GPU Memory Total", SensorType.SmallData, 8192f)
            sensor(arc, "GPU Package", SensorType.Power, 40f)
        }

        val result = detected()

        assertEquals("/gpu-intel/5691", result.primaryGpu?.hardware?.Identifier)
        assertTrue(result.gpus[1].isIntegrated)
    }

    @Test
    fun `a card that reports nothing ranks below an integrated gpu that works`() {
        intelIgpu()
        hardware("NVIDIA GeForce RTX 4070", "/gpu-nvidia/0", HardwareType.GpuNvidia) // driver blocked: no sensors

        val result = detected()

        assertEquals("/gpu-intel-integrated/4690", result.primaryGpu?.hardware?.Identifier)
    }

    @Test
    fun `gpu selection modes`() {
        intelIgpu()
        nvidiaCard()

        val result = detected()

        // auto -> the main card only
        assertEquals(listOf("/gpu-nvidia/0"), result.selectedGpus("").map { it.hardware.Identifier })
        // all -> every gpu, main card first
        assertEquals(
            listOf("/gpu-nvidia/0", "/gpu-intel-integrated/4690"),
            result.selectedGpus(ALL_GPUS).map { it.hardware.Identifier },
        )
        // a specific gpu
        assertEquals(
            listOf("/gpu-intel-integrated/4690"),
            result.selectedGpus("/gpu-intel-integrated/4690").map { it.hardware.Identifier },
        )
        // a gpu that is no longer present (unplugged eGPU, driver update) -> back to the main card
        assertEquals(listOf("/gpu-nvidia/0"), result.selectedGpus("/gpu-nvidia/9").map { it.hardware.Identifier })
    }

    @Test
    fun `no gpu hardware means no gpus`() {
        intelDesktopCpu()

        val result = detected()

        assertTrue(result.gpus.isEmpty())
        assertTrue(result.selectedGpus(ALL_GPUS).isEmpty())
    }

    @Test
    fun `vram percent guards`() {
        val gpu = hardware("AMD Radeon RX 6600", "/gpu-amd/0", HardwareType.GpuAmd)
        sensor(gpu, "GPU Memory Used", SensorType.SmallData, 4000f)
        sensor(gpu, "GPU Memory Total", SensorType.SmallData, 0f) // not ready yet

        assertNull(detected().gpus.single().vramPercent())
    }

    // ------------------------------------------------------------ network

    @Test
    fun `network skips virtual adapters even when they carry more traffic`() {
        virtualNicTrash()
        nic("Intel(R) Ethernet Connection (7) I219-V", "/nic/eth", 120f, speed = 40_000f)

        val result = detected()

        assertEquals("/nic/eth", result.netDown?.HardwareIdentifier)
        assertEquals("/nic/eth", result.netUp?.HardwareIdentifier)
        assertEquals("Download Speed", result.netDown?.Name)
        assertEquals("Upload Speed", result.netUp?.Name)
        assertEquals(40_000f, result.netDown?.Value)
    }

    @Test
    fun `wifi wins when it moved more data than an idle ethernet port`() {
        nic("Realtek Gaming 2.5GbE Family Controller", "/nic/eth", 0.1f)
        nic("Intel(R) Wi-Fi 6 AX201 160MHz", "/nic/wifi", 900f)

        val result = detected()

        assertEquals("/nic/wifi", result.netDown?.HardwareIdentifier)
    }

    @Test
    fun `wired wins over wireless when both are unused`() {
        nic("Intel(R) Wi-Fi 6E AX211 160MHz", "/nic/wifi", 0f)
        nic("Realtek RTL8125 2.5GbE NIC", "/nic/eth", 0f)

        assertEquals("/nic/eth", detected().netDown?.HardwareIdentifier)
    }

    @Test
    fun `virtual adapters alone mean no network`() {
        virtualNicTrash()

        assertNull(detected().netDown)
        assertNull(detected().netUp)
    }

    // -------------------------------------------------------------- order

    @Test
    fun `detection does not depend on the order the backend sends sensors in`() {
        // The backend keeps sensors in a hash set, so the order changes between runs.
        intelDesktopCpu()
        intelIgpu()
        nvidiaCard()
        hardware("Nuvoton NCT6798D", "/lpc/nuvoton-nct6798d/0", HardwareType.SuperIO).also { io ->
            sensor(io, "Temperature 1", SensorType.Temperature, 33f)
            sensor(io, "CPU Fan", SensorType.Fan, 900f)
        }
        virtualNicTrash()
        nic("Intel(R) Ethernet Connection (7) I219-V", "/nic/eth", 120f)
        val complete = data()

        val expected = complete.detectSensors().let { listOf(it.cpuTemp, it.cpuUsage, it.cpuPower, it.netDown, it.netUp) }
            .map { it?.Identifier } + complete.detectSensors().gpus.map { listOf(it.temp, it.usage, it.vramUsage, it.vramUsed, it.vramTotal, it.power).map { s -> s?.Identifier } }

        val random = Random(2024)
        repeat(50) {
            val shuffled = complete.copy(Sensors = complete.Sensors.shuffled(random), Hardwares = complete.Hardwares.shuffled(random))
            val result = shuffled.detectSensors()
            val actual = listOf(result.cpuTemp, result.cpuUsage, result.cpuPower, result.netDown, result.netUp).map { it?.Identifier } +
                result.gpus.map { listOf(it.temp, it.usage, it.vramUsage, it.vramUsed, it.vramTotal, it.power).map { s -> s?.Identifier } }
            assertEquals(expected, actual, "shuffle $it")
        }
    }

    // ---------------------------------------------------------------- RAM

    @Test
    fun `ram uses physical memory, not the virtual memory the backend lists first`() {
        val virtual = hardware("Virtual Memory", "/vram", HardwareType.Memory)
        sensor(virtual, "Memory", SensorType.Load, 71f)
        sensor(virtual, "Memory Used", SensorType.Data, 41.2f)
        sensor(virtual, "Memory Available", SensorType.Data, 16.8f)
        val physical = hardware("Total Memory", "/ram", HardwareType.Memory)
        sensor(physical, "Memory Used", SensorType.Data, 12.4f)
        sensor(physical, "Memory Available", SensorType.Data, 19.6f)

        val data = data()

        assertEquals(12.4f, data.RamUsage)
        assertEquals(12.4f / 32f, data.RamUsagePercent)
    }

    // ------------------------------------------------------------- nothing

    @Test
    fun `empty hardware yields nulls instead of crashing`() {
        val result = HardwareMonitorData(0L, emptyList(), emptyList(), emptyList()).detectSensors()

        assertNull(result.cpuTemp)
        assertNull(result.cpuUsage)
        assertNull(result.cpuPower)
        assertNull(result.netDown)
        assertNull(result.netUp)
        assertTrue(result.gpus.isEmpty())
        assertTrue(result.selectedGpus("").isEmpty())
    }
}
