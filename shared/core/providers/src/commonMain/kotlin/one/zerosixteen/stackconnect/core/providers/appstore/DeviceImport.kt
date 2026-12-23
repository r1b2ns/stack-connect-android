package one.zerosixteen.stackconnect.core.providers.appstore

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cannot_decode_the_file_contents
import one.zerosixteen.stackconnect.core.resources.invalid_deviceids_structure_expected_a
import one.zerosixteen.stackconnect.core.resources.the_file_is_empty
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import javax.xml.parsers.DocumentBuilderFactory

data class ImportedDevice(val udid: String, val name: String, val platform: String? = null) {
    /** The two shapes Apple uses. A wrong one is still shown, so the user can correct it. */
    val looksValid: Boolean get() = knownShapes.any { it.matches(udid.uppercase()) }

    private companion object {
        val knownShapes = listOf(Regex("[0-9A-F]{8}-[0-9A-F]{16}"), Regex("[0-9A-F]{40}"))
    }
}

class DeviceImportException(val text: UiText) : Exception("The device file cannot be imported")

/** Reads the lists of devices App Store Connect accepts: a `.deviceids` property list, or text with one device a line. */
object DeviceImport {
    private val listNames = listOf("Device UDIDs", "DeviceUDIDs", "deviceUDIDs")
    private val headers = listOf("device id", "udid", "identifier", "device name")
    private val appleMobile = listOf("ios", "tvos", "watchos", "visionos")

    /** Throws [DeviceImportException]. */
    fun parse(content: ByteArray, fileName: String): List<ImportedDevice> {
        val name = fileName.lowercase()
        val isBinary = BinaryPropertyList.isOne(content)
        val text = if (isBinary) "" else decode(content)
        val devices = when {
            isBinary -> fromPropertyList(BinaryPropertyList.parse(content) ?: undecodable())
            name.endsWith(".deviceids") || name.endsWith(".plist") || text.startsWith("<?xml") -> fromPropertyList(fromXml(text))
            else -> fromText(text)
        }
        return devices.ifEmpty {
            throw DeviceImportException(UiText.of(Res.string.the_file_is_empty))
        }
    }

    private fun decode(content: ByteArray): String = listOf(Charsets.UTF_8, Charsets.UTF_16)
        .firstNotNullOfOrNull { content.decodeAs(it) }
        ?: content.toString(Charsets.ISO_8859_1)

    private fun ByteArray.decodeAs(charset: Charset): String? = try {
        charset
            .newDecoder()
            .decode(ByteBuffer.wrap(this))
            .toString()
            .removePrefix("\uFEFF")
    } catch (_: CharacterCodingException) {
        null
    }

    private fun fromText(text: String): List<ImportedDevice> {
        val lines = text.lines().map(String::trim).filter(String::isNotEmpty)
        val rows = if (lines.firstOrNull()?.lowercase()?.let { first -> headers.any { it in first } } == true) lines.drop(1) else lines
        return rows
            .map { line ->
                when {
                    '\t' in line -> line.split('\t').map(String::trim)
                    ',' in line -> line.split(',').map(String::trim)
                    else -> line.split(Regex("\\s+"), limit = 2)
                }
            }.filter { it.first().isNotEmpty() }
            .map { ImportedDevice(it.first(), it.getOrElse(1) { "" }, platformOf(it.getOrNull(2))) }
    }

    private fun undecodable(): Nothing = throw DeviceImportException(UiText.of(Res.string.cannot_decode_the_file_contents))

    /** @param root the dictionary of the file, whatever way it was written. */
    private fun fromPropertyList(root: Any?): List<ImportedDevice> {
        val devices = (root as? Map<*, *>)?.let { all -> listNames.firstNotNullOfOrNull { all[it] as? List<*> } }
            ?: throw DeviceImportException(UiText.of(Res.string.invalid_deviceids_structure_expected_a))
        return devices.filterIsInstance<Map<*, *>>().mapNotNull { device ->
            val udid = device.text("deviceIdentifier", "DeviceID", "udid")?.ifEmpty { null } ?: return@mapNotNull null
            ImportedDevice(
                udid = udid,
                name = device.text("deviceName", "DeviceName", "name").orEmpty(),
                platform = platformOf(device.text("devicePlatform", "DevicePlatform", "platform")),
            )
        }
    }

    private fun Map<*, *>.text(vararg names: String): String? = names.firstNotNullOfOrNull { get(it) as? String }?.trim()

    private fun fromXml(text: String): Any? = try {
        parseXml(text)?.children()?.firstOrNull()?.value()
    } catch (_: StackOverflowError) {
        // Lists in lists without end: no Mac writes that.
        undecodable()
    }

    /** A `dict` is a flat list of a key and its value. */
    private fun Element.value(): Any? = when (tagName) {
        "string" -> textContent

        "array" -> children().map { it.value() }

        "dict" -> children()
            .chunked(2)
            .filter { it.size == 2 && it.first().tagName == "key" }
            .associate { (key, value) -> key.textContent.trim() to value.value() }

        else -> null
    }

    private fun parseXml(text: String): Element? = try {
        // Files of others. One entity made of others can be larger than the memory, and Apple has none.
        if ("<!ENTITY" in text) undecodable()
        val factory = DocumentBuilderFactory.newInstance()
        // None is ever loaded either.
        factory.isExpandEntityReferences = false
        val builder = factory.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        builder.setErrorHandler(null)
        builder.parse(InputSource(StringReader(text))).documentElement
    } catch (_: SAXException) {
        undecodable()
    }

    private fun Element.children(): List<Element> = (0..<childNodes.length)
        .map(childNodes::item)
        .filter { it.nodeType == Node.ELEMENT_NODE }
        .filterIsInstance<Element>()

    private fun platformOf(raw: String?): String? = raw?.lowercase()?.let { platform ->
        when {
            "mac" in platform -> "MAC_OS"
            appleMobile.any { it in platform } -> "IOS"
            else -> null
        }
    }
}
