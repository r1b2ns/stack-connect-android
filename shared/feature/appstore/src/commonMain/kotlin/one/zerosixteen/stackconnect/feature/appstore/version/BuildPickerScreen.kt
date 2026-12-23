package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_build_not_ready
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_runs_load_more
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.no_builds
import one.zerosixteen.stackconnect.core.resources.no_builds_are_available
import one.zerosixteen.stackconnect.core.resources.no_builds_are_available_to_add
import one.zerosixteen.stackconnect.core.resources.search_builds
import one.zerosixteen.stackconnect.core.resources.see_more
import one.zerosixteen.stackconnect.core.resources.select_build
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.FilterField
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import one.zerosixteen.stackconnect.feature.appstore.common.StatusLabelView
import one.zerosixteen.stackconnect.feature.appstore.common.asDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

/** @param onPicked gets whether the build is another one than [currentId]. */
@Composable
internal fun BuildPicker(
    accountId: String,
    version: AppStoreVersionModel,
    currentId: String?,
    onPicked: (Boolean) -> Unit,
    onClose: () -> Unit,
) = ScreenScope {
    val viewModel = koinViewModel<BuildPickerViewModel> { parametersOf(accountId, version) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    var showsAll by rememberSaveable { mutableStateOf(false) }
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.pickedId) { if (state.pickedId != null) onPicked(true) }
    val onPick = { build: BuildModel, from: AnalyticsScreen -> if (build.id == currentId) onPicked(false) else viewModel.pick(build, from) }
    FeatureScreen(viewModel, snackbar) {
        BuildPickerDialog(
            state,
            currentId,
            isWriting,
            snackbar,
            onPick = { onPick(it, AnalyticsScreen.BUILD_PICKER) },
            onSeeMore = {
                viewModel.tap(AnalyticsButton.SEE_MORE)
                showsAll = true
            },
            onRetry = viewModel::load,
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose()
            },
        )
        if (showsAll) {
            AvailableBuilds(accountId, version, currentId, isWriting, { onPick(it, AnalyticsScreen.AVAILABLE_BUILDS) }) { showsAll = false }
        }
    }
}

@Composable
private fun AvailableBuilds(
    accountId: String,
    version: AppStoreVersionModel,
    currentId: String?,
    isWriting: Boolean,
    onPick: (BuildModel) -> Unit,
    onBack: () -> Unit,
) = ScreenScope {
    val platform = version.platform ?: AppPlatform.IOS
    val viewModel = koinViewModel<AvailableBuildsViewModel> { parametersOf(accountId, version.appId, platform) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrackedScreen(viewModel.screen) {
        AvailableBuildsDialog(
            Platforms.name(platform.raw).asString(),
            state.copy(builds = state.builds.filter { it.id != currentId }),
            isWriting,
            onPick,
            viewModel::loadMore,
            viewModel::refresh,
            onBack,
        )
    }
}

@Composable
internal fun BuildPickerDialog(
    state: BuildPickerState,
    currentId: String?,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onPick: (BuildModel) -> Unit,
    onSeeMore: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.select_build),
    onClose,
    confirmText = null,
    onConfirm = {},
    hasChanges = false,
    snackbar = snackbar,
) { padding ->
    when {
        state.isLoading -> {
            StackLoading(Modifier.padding(padding))
        }

        state.error != null -> {
            StackErrorState(state.error.asString(), Modifier.padding(padding), onRetry)
        }

        state.builds.isEmpty() -> {
            StackEmptyState(
                stringResource(Res.string.no_builds),
                Modifier.padding(padding),
                stringResource(Res.string.no_builds_are_available),
                StackIcons.BuildFilled,
            )
        }

        else -> {
            val query = rememberTextFieldState()
            val text = query.text.trim().toString()
            val found = StackSearch.filter(state.builds, text) { listOf(it.displayVersion) }
            TrackSearch(text, found.size)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                buildSearch(query, isWriting, found.isEmpty(), text)
                items(if (text.isEmpty()) found.take(SHOWN) else found, key = { it.id }) { build ->
                    BuildItem(build, build.id == currentId, !isWriting) { onPick(build) }
                }
                if (text.isEmpty() && found.size > SHOWN) {
                    item(key = "more") {
                        StackButton(
                            stringResource(Res.string.see_more),
                            onSeeMore,
                            Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                            ButtonEmphasis.TEXT,
                            enabled = !isWriting,
                        )
                    }
                }
                item(key = "note") { StackSectionFooter(stringResource(Res.string.android_build_not_ready)) }
            }
        }
    }
}

