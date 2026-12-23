package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore

/** What the user wants to be alerted about, as the push service last had it. */
class AlertPreferences(private val store: PreferenceStore) {
    val current: Flow<Map<PushAlertCategory, Boolean>> = combine(
        PushAlertCategory.entries.map { store.observe(key(it)) },
    ) { values -> PushAlertCategory.entries.zip(values.toList()).toMap() }

    suspend fun read(): Map<PushAlertCategory, Boolean> = current.first()

    suspend fun isOn(category: PushAlertCategory): Boolean = store.observe(key(category)).first()

    suspend fun save(values: Map<PushAlertCategory, Boolean>) = values.forEach { (category, isOn) -> store.set(key(category), isOn) }

    private fun key(category: PushAlertCategory) = PreferenceKeys.pushAlertCategory(category.raw, category.isOnByDefault)
}
