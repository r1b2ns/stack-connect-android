package one.zerosixteen.stackconnect.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath
import one.zerosixteen.stackconnect.core.common.StackLog

interface PreferenceStore {
    fun <T : Any> observe(key: PreferenceKey<T>): Flow<T>

    suspend fun <T : Any> set(key: PreferenceKey<T>, value: T)

    /** Back to the default. */
    suspend fun remove(key: PreferenceKey<*>)

    /** Atomic read and write. */
    suspend fun <T : Any> update(key: PreferenceKey<T>, transform: (T) -> T)

    /** Removes everything whose name [keep] refuses. */
    suspend fun clear(keep: (String) -> Boolean = { false })
}

suspend fun <T : Any> PreferenceStore.get(key: PreferenceKey<T>): T = observe(key).first()

class DataStorePreferenceStore(private val dataStore: DataStore<Preferences>) : PreferenceStore {
    override fun <T : Any> observe(key: PreferenceKey<T>): Flow<T> = dataStore.data
        .catch { error ->
            if (error !is IOException) throw error
            // A setting that cannot be read is not worth a crash: use the default.
            StackLog.tag("Preferences").e(error) { "Preferences could not be read" }
            emit(emptyPreferences())
        }.map { it[key.storageKey] ?: key.default }
        .distinctUntilChanged()

    override suspend fun <T : Any> set(key: PreferenceKey<T>, value: T) {
        dataStore.edit { it[key.storageKey] = value }
    }

    override suspend fun remove(key: PreferenceKey<*>) {
        dataStore.edit { it.remove(key.storageKey) }
    }

    override suspend fun <T : Any> update(key: PreferenceKey<T>, transform: (T) -> T) {
        dataStore.edit { it[key.storageKey] = transform(it[key.storageKey] ?: key.default) }
    }

    override suspend fun clear(keep: (String) -> Boolean) {
        dataStore.edit { preferences ->
            preferences
                .asMap()
                .keys
                .filterNot { keep(it.name) }
                .forEach { preferences.remove(it) }
        }
    }
}

/** One instance per file and process: DataStore refuses a second one. */
fun createPreferencesDataStore(scope: CoroutineScope, path: () -> String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = { path().toPath() },
    )
