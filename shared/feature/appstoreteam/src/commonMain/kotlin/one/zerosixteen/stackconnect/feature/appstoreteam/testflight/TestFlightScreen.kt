package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.byPlatform
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.all_builds
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_the_f588
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.builds_6a3f
import one.zerosixteen.stackconnect.core.resources.crash_feedback
import one.zerosixteen.stackconnect.core.resources.create_a_beta_group_to_start_testing
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_group
import one.zerosixteen.stackconnect.core.resources.external_testing
import one.zerosixteen.stackconnect.core.resources.internal_testing
import one.zerosixteen.stackconnect.core.resources.new_beta_group
import one.zerosixteen.stackconnect.core.resources.no_beta_groups
import one.zerosixteen.stackconnect.core.resources.public_link
import one.zerosixteen.stackconnect.core.resources.screenshot_feedback
import one.zerosixteen.stackconnect.core.resources.search_groups_or_builds
import one.zerosixteen.stackconnect.core.resources.see_more
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.testers
import one.zerosixteen.stackconnect.core.resources.testflight
import one.zerosixteen.stackconnect.feature.appstoreteam.BetaGroupRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.BuildRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.BuildsRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.FeedbackRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.FabSpace
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun TestFlightPanes(accountId: String, appId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> TestFlight(accountId, appId, navigator, onOpen, selected) },
            detail = { key, onBack ->
                key(key) {
                    ScreenScope {
                        val id = key.drop(1)
                        if (key.startsWith(GROUP)) {
                            BetaGroup(accountId, appId, id, navigator, onBack)
                        } else {
                            BuildDetail(accountId, appId, id, onBack)
                        }
                    }
                }
            },
        )
    } else {
        TestFlight(accountId, appId, navigator, onOpen = { key ->
            val id = key.drop(1)
            navigator.open(if (key.startsWith(GROUP)) BetaGroupRoute(accountId, appId, id) else BuildRoute(accountId, appId, id))
        })
    }
}

/** What the second pane shows, a group or a build: its kind is in front of its id. */
private const val GROUP = "g"
private const val BUILD = "b"

@Composable
private fun TestFlight(accountId: String, appId: String, navigator: Navigator, onOpen: (String) -> Unit, selected: String? = null) {
    val viewModel = koinViewModel<TestFlightViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val expiry by viewModel.expiry.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()

    fun go(button: AnalyticsButton, route: Route) {
        viewModel.tap(button)
        navigator.open(route)
    }
    FeatureScreen(viewModel, snackbar) {
        TestFlightScreen(
            state,
            TestFlightActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onCreate = viewModel::openNewGroup,
                onOpenAllBuilds = { go(AnalyticsButton.ALL_BUILDS, BuildsRoute(accountId, appId)) },
                onOpenPlatform = { go(AnalyticsButton.SEE_MORE, BuildsRoute(accountId, appId, it.raw)) },
                onOpenFeedback = { kind ->
                    go(
                        if (kind == BetaFeedbackKind.CRASH) AnalyticsButton.CRASH_FEEDBACK else AnalyticsButton.SCREENSHOT_FEEDBACK,
                        FeedbackRoute(accountId, appId, kind == BetaFeedbackKind.CRASH),
                    )
                },
                onOpenGroup = {
                    viewModel.tap(AnalyticsButton.BETA_GROUP)
                    onOpen(GROUP + it.id)
                },
                onDeleteGroup = viewModel::askToDelete,
                builds = BuildActions(
                    onOpen = {
                        viewModel.tap(AnalyticsButton.BUILD)
                        onOpen(BUILD + it.id)
                    },
                    onExpire = viewModel::askToExpire,
                ),
            ),
            snackbar,
            busyId = expiry.busyId ?: state.busyId,
            selected = selected,
        )
        ExpiryDialog(viewModel)
        state.prompt?.let { group ->
            StackConfirmDialog(
                title = stringResource(Res.string.delete_group),
                message = stringResource(Res.string.are_you_sure_you_want_to_delete_the_f588, group.name),
                confirmText = stringResource(Res.string.delete),
                onConfirm = viewModel::confirmDeletion,
                onDismiss = viewModel::closePrompt,
                isDestructive = true,
            )
        }
        if (state.creates) ScreenScope { NewGroup(accountId, appId, viewModel::closeNewGroup) }
    }
}

internal class TestFlightActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onOpenAllBuilds: () -> Unit = {},
    val onOpenPlatform: (AppPlatform) -> Unit = {},
    val onOpenFeedback: (BetaFeedbackKind) -> Unit = {},
    val onOpenGroup: (BetaGroupModel) -> Unit = {},
    val onDeleteGroup: (BetaGroupModel) -> Unit = {},
    val builds: BuildActions = BuildActions(),
)

