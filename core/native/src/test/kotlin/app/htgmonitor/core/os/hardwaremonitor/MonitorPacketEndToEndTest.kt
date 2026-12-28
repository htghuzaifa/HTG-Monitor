package app.htgmonitor.core.os.hardwaremonitor

import app.htgmonitor.core.common.hardwaremonitor.ALL_GPUS
import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.core.common.hardwaremonitor.FPSAverage
import app.htgmonitor.core.common.hardwaremonitor.RamUsage
import app.htgmonitor.core.common.hardwaremonitor.RamUsagePercent
import app.htgmonitor.core.common.hardwaremonitor.detectSensors
import app.htgmonitor.core.common.hardwaremonitor.selectedGpus
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * End-to-end check of the path the overlay depends on: bytes as the C#
 * backend writes them -> the app's packet parser -> hardware detection.
 *
 * The packet builder below mirrors MonitorPoller.WriteDataToStream and the
 * names are the ones LibreHardwareMonitorLib 0.9.6 produces.
 */
class MonitorPacketEndToEndTest {

    // ------------------------------------------------- backend-side builder

    private class Dump {
        class Hw(val name: String, val id: String, val type: Int)
        class Sn(val name: String, val id: String, val hwId: String, val type: Int, val value: Float)

        val hardwares = mutableListOf<Hw>()
        val sensors = mutableListOf<Sn>()
        private val nextIndex = mutableMapOf<String, Int>()

        fun hardware(rawName: String, id: String, type: HardwareMonitorData.HardwareType) =
            Hw(sanitize(rawName), id, type.value).also { hardwares += it }

        fun sensor(hw: Hw, rawName: String, type: HardwareMonitorData.SensorType, value: Float) =
            sensor(hw, sanitize(rawName), "${hw.id}/${type.name.lowercase()}/${nextIndex(hw, type)}", type.value, value)

        fun sensor(hw: Hw, name: String, id: String, type: Int, value: Float) =
            Sn(name, id, hw.id, type, value).also { sensors += it }

        private fun nextIndex(hw: Hw, type: HardwareMonitorData.SensorType): Int =
            nextIndex.merge("${hw.id}/${type.name.lowercase()}", 1, Int::plus)!! - 1

        /** MonitorPoller.WriteDataToStream, without the leading command. */
        fun dataPayload(): ByteArray {
            val buffer = ByteBuffer.allocate(1 shl 18).order(ByteOrder.LITTLE_ENDIAN)
            buffer.putInt(hardwares.size)
            buffer.putInt(sensors.size)
            // every length prefix comes before the strings it describes
            for (hardware in hardwares) {
                writeLengths(buffer, hardware.name, hardware.id)
                writeString(buffer, hardware.name)
                writeString(buffer, hardware.id)
                buffer.putInt(hardware.type)
            }
            for (sensor in sensors) {
                writeLengths(buffer, sensor.name, sensor.id, sensor.hwId)
                writeString(buffer, sensor.name)
                writeString(buffer, sensor.id)
                writeString(buffer, sensor.hwId)
                buffer.putInt(sensor.type)
                buffer.putFloat(sensor.value)
            }
            return buffer.flip().let { ByteArray(it.remaining()).also(it::get) }
        }

        /** PipeHost framing: command (2 bytes) then the payload size (4 bytes). */
        fun frame(command: Command, payload: ByteArray): ByteArray =
            ByteBuffer.allocate(6 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
                .putShort(command.value)
                .putInt(payload.size + 4)
                .put(payload)
                .array()

        private fun writeLengths(buffer: ByteBuffer, vararg values: String) {
            values.forEach { buffer.putShort(it.toByteArray(Charsets.UTF_8).size.toShort()) }
        }

        private fun writeString(buffer: ByteBuffer, value: String) {
            buffer.put(value.toByteArray(Charsets.UTF_8))
        }

        companion object {
            /** MonitorPoller.RemoveSpecialCharacters. */
            fun sanitize(name: String) = Regex("[^a-zA-Z0-9_ .]+").replace(name, "_")
        }
    }

