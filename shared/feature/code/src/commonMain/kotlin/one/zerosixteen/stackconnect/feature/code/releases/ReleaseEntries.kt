package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.navigation.CommitsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NewReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.ReleaseRoute
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.feature.code.TagsRoute
import one.zerosixteen.stackconnect.feature.code.codeRef
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.rememberTextSharer
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.files.ProvideRepositoryImages
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.review.notes
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The releases, beside the one that is open when the window is wide. */
@Composable
internal fun ReleasePanes(target: RepositoryRef, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Releases(target, navigator, { onOpen(it.id) }, selected) },
            detail = { id, onBack ->
                key(id) {
                    // GitLab has no ids: the tag stands for it.
                    val isTag = target.host != CodeHostKind.GITHUB
                    ScreenScope { Release(target, id.takeIf { isTag }, id.takeUnless { isTag }, navigator, onBack) }
                }
            },
        )
    } else {
        Releases(target, navigator, onOpen = { navigator.open(target.route(it)) })
    }
}

/** A draft of GitHub is only found by its id. */
internal fun RepositoryRef.route(release: CodeRelease) =
    ReleaseRoute(accountId, id, release.tagName, release.id.takeIf { host == CodeHostKind.GITHUB })

@Composable
private fun Releases(target: RepositoryRef, navigator: Navigator, onOpen: (CodeRelease) -> Unit, selected: String? = null) {
    val viewModel = koinViewModel<ReleasesViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        ReleasesScreen(
            state,
            ReleasesActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.CODE_RELEASE)
                    onOpen(it)
                },
                onNew = {
                    viewModel.tap(AnalyticsButton.CODE_NEW_RELEASE)
                    navigator.open(NewReleaseRoute(target.accountId, target.id))
                },
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                    browser.openUri(it)
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onMore = viewModel::loadMore,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selected,
        )
    }
}

/** @param onBack `null` in a pane beside the list. */
@Composable
internal fun Release(target: RepositoryRef, tag: String?, releaseId: String?, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<ReleaseViewModel> { parametersOf(target, tag.orEmpty(), releaseId.orEmpty()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val share = rememberTextSharer()
    val reference = codeRef(state.release.value?.tagName ?: tag.orEmpty(), isTag = true)
    CodeScreen(viewModel, snackbar, navigator) {
        ProvideRepositoryImages(target, reference) {
            ReleaseScreen(
                state,
                ReleaseActions(
                    onBack = onBack,
                    onToggleNotes = { viewModel.tap(AnalyticsButton.RELEASE_NOTES_TOGGLE) },
                    onOpenFile = {
                        viewModel.tap(AnalyticsButton.RELEASE_ASSET)
                        browser.openUri(it)
                    },
                    onOpenTag = {
                        viewModel.tap(AnalyticsButton.CODE_RELEASE_TAG)
                        navigator.open(CommitsRoute(target.accountId, target.id, it, refIsTag = true))
                    },
                    onShare = { share(it, it) },
                    onOpenOnHost = {
                        viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                        browser.openUri(it)
                    },
                    onRefresh = viewModel::refresh,
                    onRetry = viewModel::retry,
                    onUpdateToken = { navigator.updateToken(target.accountId) },
                ),
                snackbar,
            )
        }
    }
}

@Composable
internal fun NewRelease(target: RepositoryRef, tag: String?, navigator: Navigator) {
    val viewModel = koinViewModel<NewReleaseViewModel> { parametersOf(target, tag.orEmpty()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.name, viewModel.message, viewModel.title, viewModel.notes)
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    LaunchedEffect(state.step) { viewModel.stepShown(state.step) }
    CodeScreen(viewModel, snackbar, navigator) {
        if (CodeHostCapability.RELEASES !in target.host.capabilities) {
            NoReleasesScreen(navigator::back) {
                viewModel.tap(AnalyticsButton.CREATE_ANNOTATED_TAG)
                navigator.back()
                navigator.open(TagsRoute(target.accountId, target.id, createsTag = true))
            }
            return@CodeScreen
        }
        NewReleaseScreen(
            state,
            NewReleaseFields(viewModel.name, viewModel.message, viewModel.title, viewModel.notes),
            viewModel.hasChanges,
            NewReleaseActions(
                onClose = navigator::back,
                onBack = viewModel::back,
                onNext = viewModel::next,
                onMode = viewModel::setMode,
                onSuggest = viewModel::suggest,
                onBranch = viewModel::setBranch,
                onTag = viewModel::setTag,
                onPrevious = viewModel::setPrevious,
                onGenerate = viewModel::generate,
                extras = ReleaseExtrasActions(
                    onDraft = viewModel::setDraft,
                    onPrerelease = viewModel::setPrerelease,
                    onLatest = viewModel::setLatest,
                    onAttach = {
                        viewModel.tap(AnalyticsButton.ATTACH_RELEASE_BINARIES)
                        browser.openUri(it)
                    },
                    onScheduled = viewModel::setScheduled,
                    onDate = viewModel::setDate,
                    onMilestone = viewModel::toggleMilestone,
                    onAddLink = viewModel::addLink,
                    onRemoveLink = viewModel::removeLink,
                ),
                onReload = viewModel::load,
                onUpdateToken = {
                    viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
                    navigator.updateToken(target.accountId)
                },
                onOpen = {
                    viewModel.tap(AnalyticsButton.OPEN_CREATED_RELEASE)
                    navigator.back()
                    navigator.open(target.route(it))
                },
            ),
            snackbar,
        )
    }
}
