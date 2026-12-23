package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The last answer of a list that is never stored, while the app runs: a list and the detail over it show the same, and a
 * change made in one shows in the other.
 */
internal class LastAnswers<T> {
    private val answers = MutableStateFlow<Map<String, List<T>>>(emptyMap())

    /** `null` until it was read once. */
    fun observe(key: String): Flow<List<T>?> = answers.map { it[key] }.distinctUntilChanged()

    fun find(key: String): List<T>? = answers.value[key]

    fun save(key: String, items: List<T>) = answers.update { it + (key to items) }

    /** Does nothing for a list nobody read: a part of it would look like all of it. */
    fun change(key: String, change: (List<T>) -> List<T>) = answers.update { all ->
        all[key]?.let { all + (key to change(it)) } ?: all
    }
}