    private fun intelDesktop(): Dump = Dump().also { dump ->
        val cpu = dump.hardware("Intel Core i7-12700K", "/intelcpu/0", HardwareMonitorData.HardwareType.Cpu)
        dump.sensor(cpu, "Bus Speed", HardwareMonitorData.SensorType.Clock, 100f)
        dump.sensor(cpu, "CPU Core #1", HardwareMonitorData.SensorType.Clock, 4400f)
        dump.sensor(cpu, "CPU Total", HardwareMonitorData.SensorType.Load, 9.4f)
        dump.sensor(cpu, "CPU Core #1", HardwareMonitorData.SensorType.Load, 12f)
        dump.sensor(cpu, "CPU Core #1", HardwareMonitorData.SensorType.Voltage, 1.1f)
        dump.sensor(cpu, "Core Max", HardwareMonitorData.SensorType.Temperature, 46f)
        dump.sensor(cpu, "Core Average", HardwareMonitorData.SensorType.Temperature, 41f)
        dump.sensor(cpu, "CPU Core #1", HardwareMonitorData.SensorType.Temperature, 40f)
        dump.sensor(cpu, "CPU Package", HardwareMonitorData.SensorType.Temperature, 45.3f)
        dump.sensor(cpu, "CPU Core #1 Distance to TjMax", HardwareMonitorData.SensorType.Temperature, 62f)
        dump.sensor(cpu, "CPU Package", HardwareMonitorData.SensorType.Power, 32.7f)
        dump.sensor(cpu, "CPU Cores", HardwareMonitorData.SensorType.Power, 20f)

        val virtualMemory = dump.hardware("Virtual Memory", "/vram", HardwareMonitorData.HardwareType.Memory)
        dump.sensor(virtualMemory, "Memory", HardwareMonitorData.SensorType.Load, 71f)
        dump.sensor(virtualMemory, "Memory Used", HardwareMonitorData.SensorType.Data, 41.2f)
        dump.sensor(virtualMemory, "Memory Available", HardwareMonitorData.SensorType.Data, 16.8f)
        val memory = dump.hardware("Total Memory", "/ram", HardwareMonitorData.HardwareType.Memory)
        dump.sensor(memory, "Memory Used", HardwareMonitorData.SensorType.Data, 12.4f)
        dump.sensor(memory, "Memory Available", HardwareMonitorData.SensorType.Data, 19.6f)

        val superIo = dump.hardware("Nuvoton NCT6798D", "/lpc/nuvoton-nct6798d/0", HardwareMonitorData.HardwareType.SuperIO)
        dump.sensor(superIo, "Temperature 1", HardwareMonitorData.SensorType.Temperature, 33f)
        dump.sensor(superIo, "CPU Fan", HardwareMonitorData.SensorType.Fan, 900f)

        val igpu = dump.hardware("Intel(R) UHD Graphics 770", "/gpu-intel-integrated/4690", HardwareMonitorData.HardwareType.GpuIntel)
        dump.sensor(igpu, "GPU Core", HardwareMonitorData.SensorType.Temperature, 39f)
        dump.sensor(igpu, "D3D Dedicated Memory Used", HardwareMonitorData.SensorType.SmallData, 68f)
        dump.sensor(igpu, "D3D Shared Memory Used", HardwareMonitorData.SensorType.SmallData, 412f)
        dump.sensor(igpu, "D3D Shared Memory Total", HardwareMonitorData.SensorType.SmallData, 16384f)
        dump.sensor(igpu, "GPU Power", HardwareMonitorData.SensorType.Power, 3.2f)
        dump.sensor(igpu, "D3D 3D", HardwareMonitorData.SensorType.Load, 6f)

        val nvidia = dump.hardware("NVIDIA GeForce RTX 4070", "/gpu-nvidia/0", HardwareMonitorData.HardwareType.GpuNvidia)
        dump.sensor(nvidia, "GPU Core", HardwareMonitorData.SensorType.Temperature, 58.6f)
        dump.sensor(nvidia, "GPU Hot Spot", HardwareMonitorData.SensorType.Temperature, 66f)
        dump.sensor(nvidia, "GPU Core", HardwareMonitorData.SensorType.Load, 37f)
        dump.sensor(nvidia, "GPU Memory Controller", HardwareMonitorData.SensorType.Load, 21f)
        dump.sensor(nvidia, "GPU Video Engine", HardwareMonitorData.SensorType.Load, 0f)
        dump.sensor(nvidia, "GPU Power", HardwareMonitorData.SensorType.Load, 48f)
        dump.sensor(nvidia, "GPU Memory", HardwareMonitorData.SensorType.Load, 58f)
        dump.sensor(nvidia, "GPU Memory Used", HardwareMonitorData.SensorType.SmallData, 7144f)
        dump.sensor(nvidia, "GPU Memory Total", HardwareMonitorData.SensorType.SmallData, 12288f)
        dump.sensor(nvidia, "GPU Package", HardwareMonitorData.SensorType.Power, 143.9f)
        dump.sensor(nvidia, "12VHPWR Pin 1", HardwareMonitorData.SensorType.Power, 23f)

        for ((name, id, gb) in listOf(
            Triple("WAN Miniport (IP)", "/nic/wan-ip", 0f),
            Triple("Hyper-V Virtual Ethernet Adapter", "/nic/hyperv", 999f),
            Triple("TAP-Windows Adapter V9", "/nic/tap", 500f),
        )) {
            val nic = dump.hardware(name, id, HardwareMonitorData.HardwareType.Network)
            dump.sensor(nic, "Data Downloaded", HardwareMonitorData.SensorType.Data, gb)
            dump.sensor(nic, "Download Speed", HardwareMonitorData.SensorType.Throughput, 0f)
            dump.sensor(nic, "Upload Speed", HardwareMonitorData.SensorType.Throughput, 0f)
        }
        val ethernet = dump.hardware("Intel(R) Ethernet Connection (7) I219-V", "/nic/eth", HardwareMonitorData.HardwareType.Network)
        dump.sensor(ethernet, "Data Downloaded", HardwareMonitorData.SensorType.Data, 120f)
        dump.sensor(ethernet, "Download Speed", HardwareMonitorData.SensorType.Throughput, 41_000.5f)
        dump.sensor(ethernet, "Upload Speed", HardwareMonitorData.SensorType.Throughput, 900f)

        val presentMon = dump.hardware("PresentMon", "/presentmon", HardwareMonitorData.HardwareType.EmbeddedController)
        dump.sensor(presentMon, "Frametime", "/presentmon/frametime", HardwareMonitorData.SensorType.SmallData.value, 6.8f)
        dump.sensor(presentMon, "Average FPS", "/presentmon/fps_avg", HardwareMonitorData.SensorType.SmallData.value, 147f)
        dump.sensor(presentMon, "1% Low FPS", "/presentmon/fps_1low", HardwareMonitorData.SensorType.SmallData.value, 96f)
        dump.sensor(presentMon, "Average Frametime", "/presentmon/frametime_avg", HardwareMonitorData.SensorType.SmallData.value, 6.8f)
    }

