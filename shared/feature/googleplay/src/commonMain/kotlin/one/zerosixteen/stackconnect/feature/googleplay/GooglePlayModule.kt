package one.zerosixteen.stackconnect.feature.googleplay

import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/** The apps of Google Play and the people of their developer account. */
val googlePlayModule: Module = module {
    single { GooglePlayEntry() } bind FeatureEntry::class
}
