package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.byPlatform
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.betaLabel
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_build
import one.zerosixteen.stackconnect.core.resources.android_group_build_actions
import one.zerosixteen.stackconnect.core.resources.android_group_gone
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.builds_6a3f
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.disabled
import one.zerosixteen.stackconnect.core.resources.edit_group_settings
import one.zerosixteen.stackconnect.core.resources.edit_test_information
import one.zerosixteen.stackconnect.core.resources.enabled
import one.zerosixteen.stackconnect.core.resources.external
import one.zerosixteen.stackconnect.core.resources.feedback_aac7
import one.zerosixteen.stackconnect.core.resources.group_info
import one.zerosixteen.stackconnect.core.resources.internal
import one.zerosixteen.stackconnect.core.resources.no_builds_assigned_to_this_group
import one.zerosixteen.stackconnect.core.resources.public_link
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.remove_build
import one.zerosixteen.stackconnect.core.resources.remove_build_from_this_group
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.test_information
import one.zerosixteen.stackconnect.core.resources.test_information_required
import one.zerosixteen.stackconnect.core.resources.testers_0674
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.resources.you_must_complete_the_test_information
import one.zerosixteen.stackconnect.feature.appstoreteam.BuildRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.TestInformationRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.TestersRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import one.zerosixteen.stackconnect.feature.appstoreteam.users.remove
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the group is beside the list. */
@Composable
internal fun BetaGroup(accountId: String, appId: String, groupId: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<GroupViewModel> { parametersOf(accountId, appId, groupId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val expiry by viewModel.expiry.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()

    fun openInformation() {
        viewModel.tap(AnalyticsButton.TEST_INFORMATION)
        navigator.open(TestInformationRoute(accountId, appId))
    }
    FeatureScreen(viewModel, snackbar) {
        GroupScreen(
            state,
            GroupActions(
                onBack = onBack,
                onRefresh = viewModel::refresh,
                onEdit = viewModel::edit,
                onShareLink = {
                    viewModel.tap(AnalyticsButton.SHARE_LINK)
                    share(it, state.group?.name.orEmpty())
                },
                onOpenInformation = ::openInformation,
                onOpenTesters = {
                    viewModel.tap(AnalyticsButton.TESTERS)
                    navigator.open(TestersRoute(accountId, appId, groupId))
                },
                onAddBuild = viewModel::addBuild,
                builds = BuildActions(
                    onOpen = {
                        viewModel.tap(AnalyticsButton.BUILD)
                        navigator.open(BuildRoute(accountId, appId, it.id))
                    },
                    onExpire = viewModel::askToExpire,
                    onSubmit = viewModel::submit,
                    onRemove = viewModel::askToRemove,
                ),
            ),
            snackbar,
            busyId = expiry.busyId ?: state.busyId,
        )
        ExpiryDialog(viewModel)
        GroupSheets(viewModel, state, accountId, appId) {
            viewModel.closeSheet()
            openInformation()
        }
    }
}

/** Only that it was open: the text is kept with the dialog. */
private val submitTexts = FormTexts<GroupSheet>(
    id = { (it as? GroupSheet.Submit)?.build?.id.orEmpty() },
    read = { sheet -> emptyList<String>().takeIf { sheet is GroupSheet.Submit } },
    write = { _, _ -> },
)

@Composable
private fun GroupSheets(viewModel: GroupViewModel, state: GroupState, accountId: String, appId: String, onOpenInformation: () -> Unit) {
    KeepsForm(viewModel, state.sheet, submitTexts, isReady = state.builds.isNotEmpty(), viewModel::resubmit)
    val group = state.group ?: return
    when (val sheet = state.sheet) {
        null -> Unit

        GroupSheet.Edit -> ScreenScope { EditGroup(accountId, group, viewModel::onEdited, viewModel::closeSheet) }

        GroupSheet.AddBuild -> ScreenScope { GroupBuildPicker(accountId, appId, group.id, viewModel::onBuildAdded, viewModel::closeSheet) }

        is GroupSheet.Submit -> ScreenScope { SubmitBuild(accountId, sheet.build, viewModel::onSubmitted, viewModel::closeSheet) }

        is GroupSheet.RemoveBuild -> StackConfirmDialog(
            title = stringResource(Res.string.remove_build),
            message = stringResource(Res.string.remove_build_from_this_group, sheet.build.displayVersion),
            confirmText = stringResource(Res.string.remove),
            onConfirm = viewModel::confirmRemoval,
            onDismiss = viewModel::closeSheet,
            isDestructive = true,
        )

        GroupSheet.InformationRequired -> StackConfirmDialog(
            title = stringResource(Res.string.test_information_required),
            message = stringResource(Res.string.you_must_complete_the_test_information),
            confirmText = stringResource(Res.string.edit_test_information),
            onConfirm = onOpenInformation,
            onDismiss = viewModel::closeSheet,
        )
    }
}

internal class GroupActions(
    val onBack: (() -> Unit)? = {},
    val onRefresh: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onShareLink: (String) -> Unit = {},
    val onOpenInformation: () -> Unit = {},
    val onOpenTesters: () -> Unit = {},
    val onAddBuild: () -> Unit = {},
    val builds: BuildActions = BuildActions(),
)

@Composable
internal fun GroupScreen(
    state: GroupState,
    actions: GroupActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    busyId: String? = null,
) = StackScaffold(
    topBar = {
        val edit = StackAction(stringResource(Res.string.edit_group_settings), StackIcons.Edit, onClick = actions.onEdit)
        StackTopAppBar(
            state.group?.name.orEmpty(),
            onBack = actions.onBack,
            actions = listOf(edit).takeIf { state.canEdit && state.group != null }.orEmpty(),
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { busyId != null },
) { padding ->
    if (state.isGone) {
        StackEmptyState(stringResource(Res.string.android_group_gone), Modifier.padding(padding), icon = StackIcons.Group)
        return@StackScaffold
    }
    val group = state.group
    // The settings of the group are there before its builds.
    LoadedList(if (group == null) state.load else state.load.copy(hasContent = true), padding, actions.onRefresh) {
        if (group == null) return@LoadedList
        item(key = "info") { GroupInformation(group, actions) }
        item(key = "places") { GroupPlaces(state, group, actions) }
        groupBuilds(state, actions, busyId)
        if (state.canEdit) {
            item(key = "add") {
                StackButton(
                    stringResource(Res.string.add_build),
                    actions.onAddBuild,
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                    ButtonEmphasis.TONAL,
                    icon = StackIcons.Add,
                )
            }
        }
    }
}

@Composable
private fun GroupInformation(group: BetaGroupModel, actions: GroupActions) = Column {
    StackSectionHeader(stringResource(Res.string.group_info))
    val link = group.publicLink?.takeIf { group.isPublicLinkEnabled && !group.isInternalGroup }
    val rows = buildList<@Composable (RowPosition) -> Unit> {
        add {
            StackListRow(
                stringResource(Res.string.type),
                value = stringResource(if (group.isInternalGroup) Res.string.internal else Res.string.external),
                position = it,
            )
        }
        if (!group.isInternalGroup) add { Switched(Res.string.public_link, group.isPublicLinkEnabled, it) }
        if (link != null) {
            add {
                StackListRow(
                    link,
                    trailing = { StackIconButton(StackIcons.Share, stringResource(Res.string.share), { actions.onShareLink(link) }) },
                    position = it,
                )
            }
        }
        add { Switched(Res.string.feedback_aac7, group.isFeedbackEnabled, it) }
        group.createdDate?.let { date ->
            add { StackListRow(stringResource(Res.string.created), value = date.asDate(), position = it) }
        }
    }
    rows.forEachIndexed { index, row -> row(RowPosition(index, rows.size)) }
}

@Composable
private fun Switched(title: StringResource, isOn: Boolean, position: RowPosition) = StackListRow(
    stringResource(title),
    value = stringResource(if (isOn) Res.string.enabled else Res.string.disabled),
    position = position,
)

@Composable
private fun GroupPlaces(state: GroupState, group: BetaGroupModel, actions: GroupActions) = Column(Modifier.padding(top = Spacing.l)) {
    val count = if (group.isInternalGroup) 1 else 2
    if (!group.isInternalGroup) {
        PlaceRow(
            stringResource(Res.string.test_information),
            StackIcons.Description,
            RowPosition(0, count),
            actions.onOpenInformation,
            warning = stringResource(Res.string.test_information_required).takeIf { state.isInformationComplete == false },
        )
    }
    PlaceRow(
        stringResource(Res.string.testers_0674),
        StackIcons.Group,
        RowPosition(count - 1, count),
        actions.onOpenTesters,
        value = group.testerCount?.formatted(),
    )
}

private fun LazyListScope.groupBuilds(state: GroupState, actions: GroupActions, busyId: String?) {
    if (state.builds.isEmpty()) {
        item(key = "builds") {
            StackSectionHeader(stringResource(Res.string.builds_6a3f))
            when {
                state.load.error != null -> StackInlineError(
                    state.load.error.asString(),
                    Modifier.padding(horizontal = screenMargin()),
                    actions.onRefresh,
                )

                !state.load.hasContent -> StackSkeletonRows(count = 3)

                else -> StackPlaceholderRow(stringResource(Res.string.no_builds_assigned_to_this_group))
            }
        }
    }
    state.builds.byPlatform().forEach { (platform, builds) ->
        item(key = "platform-${platform.raw}") {
            StackSectionHeader("${stringResource(Res.string.builds_6a3f)} · ${Platforms.name(platform.raw).asString()}")
        }
        stackGroup(builds, key = { it.id }) { build, position ->
            BuildItem(
                build,
                position,
                BuildRights(state.canDelete, state.canSubmit(build), state.canDelete),
                actions.builds,
                label = build.betaLabel,
                isBusy = build.id == busyId,
            )
        }
    }
    if (state.builds.any(state::canSubmit)) {
        item(key = "note") { StackSectionFooter(stringResource(Res.string.android_group_build_actions)) }
    }
}

@StackScreenPreview
@Composable
private fun GroupPreview() = PreviewTheme {
    GroupScreen(
        GroupState(
            LoadState(hasContent = true),
            previewGroups[1],
            builds = previewBuilds,
            isInformationComplete = false,
            canEdit = true,
            canDelete = true,
        ),
        GroupActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun EmptyGroupPreview() = PreviewTheme {
    GroupScreen(GroupState(LoadState(hasContent = true), previewGroups[0]), GroupActions(), rememberStackSnackbarState())
}
