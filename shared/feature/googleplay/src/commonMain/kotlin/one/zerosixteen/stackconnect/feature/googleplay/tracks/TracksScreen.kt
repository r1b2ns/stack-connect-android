package one.zerosixteen.stackconnect.feature.googleplay.tracks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackSupportingPane
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayTracksRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.new_release_on
import one.zerosixteen.stackconnect.core.resources.no_releases
import one.zerosixteen.stackconnect.core.resources.no_tracks
import one.zerosixteen.stackconnect.core.resources.open_release
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.syncing_tracks
import one.zerosixteen.stackconnect.core.resources.this_app_has_no_release_track_yet
import one.zerosixteen.stackconnect.core.resources.tracks_releases
import one.zerosixteen.stackconnect.core.resources.update_rollout
import one.zerosixteen.stackconnect.feature.googleplay.common.MenuRow
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.common.RolloutProgress
import one.zerosixteen.stackconnect.feature.googleplay.common.button
import one.zerosixteen.stackconnect.feature.googleplay.common.icon
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.sections.SectionContent
import one.zerosixteen.stackconnect.feature.googleplay.sections.SectionState
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWrites
import one.zerosixteen.stackconnect.feature.googleplay.writes.RolloutForm
import one.zerosixteen.stackconnect.feature.googleplay.writes.RolloutPercentage
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteRequest
import one.zerosixteen.stackconnect.feature.googleplay.writes.previewRollout
import one.zerosixteen.stackconnect.feature.googleplay.writes.rememberReleaseWriteHost
import one.zerosixteen.stackconnect.feature.googleplay.writes.request
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Tracks(route: GooglePlayTracksRoute, navigator: Navigator) {
    val viewModel = koinViewModel<TracksViewModel> { parametersOf(route.accountId, route.packageName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val writes = rememberReleaseWriteHost()
    val actions = TracksActions(
        onBack = navigator::back,
        onRefresh = viewModel::refresh,
        onOpen = { row ->
            viewModel.tap(AnalyticsButton.RELEASE)
            navigator.open(GooglePlayReleaseRoute.of(route.accountId, route.packageName, row.track, row.release.versionCodes))
        },
        onAdd = { track ->
            viewModel.tap(AnalyticsButton.NEW_RELEASE)
            writes.open(WriteRequest.NewRelease(track))
        },
        onAction = { row, action ->
            viewModel.tap(action.button)
            writes.open(action.request(row.track, row.release))
        },
        onSetRollout = { row, percent -> writes.open(WriteRequest.SetRollout(row.track, row.release.versionCodes, percent)) },
        onTap = viewModel::tap,
    )
    FeatureScreen(viewModel, snackbar) {
        if (currentWidthClass() >= WidthClass.EXPANDED) {
            TracksBoard(state, snackbar, actions)
        } else {
            TracksScreen(state, snackbar, actions)
        }
        ReleaseWrites(route.accountId, route.packageName, writes, viewModel::announce)
    }
}

internal class TracksActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (ReleaseRow) -> Unit = {},
    val onAdd: (track: String) -> Unit = {},
    val onAction: (ReleaseRow, GooglePlayReleaseAction) -> Unit = { _, _ -> },
    val onSetRollout: (ReleaseRow, percent: Int) -> Unit = { _, _ -> },
    val onTap: (AnalyticsButton) -> Unit = {},
)

@Composable
private fun TracksScaffold(
    state: SectionState<List<TrackBlock>>,
    snackbar: StackSnackbarState,
    actions: TracksActions,
    fillsWidth: Boolean = false,
    content: @Composable (List<TrackBlock>, PaddingValues, header: LazyListScope.() -> Unit) -> Unit,
) = StackScaffold(
    fillsWidth = fillsWidth,
    topBar = { behavior ->
        StackTopAppBar(
            stringResource(Res.string.tracks_releases),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = behavior,
        )
    },
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_tracks).takeIf { state.isSyncing && state.content != null },
) { padding ->
    SectionContent(state, padding, actions.onRefresh, actions.onTap) { blocks, header ->
        if (blocks.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_tracks),
                Modifier.padding(padding),
                stringResource(Res.string.this_app_has_no_release_track_yet),
                StackIcons.Package2,
            )
        } else {
            content(blocks, padding, header)
        }
    }
}

@Composable
internal fun TracksScreen(state: SectionState<List<TrackBlock>>, snackbar: StackSnackbarState, actions: TracksActions) =
    TracksScaffold(state, snackbar, actions) { blocks, padding, header ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            header()
            blocks.forEach { block ->
                stickyHeader(key = "track ${block.track}", contentType = "track") {
                    Surface(Modifier.fillMaxWidth()) { TrackHeader(block, actions.onAdd, Modifier.padding(horizontal = screenMargin())) }
                }
                if (block.releases.isEmpty()) {
                    item(key = "none ${block.track}") { StackListRow(stringResource(Res.string.no_releases), position = RowPosition(0, 1)) }
                }
                stackGroup(block.releases, key = ReleaseRow::key) { row, position ->
                    MenuRow(
                        row.release.releaseTitle.asString(),
                        listOf(releaseMenu(row, actions)),
                        position = position,
                        action = RowAction.Click { actions.onOpen(row) },
                        supporting = { ReleaseLines(row) },
                    )
                }
            }
        }
    }

