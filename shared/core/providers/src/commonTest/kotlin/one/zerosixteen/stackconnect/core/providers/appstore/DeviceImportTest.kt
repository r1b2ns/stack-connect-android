package one.zerosixteen.stackconnect.core.providers.appstore

import java.nio.ByteBuffer
import kotlin.io.encoding.Base64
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

    /** As `plutil -convert binary1` writes it. */
    @Test
    fun readsABinaryPropertyList() {
        val list = Base64.decode(
            "YnBsaXN0MDDRAQJcRGV2aWNlIFVESURzowMKDtMEBQYHCAlfEBBkZXZpY2VJZGVudGlmaWVyWmRldmljZU5hbWVeZGV2aWNlUGxhdGZvcm1fEB" +
                "kwMDAwODExMC0wMDFBMkIzQzRENUU2RjcwagBDAGEAZgDpACAAcABoAG8AbgBlU2lvc9MEBQYLDA1VbWFjLTFZQnVpbGQgTWFjU21hY9IFDxAR" +
                "UXhVTm8gaWQQAwgLGBwjNkFQbIGFjJKcoKWnrQAAAAAAAAEBAAAAAAAAABIAAAAAAAAAAAAAAAAAAACv",
        )
        val expected = listOf(ImportedDevice(udid, "Caf\u00e9 phone", "IOS"), ImportedDevice("mac-1", "Build Mac", "MAC_OS"))
        assertEquals(expected, DeviceImport.parse(list, "team.deviceids"))
        assertEquals(expected, DeviceImport.parse(list, "team"))
        // A cut or changed file says so, and never hangs.
        listOf(list.copyOf(60), list.copyOf(20), list.copyOf().also { it.fill(1, 8, 40) }).forEach { broken ->
            assertFailsWith<DeviceImportException> { DeviceImport.parse(broken, "team.deviceids") }
        }
    }

    /** @param next which list the entries of each list are. */
    private fun listsOfLists(count: Int, next: (Int) -> Int): ByteArray {
        val size = 200
        val objects = (0..<count).map { index ->
            byteArrayOf(0xAF.toByte(), 0x10, size.toByte()) + ByteArray(size) { next(index).toByte() }
        }
        val start = "bplist00".encodeToByteArray()
        val offsets = objects.runningFold(start.size) { at, content -> at + content.size }
        val table = ByteBuffer.allocate(count * 2)
        offsets.take(count).forEach { table.putShort(it.toShort()) }
        val end = ByteBuffer.allocate(32)
        end.put(6, 2)
        end.put(7, 1)
        end.putLong(8, count.toLong())
        end.putLong(24, offsets.last().toLong())
        return objects.fold(start) { all, content -> all + content } + table.array() + end.array()
    }

    /** Each of them is a few kilobytes that stand for more than any memory holds. */
    @Test
    fun aFileMadeToFillTheMemoryIsRefused() {
        val doubling = (1..30).joinToString("") { "<!ENTITY e$it \"&e${it - 1};&e${it - 1};\">" }
        val entities = "<?xml version=\"1.0\"?><!DOCTYPE plist [<!ENTITY e0 \"x\">$doubling]>" +
            "<plist><array><string>&e30;</string></array></plist>"
        val files = listOf(
            listsOfLists(10) { (it + 1).coerceAtMost(9) },
            listsOfLists(1) { 0 },
            entities.encodeToByteArray(),
            ("<plist>" + "<array>".repeat(100_000) + "</array>".repeat(100_000) + "</plist>").encodeToByteArray(),
        )
        files.forEach { file -> assertFailsWith<DeviceImportException> { DeviceImport.parse(file, "team.deviceids") } }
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
