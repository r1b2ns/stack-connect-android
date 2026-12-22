package one.zerosixteen.stackconnect.core.preferences

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** A stored setting: its name (the same as on iOS), its type and what it reads as while nothing is stored. */
class PreferenceKey<T : Any> private constructor(internal val storageKey: Preferences.Key<T>, val default: T) {
    val name: String get() = storageKey.name

    override fun equals(other: Any?): Boolean = other is PreferenceKey<*> && other.storageKey == storageKey

    override fun hashCode(): Int = storageKey.hashCode()

    override fun toString(): String = name

    companion object {
        fun boolean(name: String, default: Boolean = false) = PreferenceKey(booleanPreferencesKey(name), default)

        fun int(name: String, default: Int = 0) = PreferenceKey(intPreferencesKey(name), default)

        fun long(name: String, default: Long = 0) = PreferenceKey(longPreferencesKey(name), default)

        fun double(name: String, default: Double = 0.0) = PreferenceKey(doublePreferencesKey(name), default)

        fun string(name: String, default: String = "") = PreferenceKey(stringPreferencesKey(name), default)

        fun stringSet(name: String, default: Set<String> = emptySet()) = PreferenceKey(stringSetPreferencesKey(name), default)
    }
}
