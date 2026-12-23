package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.preferences.PreferenceKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

// A setting never changed must stay absent, so the new device keeps its own default.

internal suspend fun PreferenceStore.stored(key: PreferenceKey<Boolean>): Boolean? {
    val value = get(PreferenceKey.boolean(key.name, default = true))
    return value.takeIf { it == get(PreferenceKey.boolean(key.name, default = false)) }
}

@JvmName("storedInt")
internal suspend fun PreferenceStore.stored(key: PreferenceKey<Int>): Int? =
    get(PreferenceKey.int(key.name, default = Int.MIN_VALUE)).takeIf { it != Int.MIN_VALUE }

/** `null` when the user never touched one. */
internal suspend fun PreferenceStore.storedAlertCategories(): Map<String, Boolean>? = PushAlertCategory.entries
    .mapNotNull { category ->
        stored(PreferenceKeys.pushAlertCategory(category.raw, category.isOnByDefault))?.let { category.raw to it }
    }.toMap()
    .ifEmpty { null }
