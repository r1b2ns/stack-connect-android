package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.appstore.ScreenshotsRoute
import one.zerosixteen.stackconnect.feature.appstore.common.ProblemDialog
import one.zerosixteen.stackconnect.feature.appstore.common.ShowNotices
import one.zerosixteen.stackconnect.feature.appstore.common.rememberFileSaver
import one.zerosixteen.stackconnect.feature.appstore.common.rememberFileSharing
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Where the user is in the screenshots. Each place is a screen of its own, over the one before. */
private sealed interface Place {
    data class Sizes(val device: ScreenshotDevice) : Place

    data class Grid(val setId: String) : Place

    data class Page(val setId: String, val index: Int) : Place
}

/** The places the user went through, in a form that survives a rotation and the end of the process. */
private val placesSaver = listSaver<SnapshotStateList<Place>, String>(
    save = { places ->
        places.map {
            when (it) {
                is Place.Sizes -> "sizes ${it.device.name}"
                is Place.Grid -> "grid ${it.setId}"
                is Place.Page -> "page ${it.index} ${it.setId}"
            }
        }
    },
    restore = { saved ->
        saved
            .map {
                val parts = it.split(' ', limit = 3)
                when (parts[0]) {
                    "sizes" -> Place.Sizes(ScreenshotDevice.valueOf(parts[1]))
                    "grid" -> Place.Grid(parts[1])
                    else -> Place.Page(parts[2], parts[1].toInt())
                }
            }.toMutableStateList()
    },
)

@Composable
internal fun Screenshots(route: ScreenshotsRoute, navigator: Navigator) {
    val viewModel = koinViewModel<ScreenshotsViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isDeleting by viewModel.isWriting.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val places = rememberSaveable(saver = placesSaver) { mutableStateListOf() }

    fun back() {
        val _ = places.removeLastOrNull()
    }
    StackBackHandler(places.isNotEmpty(), ::back)
    ShowNotices(viewModel.notices, snackbar)
    problem?.let { ProblemDialog(it, viewModel::closeProblem, viewModel::tap) }

    when (val place = places.lastOrNull()) {
        null -> TrackedScreen(AnalyticsScreen.SCREENSHOT_PREVIEW) {
            val share = rememberFileSharing(ZIP)
            val save = rememberFileSaver(ZIP, viewModel::onSaved)
            DevicesScreen(
                state,
                isDeleting,
                snackbar,
                DevicesActions(
                    onBack = navigator::back,
                    onRefresh = viewModel::load,
                    onOpen = { device ->
                        viewModel.tap(AnalyticsButton.DEVICE)
                        // One size needs no list of sizes.
                        places += device.sets.singleOrNull()?.let { Place.Grid(it.id) } ?: Place.Sizes(device.device)
                    },
                    onDownload = viewModel::download,
                    onShare = share,
                    onSave = save,
                    onDeleteAll = viewModel::deleteAll,
                    onCancelDelete = { viewModel.tap(AnalyticsButton.CANCEL) },
                ),
            )
        }

        is Place.Sizes -> TrackedScreen(AnalyticsScreen.SCREENSHOT_RESOLUTION) {
            val device = state.devices.firstOrNull { it.device == place.device } ?: DeviceScreenshots(place.device, emptyList())
            SizesScreen(
                device,
                snackbar,
                ::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.SCREENSHOT_SET, AnalyticsScreen.SCREENSHOT_RESOLUTION)
                    places += Place.Grid(it)
                },
            )
        }

        is Place.Grid -> TrackedScreen(AnalyticsScreen.SCREENSHOT_GRID) {
            val set = state.set(place.setId)
            // Nothing is left of this size.
            LaunchedEffect(set?.screenshots?.size, state.isLoading) { if (!state.isLoading && set?.screenshots.isNullOrEmpty()) back() }
            GridScreen(
                set,
                state.canDelete,
                isDeleting,
                snackbar,
                onBack = ::back,
                onTap = { viewModel.tap(it, AnalyticsScreen.SCREENSHOT_GRID) },
                onOpen = { places += Place.Page(place.setId, it) },
                onDelete = { viewModel.delete(it, AnalyticsScreen.SCREENSHOT_GRID) },
            )
        }

        is Place.Page -> TrackedScreen(AnalyticsScreen.SCREENSHOT_PAGE) {
            val shots = state.set(place.setId)?.screenshots.orEmpty()
            LaunchedEffect(shots.isEmpty(), state.isLoading) { if (!state.isLoading && shots.isEmpty()) back() }
            PagerScreen(
                shots,
                place.index,
                state.canDelete,
                isDeleting,
                snackbar,
                onBack = ::back,
                onTap = { viewModel.tap(it, AnalyticsScreen.SCREENSHOT_PAGE) },
                onDelete = { viewModel.delete(listOf(it), AnalyticsScreen.SCREENSHOT_PAGE) },
            )
        }
    }
}

private const val ZIP = "application/zip"
