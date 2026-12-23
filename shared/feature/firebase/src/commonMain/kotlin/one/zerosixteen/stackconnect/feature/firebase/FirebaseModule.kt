package one.zerosixteen.stackconnect.feature.firebase

import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/** Firebase projects: their apps, Remote Config, messages and Analytics. */
val firebaseModule: Module = module {
    single { FirebaseEntry() } bind FeatureEntry::class
}
