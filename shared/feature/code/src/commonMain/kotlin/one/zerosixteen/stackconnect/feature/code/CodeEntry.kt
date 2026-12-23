package one.zerosixteen.stackconnect.feature.code

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RepositoriesRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHome
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositories
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositories
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListPanes

/** The screens of the code hosts. */
internal class CodeEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<RepositoriesRoute> { RepositoryListPanes(it.toRoute<RepositoriesRoute>().accountId, navigator) }
        composable<HiddenRepositoriesRoute> { HiddenRepositories(it.toRoute<HiddenRepositoriesRoute>().accountId, navigator) }
        composable<NotImportedRepositoriesRoute> {
            NotImportedRepositories(it.toRoute<NotImportedRepositoriesRoute>().accountId, navigator)
        }
        composable<RepositoryRoute> { entry ->
            entry.toRoute<RepositoryRoute>().let {
                RepositoryHome(
                    RepositoryRef(it.accountId, it.repositoryId),
                    navigator,
                    navigator::back,
                )
            }
        }
    }
}