@Composable
internal fun AvailableBuildsDialog(
    title: String,
    state: AvailableBuildsState,
    isWriting: Boolean,
    onPick: (BuildModel) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) = StackFormDialog(title, onBack, confirmText = null, onConfirm = {}, hasChanges = false, isNested = true) { padding ->
    when {
        state.isLoading -> {
            StackLoading(Modifier.padding(padding))
        }

        state.builds.isEmpty() && state.error != null -> {
            StackErrorState(state.error.asString(), Modifier.padding(padding), onRefresh)
        }

        state.builds.isEmpty() -> {
            StackEmptyState(
                stringResource(Res.string.no_builds),
                Modifier.padding(padding),
                stringResource(Res.string.no_builds_are_available_to_add),
                StackIcons.BuildFilled,
            )
        }

        else -> {
            StackPullToRefresh(state.isRefreshing, onRefresh) {
                val query = rememberTextFieldState()
                val text = query.text.trim().toString()
                val found = StackSearch.filter(state.builds, text) { listOf(it.displayVersion) }
                TrackSearch(text, found.size)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                    buildSearch(query, isWriting, found.isEmpty(), text)
                    items(found, key = { it.id }) { build -> BuildItem(build, isCurrent = false, isEnabled = !isWriting) { onPick(build) } }
                    item(key = "end") { MoreBuilds(state, isSearching = text.isNotEmpty(), onLoadMore) }
                }
            }
        }
    }
}

/** The end of the list asks for the next page. While searching the user does: nothing found is no reason to read all. */
@Composable
private fun MoreBuilds(state: AvailableBuildsState, isSearching: Boolean, onLoadMore: () -> Unit) {
    when {
        state.error != null -> {
            StackInlineError(state.error.asString(), Modifier.padding(Spacing.l), onRetry = onLoadMore)
        }

        !state.hasMore -> {}

        state.isLoadingMore || !isSearching -> {
            LaunchedEffect(state.builds.size) { onLoadMore() }
            Box(Modifier.fillMaxWidth().padding(Spacing.l), contentAlignment = Alignment.Center) {
                StackProgress(stringResource(Res.string.loading))
            }
        }

        else -> {
            StackButton(
                stringResource(Res.string.code_runs_load_more),
                onLoadMore,
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                ButtonEmphasis.TEXT,
            )
        }
    }
}

private fun LazyListScope.buildSearch(query: TextFieldState, isWriting: Boolean, isNothingFound: Boolean, text: String) {
    item(key = "search") {
        FilterField(query, stringResource(Res.string.search_builds), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
        if (isWriting) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (isNothingFound) StackNoResults(text)
    }
}

@Composable
private fun BuildItem(build: BuildModel, isCurrent: Boolean, isEnabled: Boolean, onPick: () -> Unit) {
    val label = build.label
    // Apple refuses a build it did not finish processing.
    val isReady = build.processingState == null || build.processingState == "VALID"
    StackRow(
        action = RowAction.Click(isCurrent, onPick),
        enabled = isEnabled && isReady && !build.isExpired,
        trailing = { StatusLabelView(label) },
        supporting = build.uploadedDate?.let { { Text(it.asDateTime()) } },
    ) { Text(build.displayVersion) }
}

private const val SHOWN = 5

private val previewBuilds = (6 downTo 1).map {
    BuildModel(
        "$it",
        "34$it",
        "4.3.0",
        processingState = if (it == 6) "PROCESSING" else "VALID",
        uploadedDate = Instant.parse("2026-01-0${it}T09:00:00Z"),
    )
}

@StackScreenPreview
@Composable
private fun BuildPickerPreview() = PreviewTheme {
    BuildPickerDialog(BuildPickerState(isLoading = false, builds = previewBuilds), "5", false, rememberStackSnackbarState(), {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun NoBuildsPreview() = PreviewTheme {
    BuildPickerDialog(BuildPickerState(isLoading = false), null, false, rememberStackSnackbarState(), {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun AvailableBuildsPreview() = PreviewTheme {
    AvailableBuildsDialog("iOS", AvailableBuildsState(previewBuilds, isLoading = false, hasMore = true), false, {}, {}, {}, {})
}
