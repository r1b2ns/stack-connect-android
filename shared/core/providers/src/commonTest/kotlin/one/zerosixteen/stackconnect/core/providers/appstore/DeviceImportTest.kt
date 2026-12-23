package one.zerosixteen.stackconnect.core.providers.appstore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceImportTest {
    private val udid = "00008110-001A2B3C4D5E6F70"

    private fun parse(text: String, name: String = "devices.txt") = DeviceImport.parse(text.encodeToByteArray(), name)

    @Test
    fun readsTabsCommasAndSpaces() {
        val expected = listOf(ImportedDevice(udid, "Test phone", "IOS"), ImportedDevice("mac-1", "Build Mac", "MAC_OS"))
        assertEquals(expected, parse("Device ID\tDevice Name\tDevice Platform\n$udid\tTest phone\tios\n\nmac-1\tBuild Mac\tmac"))
        assertEquals(expected, parse("$udid, Test phone, iOS\r\nmac-1,Build Mac,macOS"))
        assertEquals(listOf(ImportedDevice(udid, "Test phone")), parse("$udid   Test phone"))
        assertEquals(listOf(ImportedDevice(udid, "")), parse(udid))
    }

    @Test
    fun readsOtherEncodings() {
        assertEquals("Café", DeviceImport.parse("$udid\tCafé".toByteArray(Charsets.UTF_16), "a.txt").single().name)
    }

    @Test
    fun readsAPropertyList() {
        val list =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            <plist version="1.0"><dict><key>Device UDIDs</key><array>
              <dict><key>deviceIdentifier</key><string> $udid </string><key>deviceName</key><string>Test phone</string>
                <key>devicePlatform</key><string>tvos</string></dict>
              <dict><key>deviceName</key><string>No id</string></dict>
            </array></dict></plist>
            """.trimIndent()
        assertEquals(listOf(ImportedDevice(udid, "Test phone", "IOS")), parse(list, "team.deviceids"))
        assertEquals(1, parse(list, "any").size)
    }

    @Test
    fun explainsWhyAFileIsRefused() {
        listOf("" to "a.txt", "device id\tdevice name" to "a.txt", "nonsense" to "a.plist", "<plist><dict/></plist>" to "a.plist").forEach {
            assertFailsWith<DeviceImportException>(it.first) { parse(it.first, it.second) }
        }
    }

    @Test
    fun knowsTheShapesOfAnId() {
        assertTrue(ImportedDevice(udid.lowercase(), "").looksValid)
        assertTrue(ImportedDevice("a".repeat(40), "").looksValid)
        assertFalse(ImportedDevice("mac-1", "").looksValid)
    }
}
