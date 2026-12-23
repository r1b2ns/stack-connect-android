package one.zerosixteen.stackconnect.feature.appstoreteam.common

import java.text.Collator

/** The initials of a person in their avatar: first and last name, or the first letter of what stands for them. */
internal fun initialsOf(firstName: String?, lastName: String?, fallback: String?): String =
    listOfNotNull(firstName, lastName)
        .mapNotNull { it.trim().firstOrNull() }
        .ifEmpty { listOfNotNull(fallback?.trim()?.firstOrNull()) }
        .joinToString("")
        .uppercase()
        .ifEmpty { "?" }

/** By name as the language of the user sorts it, without a difference between capitals and small letters. */
internal fun <T> List<T>.sortedByName(name: (T) -> String): List<T> {
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    return sortedWith { a, b -> collator.compare(name(a), name(b)) }
}