    // ---------------------------------------------------------------- tests

    @Test
    fun `a full intel desktop dump decodes and detects every stat`() {
        val dump = intelDesktop()

        val data = assertNotNull(parseMonitorPacket(Packet.Data(dump.dataPayload()), HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())))

        // the wire format round-trips exactly
        assertEquals(dump.hardwares.map { it.name }, data.Hardwares.map { it.Name })
        assertEquals(dump.hardwares.map { it.id }, data.Hardwares.map { it.Identifier })
        assertEquals(dump.sensors.size, data.Sensors.size)
        assertEquals(HardwareMonitorData.HardwareType.PowerMonitor, HardwareMonitorData.HardwareType.fromValue(13))
        assertEquals(HardwareMonitorData.HardwareType.Unknown, HardwareMonitorData.HardwareType.fromValue(99))

        val detected = data.detectSensors()

        // CPU
        assertEquals("/intelcpu/0/temperature/3", detected.cpuTemp?.Identifier)
        assertEquals(45.3f, detected.cpuTemp?.Value)
        assertEquals("/intelcpu/0/load/0", detected.cpuUsage?.Identifier)
        assertEquals("/intelcpu/0/power/0", detected.cpuPower?.Identifier)
        assertEquals(32.7f, detected.cpuPower?.Value)

        // GPU: the card, not the graphics built into the CPU
        val gpu = assertNotNull(detected.primaryGpu)
        assertEquals("/gpu-nvidia/0", gpu.hardware.Identifier)
        assertEquals("/gpu-nvidia/0/temperature/0", gpu.temp?.Identifier)
        assertEquals(58.6f, gpu.temp?.Value)
        assertEquals("/gpu-nvidia/0/load/0", gpu.usage?.Identifier)
        assertEquals("/gpu-nvidia/0/power/0", gpu.power?.Identifier)
        assertEquals(143.9f, gpu.power?.Value)
        assertEquals("/gpu-nvidia/0/smalldata/0", gpu.vramUsed?.Identifier)
        assertEquals(7144f / 12288f * 100f, gpu.vramPercent())
        assertEquals(2, detected.gpus.size)
        assertTrue(detected.gpus[1].isIntegrated)
        assertEquals(listOf("/gpu-nvidia/0", "/gpu-intel-integrated/4690"), detected.selectedGpus(ALL_GPUS).map { it.hardware.Identifier })

        // Network
        assertEquals("/nic/eth", detected.netDown?.HardwareIdentifier)
        assertEquals(41_000.5f, detected.netDown?.Value)

