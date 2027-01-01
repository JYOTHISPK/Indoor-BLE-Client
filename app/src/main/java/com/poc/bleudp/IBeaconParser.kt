package com.poc.bleudp

data class IBeaconReading(
    val minor: Int,
    val rssi: Int
)

object IBeaconParser {
    private const val APPLE_MANUFACTURER_ID = 0x004C
    private const val IBEACON_PREFIX_1: Byte = 0x02
    private const val IBEACON_PREFIX_2: Byte = 0x15
    private const val MIN_DATA_LENGTH = 23

    /**
     * Parses an Apple iBeacon manufacturer payload.
     * Returns null when the payload is not a valid iBeacon frame.
     */
    fun parse(manufacturerData: ByteArray?, rssi: Int): IBeaconReading? {
        val data = manufacturerData ?: return null
        if (data.size < MIN_DATA_LENGTH) return null
        if (data[0] != IBEACON_PREFIX_1 || data[1] != IBEACON_PREFIX_2) return null

        val minor = ((data[20].toInt() and 0xFF) shl 8) or (data[21].toInt() and 0xFF)
        return IBeaconReading(minor = minor, rssi = rssi)
    }

    fun toJson(reading: IBeaconReading): String {
        return """{"type":"ble","minor":${reading.minor},"rssi":${reading.rssi}}"""
    }
}
