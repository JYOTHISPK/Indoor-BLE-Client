package com.poc.bleudp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IBeaconParserTest {

    @Test
    fun `parse returns minor and rssi for valid iBeacon payload`() {
        val payload = ByteArray(23)
        payload[0] = 0x02
        payload[1] = 0x15
        // UUID (16 bytes) left as zeros
        // major
        payload[18] = 0x00
        payload[19] = 0x01
        // minor = 0x01 0x02 = 258
        payload[20] = 0x01
        payload[21] = 0x02
        // tx power
        payload[22] = (-59).toByte()

        val reading = IBeaconParser.parse(payload, rssi = -63)

        requireNotNull(reading)
        assertEquals(258, reading.minor)
        assertEquals(-63, reading.rssi)
    }

    @Test
    fun `parse returns null for non iBeacon payload`() {
        val payload = ByteArray(23)
        payload[0] = 0x01
        payload[1] = 0x02

        assertNull(IBeaconParser.parse(payload, rssi = -50))
    }

    @Test
    fun `parse returns null for short payload`() {
        val payload = byteArrayOf(0x02, 0x15, 0x00)

        assertNull(IBeaconParser.parse(payload, rssi = -50))
    }

    @Test
    fun `parse returns null for missing payload`() {
        assertNull(IBeaconParser.parse(null, rssi = -50))
    }

    @Test
    fun `toJson formats UDP payload`() {
        val json = IBeaconParser.toJson(IBeaconReading(minor = 7, rssi = -70))

        assertEquals("""{"type":"ble","minor":7,"rssi":-70}""", json)
    }
}
