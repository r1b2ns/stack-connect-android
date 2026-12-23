package one.zerosixteen.stackconnect.android

import one.zerosixteen.stackconnect.core.database.DATABASE_FILE_NAME
import one.zerosixteen.stackconnect.core.flags.FeatureFlag

/** Where this run of the app keeps its data. The fake data mode has a session of its own, apart from the user's. */
data class AppSession(
    val databaseName: String = DATABASE_FILE_NAME,
    val preferencesName: String = "preferences.preferences_pb",
    val filesFolder: String = "",
    val keepsSecrets: Boolean = true,
    val usesFirebase: Boolean = true,
    val flagDefaults: Map<FeatureFlag, Boolean> = emptyMap(),
)
