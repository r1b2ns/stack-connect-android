package one.zerosixteen.stackconnect.core.designsystem.search

import java.text.Normalizer

/**
 * Search in what a list already has: no request, only the fields a row shows. Every list finds the same way: spaces
 * around the query, case and accents do not count ("jose" finds "José").
 */
object StackSearch {
    fun isActive(query: String): Boolean = query.isNotBlank()

    /** An empty query finds everything. */
    fun matches(query: String, vararg fields: String?): Boolean = matches(fold(query.trim()), fields.asList())

    fun <T> filter(items: List<T>, query: String, fields: (T) -> List<String?>): List<T> {
        if (!isActive(query)) return items
        val needle = fold(query.trim())
        return items.filter { matches(needle, fields(it)) }
    }

    private fun matches(needle: String, fields: List<String?>): Boolean =
        needle.isEmpty() || fields.any { it != null && needle in fold(it) }

    /** The same for texts that only differ in case or accents. */
    fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase()

    private val marks = Regex("\\p{Mn}+")
}
