package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import io.ktor.client.call.save
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_one_role_stays
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.edit_access
import one.zerosixteen.stackconnect.core.resources.edit_role
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.no_roles
import one.zerosixteen.stackconnect.core.resources.permissions_abcc
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_bundle_id
import one.zerosixteen.stackconnect.core.resources.selected_f384
import one.zerosixteen.stackconnect.core.resources.there_are_no_apps_to_assign_to_this_user
import one.zerosixteen.stackconnect.core.resources.this_user_has_no_roles_assigned
import one.zerosixteen.stackconnect.core.resources.turn_off_access_to_all_apps_to_scope
import one.zerosixteen.stackconnect.core.resources.visible_apps
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UserSheets(sheet: UserSheet, state: UserDetailState, viewModel: UserDetailViewModel, isSaving: Boolean) = when (sheet) {
    UserSheet.ROLE -> RoleSheet(state, isSaving, viewModel::pick, viewModel::saveRole, viewModel::closeSheet)

    UserSheet.ACCESS -> AccessSheet(state, isSaving, viewModel::change, viewModel::saveAccess, viewModel::closeSheet)

    UserSheet.APPS -> VisibleAppsDialog(state, isSaving, viewModel::toggleApp, viewModel::saveApps, viewModel::closeSheet)

    UserSheet.PERMISSIONS -> PermissionsSheet(state.user?.roles.orEmpty()) {
        viewModel.tap(AnalyticsButton.DONE, sheet.screen)
        viewModel.closeSheet()
    }
}

@Composable
internal fun RoleSheet(state: UserDetailState, isSaving: Boolean, onPick: (String) -> Unit, onSave: () -> Unit, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.edit_role), opensFully = true) {
        if (state.draft.hasSeveralRoles) {
            StackNoticeRow(stringResource(Res.string.android_one_role_stays), tone = StatusTone.WARNING)
        }
        RoleRows(state.draft.role, onPick, !isSaving)
        SheetEnd(state.sheetError, isSaving, onSave)
    }

@Composable
internal fun AccessSheet(
    state: UserDetailState,
    isSaving: Boolean,
    onChange: ((AccessDraft) -> AccessDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = stringResource(Res.string.edit_access), opensFully = true) {
    AccessRows(state.draft, onChange, !isSaving)
    StackSectionFooter(stringResource(Res.string.turn_off_access_to_all_apps_to_scope))
    SheetEnd(state.sheetError, isSaving, onSave)
}

/** What went wrong and the button that saves. */
@Composable
private fun SheetEnd(error: UiText?, isSaving: Boolean, onSave: () -> Unit) {
    error?.let { StackInlineError(it.asString(), Modifier.padding(horizontal = screenMargin())) }
    StackButton(
        stringResource(Res.string.save),
        onSave,
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = Spacing.l),
        size = ButtonSize.MEDIUM,
        isBusy = isSaving,
    )
}

@Composable
internal fun VisibleAppsDialog(
    state: UserDetailState,
    isSaving: Boolean,
    onToggle: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val visible = state.visibleApps ?: return
    val query = rememberTextFieldState()
    StackFormDialog(
        stringResource(Res.string.visible_apps),
        onClose,
        stringResource(Res.string.save).takeIf { visible.apps.isNotEmpty() },
        onSave,
        hasChanges = state.pickedApps != visible.selected,
        isSaving = isSaving,
    ) { padding ->
        if (visible.apps.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_apps),
                Modifier.padding(padding),
                stringResource(Res.string.there_are_no_apps_to_assign_to_this_user),
                StackIcons.AppsFilled,
            )
            return@StackFormDialog
        }
        val text = query.text.trim().toString()
        val found = StackSearch.filter(visible.apps, text) { listOf(it.name, it.bundleId) }
        TrackSearch(text, found.size)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            item(key = "search") {
                FilterField(
                    query,
                    stringResource(Res.string.search_by_name_or_bundle_id),
                    Modifier.fillMaxWidth().padding(horizontal = screenMargin()),
                )
            }
            item(key = "count") { StackSectionFooter(stringResource(Res.string.selected_f384, state.pickedApps.size)) }
            state.sheetError?.let { error ->
                item(key = "error") { StackInlineError(error.asString(), Modifier.padding(horizontal = screenMargin())) }
            }
            if (found.isEmpty()) item(key = "none") { StackNoResults(text) }
            stackGroup(found, key = { it.id }) { app, position ->
                StackCheckRow(
                    app.name,
                    app.id in state.pickedApps,
                    { onToggle(app.id) },
                    subtitle = app.bundleId,
                    leading = { StackAppIcon(app.iconUrl) },
                    enabled = !isSaving,
                    position = position,
                )
            }
        }
    }
}

/** What each role of a person allows. */
@Composable
internal fun PermissionsSheet(roles: List<String>, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.permissions_abcc)) {
        if (roles.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_roles),
                message = stringResource(Res.string.this_user_has_no_roles_assigned),
                icon = StackIcons.PersonFilled,
            )
        }
        roles.forEach { StackListRow(UserRoles.name(it).asString(), subtitle = UserRoles.description(it).asString()) }
    }

// Previews

private val previewState = UserDetailState(
    isLoading = false,
    user = previewUsers[1],
    visibleApps = VisibleApps(isLoading = false, apps = previewApps, selected = setOf("1")),
    draft = AccessDraft.of(previewUsers[1]),
    pickedApps = setOf("1", "2"),
)

@StackScreenPreview
@Composable
private fun RolePreview() = PreviewTheme {
    RoleSheet(previewState.copy(draft = AccessDraft.of(previewUsers[0])), isSaving = false, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun AccessPreview() = PreviewTheme { AccessSheet(previewState, isSaving = false, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun VisibleAppsPreview() = PreviewTheme { VisibleAppsDialog(previewState, isSaving = false, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun PermissionsPreview() = PreviewTheme { PermissionsSheet(previewUsers[1].roles) {} }