@Composable
private fun TrackHeader(block: TrackBlock, onAdd: (String) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.heightIn(min = Sizes.minTarget).padding(top = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    val name = block.kind.title.asString()
    StackIcon(block.kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Text(name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    if (block.canAdd) StackIconButton(StackIcons.Add, stringResource(Res.string.new_release_on, name), { onAdd(block.track) })
}

/** The status, the version codes and how far the rollout is. */
@Composable
internal fun ReleaseLines(row: ReleaseRow) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    val status = row.release.status.label
    StackStatusLine(status.text.asString(), status.tone)
    Text(versionCodes(row.release.versionCodes).asString())
    RolloutProgress(row.release)
}

@Composable
private fun releaseMenu(row: ReleaseRow, actions: TracksActions): List<StackAction> =
    row.actions.map { action -> StackAction(action.title.asString(), action.icon) { actions.onAction(row, action) } }

// The board of a wide window

@Composable
internal fun TracksBoard(state: SectionState<List<TrackBlock>>, snackbar: StackSnackbarState, actions: TracksActions) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val row = state.content?.firstNotNullOfOrNull { block -> block.releases.firstOrNull { it.key == selected } }

    @Composable
    fun Board(onShowPane: (() -> Unit)?) = TracksScaffold(state, snackbar, actions, fillsWidth = true) { blocks, padding, header ->
        Column(Modifier.padding(padding)) {
            LazyColumn { header() }
            LazyRow(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(screenMargin()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                items(blocks.asBoard(), key = TrackBlock::track) { block ->
                    BoardColumn(block, selected, actions) {
                        selected = it.key
                        onShowPane?.invoke()
                    }
                }
            }
        }
    }
    StackSupportingPane(
        main = { onShow -> Board(onShow) },
        supporting = { onBack -> if (row == null) StackNothingSelected() else ReleasePane(row, actions, onBack) },
    )
}

private val COLUMN = 280.dp

@Composable
private fun BoardColumn(block: TrackBlock, selected: String?, actions: TracksActions, onSelect: (ReleaseRow) -> Unit) = Surface(
    Modifier.width(COLUMN).fillMaxHeight(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    CompositionLocalProvider(LocalGroupMargin provides Spacing.s) {
        LazyColumn(contentPadding = PaddingValues(bottom = Spacing.l)) {
            item(key = "header") { TrackHeader(block, actions.onAdd, Modifier.padding(horizontal = Spacing.l)) }
            if (block.releases.isEmpty()) {
                item(key = "none") {
                    Text(stringResource(Res.string.no_releases), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
                }
            }
            items(block.releases, key = ReleaseRow::key) { row ->
                MenuRow(
                    row.release.releaseTitle.asString(),
                    listOf(
                        listOf(StackAction(stringResource(Res.string.open_release)) { actions.onOpen(row) }),
                        releaseMenu(row, actions),
                    ),
                    Modifier.padding(top = Spacing.s),
                    RowPosition(0, 1),
                    RowAction.Click(row.key == selected) { onSelect(row) },
                    supporting = { ReleaseLines(row) },
                )
            }
        }
    }
}

/** The release picked on the board, with its rollout at hand. */
@Composable
private fun ReleasePane(row: ReleaseRow, actions: TracksActions, onBack: (() -> Unit)?) {
    var form by remember(row) { mutableStateOf(RolloutForm.of(row.release, isIncrease = false)) }
    StackScaffold(topBar = { StackTopAppBar(row.release.releaseTitle.asString(), onBack = onBack, scrollBehavior = it) }) { padding ->
        StackFormColumn(padding) {
            Text(row.kind.title.asString(), style = MaterialTheme.typography.titleMedium)
            ReleaseLines(row)
            val canSet = row.canChangeRollout && row.release.status != GooglePlayReleaseStatus.HALTED
            if (canSet) {
                RolloutPercentage(form, { form = it })
                StackButton(
                    stringResource(Res.string.update_rollout),
                    { actions.onSetRollout(row, form.percent) },
                    Modifier.fillMaxWidth(),
                    enabled = form.change(row.release) != null,
                )
            }
            row.actions
                .filterNot { canSet && (it == GooglePlayReleaseAction.INCREASE_ROLLOUT || it == GooglePlayReleaseAction.ROLL_OUT) }
                .forEach { action ->
                    StackButton(
                        action.title.asString(),
                        { actions.onAction(row, action) },
                        Modifier.fillMaxWidth(),
                        emphasis = ButtonEmphasis.OUTLINED,
                        icon = action.icon,
                    )
                }
            StackButton(
                stringResource(Res.string.open_release),
                { actions.onOpen(row) },
                Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.TEXT,
            )
        }
    }
}

// Previews

private val previewBlocks = trackBlocks(
    listOf(
        GooglePlayTrackModel(
            "production",
            listOf(previewRollout, GooglePlayReleaseModel("4.1.2 (4122)", GooglePlayReleaseStatus.COMPLETED, listOf("4122"))),
        ),
        GooglePlayTrackModel(
            "beta",
            listOf(GooglePlayReleaseModel("4.3.0-beta2 (4302)", GooglePlayReleaseStatus.COMPLETED, listOf("4302"))),
        ),
        GooglePlayTrackModel("alpha"),
        GooglePlayTrackModel("internal", listOf(GooglePlayReleaseModel("4.3.0 (4305)", GooglePlayReleaseStatus.DRAFT, listOf("4305")))),
    ),
    emptyList(),
    ReleaseRights(canEdit = true, canAdd = true),
)

@StackScreenPreview
@Composable
private fun TracksPreview() = PreviewTheme {
    TracksScreen(SectionState(previewBlocks, isLoading = false), rememberStackSnackbarState(), TracksActions())
}

@StackScreenPreview
@Composable
private fun NoTracksPreview() = PreviewTheme {
    TracksScreen(SectionState(emptyList(), isLoading = false), rememberStackSnackbarState(), TracksActions())
}

@StackScreenPreview
@Composable
private fun TracksBoardPreview() = PreviewTheme {
    TracksBoard(SectionState(previewBlocks, isLoading = false), rememberStackSnackbarState(), TracksActions())
}
