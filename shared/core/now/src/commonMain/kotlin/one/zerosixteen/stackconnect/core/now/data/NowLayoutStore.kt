package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.now.HomeWidgets
import one.zerosixteen.stackconnect.core.now.NowLayouts
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore

/** The widgets of the board. Each change is written at once, over what is stored and one at a time. */
class NowLayoutStore(private val preferences: PreferenceStore) {
    val layout: Flow<NowWidgetLayout> = preferences.observe(PreferenceKeys.nowWidgetLayout).map(::decode)

    suspend fun update(change: (NowWidgetLayout) -> NowWidgetLayout) = preferences.update(PreferenceKeys.nowWidgetLayout) { stored ->
        val current = decode(stored)
        val changed = NowLayouts.sanitized(change(current))
        if (changed == current) stored else StackJson.encodeToString(NowWidgetLayout.serializer(), changed)
    }

    private fun decode(stored: String): NowWidgetLayout {
        val widgets = (parsed(stored) as? JsonObject)?.get("widgets") as? JsonArray ?: return NowLayouts.default
        return NowLayouts.sanitized(NowWidgetLayout(NowLayouts.VERSION, widgets.decodeEach(NowWidgetConfiguration.serializer())))
    }
}

/** The widgets of "All apps and accounts". A new installation has none. */
class HomeWidgetStore(private val preferences: PreferenceStore) {
    val widgets: Flow<List<HomeWidgetConfiguration>> = preferences.observe(PreferenceKeys.homeWidgetConfigurations).map(::decode)

    suspend fun update(change: (List<HomeWidgetConfiguration>) -> List<HomeWidgetConfiguration>) =
        preferences.update(PreferenceKeys.homeWidgetConfigurations) { stored ->
            val current = decode(stored)
            val changed = HomeWidgets.sanitized(change(current))
            if (changed == current) stored else StackJson.encodeToString(serializer, changed)
        }

    private fun decode(stored: String): List<HomeWidgetConfiguration> =
        HomeWidgets.sanitized((parsed(stored) as? JsonArray).orEmpty().decodeEach(HomeWidgetConfiguration.serializer()))

    private companion object {
        val serializer = kotlinx.serialization.builtins.ListSerializer(HomeWidgetConfiguration.serializer())
    }
}

private fun parsed(stored: String) = try {
    if (stored.isEmpty()) null else StackJson.parseToJsonElement(stored)
} catch (_: SerializationException) {
    null
}

/** Without the entries of a newer version that this one cannot read. */
private fun <T> List<kotlinx.serialization.json.JsonElement>.decodeEach(serializer: kotlinx.serialization.KSerializer<T>): List<T> =
    mapNotNull { entry ->
        try {
            StackJson.decodeFromJsonElement(serializer, entry)
        } catch (_: SerializationException) {
            null
        }
    }
