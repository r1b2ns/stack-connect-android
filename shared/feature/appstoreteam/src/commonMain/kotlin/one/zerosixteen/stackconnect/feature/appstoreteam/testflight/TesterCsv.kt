package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.drop
import one.zerosixteen.stackconnect.feature.appstoreteam.common.isEmail
import java.nio.charset.CharacterCodingException

/** Somebody a file asks to invite. */
@Immutable
data class TesterRow(val firstName: String, val lastName: String, val email: String) {
    val displayName: String get() = "$firstName $lastName".trim().ifEmpty { email }

    /** What makes two rows the same person. */
    val key: String get() = email.lowercase()
}

/** Reads the people of a CSV file: first name, last name and address, in this order. */
object TesterCsv {
    private val headers = setOf("email", "e-mail")

    /** Lines without a usable address are left out, and so is an address that comes a second time. */
    fun parse(content: ByteArray): List<TesterRow> {
        val lines = decode(content).lines().filter { it.isNotBlank() }.map(::cells)
        val rows = if (lines.firstOrNull()?.take(COLUMNS)?.any { it.lowercase() in headers } == true) lines.drop(1) else lines
        return rows
            .filter { it.size >= COLUMNS && isEmail(it[2]) }
            .map { TesterRow(it[0], it[1], it[2]) }
            .distinctBy { it.key }
    }

    private fun decode(content: ByteArray): String = try {
        content.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
    } catch (_: CharacterCodingException) {
        content.toString(Charsets.ISO_8859_1)
    }

    /** A comma inside quotes is text, and two quotes are one. */
    private fun cells(line: String): List<String> {
        val cells = mutableListOf(StringBuilder())
        var isQuoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && isQuoted && line.getOrNull(index + 1) == '"' -> {
                    cells.last().append(char)
                    index++
                }

                char == '"' -> {
                    isQuoted = !isQuoted
                }

                char == ',' && !isQuoted -> {
                    cells += StringBuilder()
                }

                else -> {
                    cells.last().append(char)
                }
            }
            index++
        }
        return cells.map { it.toString().trim() }
    }

    private const val COLUMNS = 3
}
