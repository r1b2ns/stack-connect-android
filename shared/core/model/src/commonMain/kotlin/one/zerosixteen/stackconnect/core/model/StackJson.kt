package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/** The one JSON configuration for stored payloads: tolerant of fields added or removed by another version. */
@OptIn(ExperimentalSerializationApi::class)
val StackJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}
