package app.htgmonitor.core.os.hardwaremonitor

import app.htgmonitor.core.common.hardwaremonitor.HardwareMonitorData
import app.htgmonitor.core.os.util.getByteBuffer
import app.htgmonitor.core.os.util.readString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import java.nio.ByteBuffer

private const val HARDWARE_SIZE = 260
private const val SENSOR_SIZE = 392
private const val NAME_SIZE = 128
private const val IDENTIFIER_SIZE = 128
private const val HEADER_SIZE = 8
private const val LENGTH_SIZE = 2

enum class Command(val value: Short) {
    Data(0),
    RefreshPresentMonApps(1),
    SelectPresentMonApp(2),
    PresentMonApps(3),
    SelectPollingRate(4),
    ;

    companion object {
        fun fromValue(value: Short) = entries.find { it.value == value } ?: Data
    }
}

object HardwareMonitorReader {

    private var _currentData: HardwareMonitorData = HardwareMonitorData(0L, emptyList(), emptyList(), emptyList())
    val currentData: Flow<HardwareMonitorData> = PipeClient
        .packetFlow
        .mapNotNull { packet -> parseMonitorPacket(packet, _currentData) }
        .onEach { _currentData = it }
}

/**
 * Decodes one packet from the monitor backend into the new data snapshot,
 * or returns null when the packet carries no new data.
 *
 * Layout (little endian, written by the backend's BinaryWriter):
 * Data          | hardware count (int) | sensor count (int) |
 *              | per hardware: name length (short), identifier length (short), name, identifier, type (int) |
 *              | per sensor: name length (short), identifier length (short), hardware identifier length (short),
 *              |              name, identifier, hardware identifier, type (int), value (float) |
 * PresentMonApps | app count (short) | per app: fixed 128 byte name |
 */
internal fun parseMonitorPacket(packet: Packet, current: HardwareMonitorData): HardwareMonitorData? {
    // A malformed packet must never take down the collector: the overlay would
    // freeze on its last reading instead of carrying on with the next packet.
    return try {
        decode(packet, current)
    } catch (e: Exception) {
        println("Skipping malformed monitor packet: ${e.message}")
        null
    }
}

private fun decode(packet: Packet, current: HardwareMonitorData): HardwareMonitorData? {
    return when (packet) {
        is Packet.Data -> {
            // read first 8 bytes to get the amount of hardware and sensors
            val (hardware, sensor) = readHardwareAndSensorCount(packet.data)
            if (hardware + sensor <= 0) {
                println("No hardware or sensor available, skipping")
                return null
            }

            val buffer = getByteBuffer(packet.data, packet.data.size - HEADER_SIZE, HEADER_SIZE)
            val hardwares = readHardware(buffer, hardware)
            val sensors = readSensor(buffer, sensor)
            current.copy(Hardwares = hardwares, Sensors = sensors, LastPollTime = System.currentTimeMillis())
        }

        is Packet.PresentMonApps -> {
            val appsCount = getByteBuffer(packet.data, LENGTH_SIZE, 0).short
            val buffer = getByteBuffer(packet.data, appsCount.toInt() * NAME_SIZE, LENGTH_SIZE)
            val apps = listOf("Auto") + readPresentMonApps(buffer, appsCount)
            current.copy(PresentMonApps = apps, LastPollTime = System.currentTimeMillis())
        }

        is Packet.SelectPresentMonApp -> null
        is Packet.SelectPollingRate -> null
    }
}

private fun readHardwareAndSensorCount(input: ByteArray): Pair<Int, Int> {
    val buffer = getByteBuffer(input, HEADER_SIZE, 0)
    return buffer.int to buffer.int
}

private fun readHardware(buffer: ByteBuffer, count: Int): List<HardwareMonitorData.Hardware> {
    return buildList {
        for (i in 0 until count) {
            val nameSize = buffer.short.toInt()
            val identifierSize = buffer.short.toInt()
            val hardware = HardwareMonitorData.Hardware(
                Name = buffer.readString(nameSize),
                Identifier = buffer.readString(identifierSize),
                HardwareType = HardwareMonitorData.HardwareType.fromValue(buffer.int),
            )
            add(hardware)
        }
    }
}

private fun readSensor(buffer: ByteBuffer, count: Int): List<HardwareMonitorData.Sensor> {
    return buildList {
        for (i in 0 until count) {
            val nameSize = buffer.short.toInt()
            val identifierSize = buffer.short.toInt()
            val hardwareIdentifier = buffer.short.toInt()
            val sensor = HardwareMonitorData.Sensor(
                Name = buffer.readString(nameSize),
                Identifier = buffer.readString(identifierSize),
                HardwareIdentifier = buffer.readString(hardwareIdentifier),
                SensorType = HardwareMonitorData.SensorType.fromValue(buffer.int),
                Value = buffer.float,
            )
            add(sensor)
        }
    }
}

private fun readPresentMonApps(buffer: ByteBuffer, count: Short): List<String> {
    return buildList {
        for (i in 0 until count) {
            add(buffer.readString(NAME_SIZE))
        }
    }
}
