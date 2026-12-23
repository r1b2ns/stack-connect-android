package one.zerosixteen.stackconnect.feature.firebase

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RemoteConfigRoute
import one.zerosixteen.stackconnect.feature.firebase.apps.AppDetail
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListPanes
import one.zerosixteen.stackconnect.feature.firebase.apps.NewApp
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionList
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterDetail
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterListPanes
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetail
import one.zerosixteen.stackconnect.feature.firebase.projects.ProjectListPanes

/** The screens of Firebase. */
internal class FirebaseEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<FirebaseProjectsRoute> { ProjectListPanes(it.toRoute<FirebaseProjectsRoute>().accountId, navigator) }
        composable<FirebaseProjectRoute> { entry ->
            entry.toRoute<FirebaseProjectRoute>().let { ProjectDetail(it.accountId, it.projectId, navigator, navigator::back) }
        }
        composable<FirebaseAppsRoute> { entry ->
            entry.toRoute<FirebaseAppsRoute>().let { AppListPanes(it.accountId, it.projectId, navigator) }
        }
        composable<FirebaseAppRoute> { entry ->
            entry.toRoute<FirebaseAppRoute>().let { AppDetail(it.accountId, it.projectId, it.appId, navigator, navigator::back) }
        }
        composable<NewFirebaseAppRoute> { entry ->
            entry.toRoute<NewFirebaseAppRoute>().let { NewApp(it.accountId, it.projectId, navigator::back) }
        }
        remoteConfig(navigator)
    }
}

private fun NavGraphBuilder.remoteConfig(navigator: Navigator) {
    composable<RemoteConfigRoute> { entry ->
        entry.toRoute<RemoteConfigRoute>().let { ParameterListPanes(it.accountId, it.projectId, navigator) }
    }
    composable<RemoteConfigParameterRoute> { entry ->
        entry.toRoute<RemoteConfigParameterRoute>().let {
            ParameterDetail(it.accountId, it.projectId, it.name, navigator, navigator::back)
        }
    }
    composable<RemoteConfigConditionsRoute> { entry ->
        entry.toRoute<RemoteConfigConditionsRoute>().let { ConditionList(it.accountId, it.projectId, navigator) }
    }
}