@Composable
internal fun TestFlightScreen(
    state: TestFlightState,
    actions: TestFlightActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    busyId: String? = null,
    selected: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.testflight),
            subtitle = state.appName,
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { busyId != null },
    floatingActionButton = {
        if (state.canAdd) StackFab(stringResource(Res.string.new_beta_group), StackIcons.Add, actions.onCreate)
    },
) { padding ->
    LoadedList(state.load, padding, actions.onRefresh, bottomSpace = FabSpace) {
        item(key = "search") { TestFlightSearch(state, actions) }
        if (state.canView) item(key = "places") { Places(actions) }
        if (state.groups.isEmpty()) {
            item(key = "empty") {
                StackEmptyState(
                    stringResource(Res.string.no_beta_groups),
                    message = stringResource(Res.string.create_a_beta_group_to_start_testing),
                    icon = StackIcons.Group,
                )
            }
        }
        groups("internal", Res.string.internal_testing, state.internalGroups, state, actions, busyId, selected)
        groups("external", Res.string.external_testing, state.externalGroups, state, actions, busyId, selected)
        state.builds.byPlatform().forEach { (platform, builds) ->
            item(key = "platform-${platform.raw}") {
                StackSectionHeader("${stringResource(Res.string.builds_6a3f)} · ${Platforms.name(platform.raw).asString()}")
            }
            stackGroup(builds.take(SHOWN_BUILDS), key = { it.id }) { build, position ->
                BuildItem(
                    build,
                    position,
                    BuildRights(canExpire = state.canDelete),
                    actions.builds,
                    isBusy = build.id == busyId,
                    isSelected = selected?.let { it == BUILD + build.id },
                )
            }
            if (builds.size > SHOWN_BUILDS && platform != AppPlatform.UNKNOWN) {
                item(key = "more-${platform.raw}") {
                    StackButton(
                        stringResource(Res.string.see_more),
                        { actions.onOpenPlatform(platform) },
                        Modifier.padding(horizontal = screenMargin()),
                        ButtonEmphasis.TEXT,
                    )
                }
            }
        }
    }
}

private const val SHOWN_BUILDS = 5

@Composable
private fun Places(actions: TestFlightActions) = Column {
    PlaceRow(stringResource(Res.string.all_builds), StackIcons.Stacks, RowPosition(0, 3), actions.onOpenAllBuilds)
    PlaceRow(stringResource(Res.string.crash_feedback), StackIcons.BugReportFilled, RowPosition(1, 3), {
        actions.onOpenFeedback(BetaFeedbackKind.CRASH)
    })
    PlaceRow(stringResource(Res.string.screenshot_feedback), StackIcons.PhotoCamera, RowPosition(2, 3), {
        actions.onOpenFeedback(BetaFeedbackKind.SCREENSHOT)
    })
}

@Suppress("LongParameterList")
private fun LazyListScope.groups(
    key: String,
    title: StringResource,
    groups: List<BetaGroupModel>,
    state: TestFlightState,
    actions: TestFlightActions,
    busyId: String?,
    selected: String?,
) {
    if (groups.isEmpty()) return
    item(key = key) { StackSectionHeader(stringResource(title)) }
    stackGroup(groups, key = { it.id }) { group, position ->
        val delete =
            StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) { actions.onDeleteGroup(group) }
        val isBusy = group.id == busyId
        ActionRow(
            actions = listOf(delete).takeIf { state.canDelete && !isBusy }.orEmpty(),
            swipe = delete,
            action = RowAction.Click(selected?.let { it == GROUP + group.id }) { actions.onOpenGroup(group) },
            position = position,
            name = group.name,
            isBusy = isBusy,
            leading = { StackIcon(group.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            supporting = { GroupFacts(group) },
        ) { Text(group.name) }
    }
}

internal val BetaGroupModel.icon: DrawableResource get() = if (isInternalGroup) StackIcons.LockFilled else StackIcons.Language

/** The number of testers is empty until Apple told it: zero would be a fact. */
@Composable
private fun GroupFacts(group: BetaGroupModel) {
    val facts = listOfNotNull(
        group.testerCount?.let { pluralStringResource(Res.plurals.testers, it, it) },
        stringResource(Res.string.public_link).takeIf { group.isPublicLinkEnabled },
    )
    Text(facts.joinToString(" · ").ifEmpty { MISSING })
}

@Composable
private fun TestFlightSearch(state: TestFlightState, actions: TestFlightActions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_groups_or_builds), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val groups = StackSearch.filter(state.groups, text) { listOf(it.name) }
        val builds = StackSearch.filter(state.builds, text) { listOf(it.displayVersion) }
        TrackSearch(text, groups.size + builds.size)
        if (groups.isEmpty() && builds.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(groups, key = { GROUP + it.id }) { group ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            actions.onOpenGroup(group)
                        },
                        leading = { StackIcon(group.icon, contentDescription = null) },
                        supporting = { GroupFacts(group) },
                    ) { Text(group.name) }
                }
                items(builds, key = { BUILD + it.id }) { build ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            actions.builds.onOpen(build)
                        },
                        leading = { StackIcon(StackIcons.BuildFilled, contentDescription = null) },
                        supporting = { StatusLabelLine(build.label, Platforms.name(build.platform).asString()) },
                    ) { Text(build.displayVersion) }
                }
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun TestFlightPreview() = PreviewTheme {
    TestFlightScreen(
        TestFlightState(
            LoadState(hasContent = true),
            "Trailhead",
            previewGroups,
            previewBuilds,
            canView = true,
            canAdd = true,
            canDelete = true,
        ),
        TestFlightActions(),
        rememberStackSnackbarState(),
        busyId = "g3",
    )
}

@StackScreenPreview
@Composable
private fun EmptyTestFlightPreview() = PreviewTheme {
    TestFlightScreen(
        TestFlightState(LoadState(hasContent = true), "Trailhead", canView = true),
        TestFlightActions(),
        rememberStackSnackbarState(),
    )
}
