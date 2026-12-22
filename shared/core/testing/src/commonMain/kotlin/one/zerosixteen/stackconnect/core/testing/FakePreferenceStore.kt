package one.zerosixteen.stackconnect.core.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.preferences.PreferenceKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore

/** Same behaviour as the real store, in memory. */
class FakePreferenceStore : PreferenceStore {
    private val stored = MutableStateFlow<Map<String, Any>>(emptyMap())

    val names: Set<String> get() = stored.value.keys

    override fun <T : Any> observe(key: PreferenceKey<T>): Flow<T> = stored.map { it.read(key) }.distinctUntilChanged()

    override suspend fun <T : Any> set(key: PreferenceKey<T>, value: T) = stored.update { it + (key.name to value) }

    override suspend fun remove(key: PreferenceKey<*>) = stored.update { it - key.name }

    override suspend fun <T : Any> update(key: PreferenceKey<T>, transform: (T) -> T) =
        stored.update { it + (key.name to transform(it.read(key))) }

    override suspend fun clear(keep: (String) -> Boolean) = stored.update { all -> all.filterKeys(keep) }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> Map<String, Any>.read(key: PreferenceKey<T>): T = this[key.name] as T? ?: key.default
}