        // RAM is physical memory
        assertEquals(12.4f, data.RamUsage)
        assertEquals(12.4f / 32f, data.RamUsagePercent)

        // FPS comes straight from the PresentMon identifiers
        assertEquals(147, data.FPSAverage)
    }

    @Test
    fun `later packets replace the previous snapshot`() {
        val first = parseMonitorPacket(Packet.Data(intelDesktop().dataPayload()), HardwareMonitorData(0L, emptyList(), emptyList(), emptyList()))
        assertNotNull(first)

        val apps = parseMonitorPacket(Packet.PresentMonApps(appsPayload(listOf("cyberpunk2077.exe", "steam.exe"))), first)

        assertEquals(listOf("Auto", "cyberpunk2077.exe", "steam.exe"), apps?.PresentMonApps)
        assertEquals(first?.Sensors, apps?.Sensors)
    }

    @Test
    fun `an empty dump is skipped`() {
        val empty = Dump()
        assertNull(parseMonitorPacket(Packet.Data(empty.dataPayload()), HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())))
    }

    @Test
    fun `a malformed packet is skipped without breaking later packets`() {
        val current = HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())

        val truncated = parseMonitorPacket(Packet.Data(intelDesktop().dataPayload().copyOf(40)), current)
        assertNull(truncated)

        val garbage = parseMonitorPacket(Packet.Data(ByteArray(64) { 0x7f }), current)
        assertNull(garbage)

        val negative = parseMonitorPacket(Packet.Data(byteArrayOf(0, 0, 0, -1, 0, 0, 0, -1)), current)
        assertNull(negative)

        val good = parseMonitorPacket(Packet.Data(intelDesktop().dataPayload()), current)
        assertNotNull(good)
        assertTrue(good.Sensors.isNotEmpty())
    }

    @Test
    fun `client commands carry no data`() {
        val current = HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())
        assertNull(parseMonitorPacket(Packet.SelectPollingRate(250), current))
        assertNull(parseMonitorPacket(Packet.SelectPresentMonApp("game.exe"), current))
    }

    @Test
    fun `framed packets expose the payload length the pipe reader expects`() {
        val payload = intelDesktop().dataPayload()
        val framed = intelDesktop().frame(Command.Data, payload)
        val buffer = ByteBuffer.wrap(framed).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals(Command.Data.value, buffer.short)
        assertEquals(payload.size + 4, buffer.int)
        assertEquals(payload.size + 4, framed.size - 2)
    }

    @Test
    fun `a dump with a thousand sensors decodes`() {
        val dump = Dump()
        val cpu = dump.hardware("Intel Core i9-14900K", "/intelcpu/0", HardwareMonitorData.HardwareType.Cpu)
        repeat(400) { dump.sensor(cpu, "CPU Core #${it + 1} Distance to TjMax", HardwareMonitorData.SensorType.Temperature, 50f) }
        repeat(300) { dump.sensor(cpu, "CPU Core #${it + 1}", HardwareMonitorData.SensorType.Load, 10f) }
        dump.sensor(cpu, "CPU Package", HardwareMonitorData.SensorType.Temperature, 60f)
        dump.sensor(cpu, "CPU Total", HardwareMonitorData.SensorType.Load, 10f)
        val gpu = dump.hardware("NVIDIA GeForce RTX 4090", "/gpu-nvidia/0", HardwareMonitorData.HardwareType.GpuNvidia)
        repeat(298) { dump.sensor(gpu, "12VHPWR Pin ${it + 1}", HardwareMonitorData.SensorType.Power, 1f) }

        val data = assertNotNull(parseMonitorPacket(Packet.Data(dump.dataPayload()), HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())))

        assertEquals(1000, data.Sensors.size)
        val detected = data.detectSensors()
        assertEquals("CPU Package", detected.cpuTemp?.Name)
        assertEquals("CPU Total", detected.cpuUsage?.Name)
        // 298 per-pin power sensors and no package sensor: none of the pins may be picked
        assertNull(detected.gpus.single().power)

        dump.sensor(gpu, "GPU Package", HardwareMonitorData.SensorType.Power, 300f)
        val withPackage = assertNotNull(parseMonitorPacket(Packet.Data(dump.dataPayload()), data)).detectSensors()
        assertEquals("GPU Package", withPackage.gpus.single().power?.Name)
    }

    private fun appsPayload(apps: List<String>): ByteArray {
        val buffer = ByteBuffer.allocate(2 + apps.size * 128).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(apps.size.toShort())
        apps.forEach { app ->
            val bytes = app.toByteArray(Charsets.UTF_8).copyOf(128)
            buffer.put(bytes)
        }
        return buffer.array()
    }
}
