package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.navigation.AppStoreUsersRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BetaGroup
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildsPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestInformationEditor
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.Testers
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersPanes

/** The screens of the team of an App Store Connect account. */
internal class AppStoreTeamEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AppStoreUsersRoute> { UsersPanes(it.toRoute<AppStoreUsersRoute>().accountId, navigator) }
        composable<UserRoute> { entry -> entry.toRoute<UserRoute>().let { UserDetail(it.accountId, it.userId, navigator::back) } }
        composable<TestFlightRoute> { entry ->
            entry.toRoute<TestFlightRoute>().let { TestFlightPanes(it.accountId, it.appId, navigator) }
        }
        composable<BetaGroupRoute> { entry ->
            entry.toRoute<BetaGroupRoute>().let { BetaGroup(it.accountId, it.appId, it.groupId, navigator, navigator::back) }
        }
        composable<TestersRoute> { entry ->
            entry.toRoute<TestersRoute>().let { Testers(it.accountId, it.appId, it.groupId, navigator::back) }
        }
        composable<TestInformationRoute> { entry ->
            entry.toRoute<TestInformationRoute>().let { TestInformationEditor(it.accountId, it.appId, navigator::back) }
        }
        composable<BuildsRoute> { entry ->
            entry.toRoute<BuildsRoute>().let { route ->
                BuildsPanes(route.accountId, route.appId, route.platform?.let(AppPlatform::fromRaw), navigator)
            }
        }
        composable<BuildRoute> { entry ->
            entry.toRoute<BuildRoute>().let { BuildDetail(it.accountId, it.appId, it.buildId, navigator::back) }
        }
        composable<FeedbackRoute> { entry ->
            entry.toRoute<FeedbackRoute>().let { FeedbackPanes(FeedbackSource(it.accountId, it.appId, kindOf(it.areCrashes)), navigator) }
        }
        composable<FeedbackDetailRoute> { entry ->
            entry.toRoute<FeedbackDetailRoute>().let {
                FeedbackDetail(FeedbackSource(it.accountId, it.appId, kindOf(it.areCrashes)), it.feedbackId, navigator::back)
            }
        }
    }

    private fun kindOf(areCrashes: Boolean) = if (areCrashes) BetaFeedbackKind.CRASH else BetaFeedbackKind.SCREENSHOT
}
