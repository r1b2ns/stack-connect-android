package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreUsersRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersPanes

/** The screens of the team of an App Store Connect account. */
internal class AppStoreTeamEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AppStoreUsersRoute> { UsersPanes(it.toRoute<AppStoreUsersRoute>().accountId, navigator) }
        composable<UserRoute> { entry -> entry.toRoute<UserRoute>().let { UserDetail(it.accountId, it.userId, navigator::back) } }
    }
}
