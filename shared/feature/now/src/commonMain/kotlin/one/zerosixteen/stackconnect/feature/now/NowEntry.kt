package one.zerosixteen.stackconnect.feature.now

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.feature.now.board.NowRoot
import one.zerosixteen.stackconnect.feature.now.edit.EditNow
import one.zerosixteen.stackconnect.feature.now.gallery.NowGallery
import one.zerosixteen.stackconnect.feature.now.home.AllApps
import one.zerosixteen.stackconnect.feature.now.home.CustomizeWidgets
import one.zerosixteen.stackconnect.feature.now.list.ListSubject
import one.zerosixteen.stackconnect.feature.now.list.WidgetList

/** The Now tab: the board, its widgets and "All apps and accounts". */
internal class NowEntry : FeatureEntry {
    override val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> =
        mapOf(TopLevelDestination.NOW to { navigator -> NowRoot(navigator) })

    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<NowWidgetListRoute> { WidgetList(ListSubject.Widget(it.toRoute<NowWidgetListRoute>().kind), navigator) }
        composable<RecentRunsRoute> { WidgetList(ListSubject.RecentRuns, navigator) }
        composable<EditNowRoute> { EditNow(it.toRoute<EditNowRoute>().source, navigator) }
        composable<NowGalleryRoute> { NowGallery(it.toRoute<NowGalleryRoute>().source, navigator) }
        composable<AllAppsRoute> { AllApps(navigator) }
        composable<CustomizeWidgetsRoute> { CustomizeWidgets(navigator) }
    }
}
