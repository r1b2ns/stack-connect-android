package one.zerosixteen.stackconnect.feature.googleplay

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayTracksRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.googleplay.app.App
import one.zerosixteen.stackconnect.feature.googleplay.list.AppListPanes
import one.zerosixteen.stackconnect.feature.googleplay.sections.AppInfo
import one.zerosixteen.stackconnect.feature.googleplay.sections.StoreListing
import one.zerosixteen.stackconnect.feature.googleplay.sections.StoreListingsPanes
import one.zerosixteen.stackconnect.feature.googleplay.tracks.Release
import one.zerosixteen.stackconnect.feature.googleplay.tracks.Tracks
import one.zerosixteen.stackconnect.feature.googleplay.users.User

/** The apps of Google Play and the people of their developer account. */
internal class GooglePlayEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<GooglePlayAppsRoute> { AppListPanes(it.toRoute<GooglePlayAppsRoute>().accountId, navigator) }
        composable<GooglePlayAppRoute> { entry ->
            entry.toRoute<GooglePlayAppRoute>().let { App(it.accountId, it.packageName, navigator, navigator::back) }
        }
        composable<GooglePlayTracksRoute> { Tracks(it.toRoute(), navigator) }
        composable<GooglePlayReleaseRoute> { Release(it.toRoute(), navigator) }
        composable<AppInfoRoute> { entry -> entry.toRoute<AppInfoRoute>().let { AppInfo(it.accountId, it.packageName, navigator) } }
        composable<StoreListingsRoute> { entry ->
            entry.toRoute<StoreListingsRoute>().let { StoreListingsPanes(it.accountId, it.packageName, navigator) }
        }
        composable<StoreListingRoute> { StoreListing(it.toRoute(), navigator) }
        composable<PlayUserRoute> { entry -> entry.toRoute<PlayUserRoute>().let { User(it.accountId, it.email, navigator::back) } }
    }
}
