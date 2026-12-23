package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The last answers of a call that is never stored, while the app runs: a list and the detail over it show the same, and a
 * change made in one shows in the other.
 */
internal class LastAnswers<T : Any> {
    private val answers = MutableStateFlow<Map<String, T>>(emptyMap())

    /** `null` until it was read once. */
    fun observe(key: String): Flow<T?> = answers.map { it[key] }.distinctUntilChanged()

    fun find(key: String): T? = answers.value[key]

    fun save(key: String, answer: T) = answers.update { it + (key to answer) }

    /** Does nothing for what nobody read: a part of it would look like all of it. */
    fun change(key: String, change: (T) -> T) = answers.update { all -> all[key]?.let { all + (key to change(it)) } ?: all }

    /** For something that is in more than one list. */
    fun changeAll(change: (T) -> T) = answers.update { all -> all.mapValues { (_, answer) -> change(answer) } }
}
