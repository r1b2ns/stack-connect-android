package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.access
import one.zerosixteen.stackconnect.core.resources.access_to_all_apps
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.invitation
import one.zerosixteen.stackconnect.core.resources.invitation_expires
import one.zerosixteen.stackconnect.core.resources.loading_apps
import one.zerosixteen.stackconnect.core.resources.no
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.pending_invitations_cant_be_edited
import one.zerosixteen.stackconnect.core.resources.provisioning_allowed
import one.zerosixteen.stackconnect.core.resources.roles
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.the_account_holders_role_cannot_be
import one.zerosixteen.stackconnect.core.resources.this_user_can_only_see_the_selected_apps
import one.zerosixteen.stackconnect.core.resources.visible_apps
import one.zerosixteen.stackconnect.core.resources.what_do_these_permissions_allow
import one.zerosixteen.stackconnect.core.resources.yes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the person is beside the list. */
@Composable
internal fun UserDetail(accountId: String, userId: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<UserDetailViewModel> { parametersOf(accountId, userId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isRemoved) { if (state.isRemoved) onBack?.invoke() }
    FeatureScreen(viewModel, snackbar) {
        if (state.isRemoved) {
            StackNothingSelected()
        } else {
            UserDetailScreen(
                state,
                isWriting,
                onBack = onBack,
                onOpen = viewModel::open,
                onRemove = viewModel::askToRemove,
                onRetry = viewModel::load,
                onRetryApps = viewModel::loadApps,
                snackbar = snackbar,
            )
        }
        state.sheet?.let { sheet -> TrackedScreen(sheet.screen) { UserSheets(sheet, state, viewModel, isWriting) } }
        state.user?.takeIf { state.asksToRemove }?.let { RemoveUserDialog(it, viewModel::confirmRemoval, viewModel::closePrompt) }
    }
}

@Composable
internal fun UserDetailScreen(
    state: UserDetailState,
    isWriting: Boolean,
    onBack: (() -> Unit)?,
    onOpen: (UserSheet) -> Unit,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onRetryApps: () -> Unit,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = { StackTopAppBar(state.user?.displayName.orEmpty(), onBack = onBack, scrollBehavior = it) },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
) { padding ->
    val user = state.user
    when {
        user != null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            item(key = "header") {
                StackPersonHeader(user.displayName, user.initials, subtitle = user.email.takeIf { it != user.displayName }, badge = {
                    if (user.isPending) UserBadge(user)
                })
            }
            item(key = "roles") { Roles(state, user, onOpen) }
            item(key = "access") { Access(state, user, onOpen) }
            state.visibleApps?.let { apps -> item(key = "apps") { VisibleAppsSection(apps, state.canEdit, onOpen, onRetryApps) } }
            if (user.isPending) item(key = "invitation") { Invitation(user) }
            if (state.canRemove) {
                item(key = "remove") {
                    StackButton(
                        stringResource(user.removalText),
                        onRemove,
                        Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l),
                        emphasis = ButtonEmphasis.OUTLINED,
                        enabled = !isWriting,
                    )
                }
            }
        }

        state.isLoading -> StackLoading(Modifier.padding(padding))

        else -> StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), onRetry)
    }
}

@Composable
private fun EditButton(isShown: Boolean, onEdit: () -> Unit): (@Composable () -> Unit)? =
    if (isShown) ({ StackButton(stringResource(Res.string.edit), onEdit, emphasis = ButtonEmphasis.TEXT) }) else null

@Composable
private fun Roles(state: UserDetailState, user: UserModel, onOpen: (UserSheet) -> Unit) = Column {
    StackSectionHeader(
        stringResource(Res.string.roles),
        action = EditButton(state.canEditRole) { onOpen(UserSheet.ROLE) },
    )
    val names = user.roles.map { UserRoles.name(it).asString() }.ifEmpty { listOf(MISSING) }
    names.forEachIndexed { index, name -> StackListRow(name, position = RowPosition(index, names.size + 1)) }
    StackListRow(
        stringResource(Res.string.what_do_these_permissions_allow),
        leading = { StackIcon(StackIcons.Info, contentDescription = null) },
        onClick = { onOpen(UserSheet.PERMISSIONS) },
        position = RowPosition(names.size, names.size + 1),
    )
    when {
        user.isAccountHolder -> StackSectionFooter(stringResource(Res.string.the_account_holders_role_cannot_be))
        user.isPending -> StackSectionFooter(stringResource(Res.string.pending_invitations_cant_be_edited))
    }
}

@Composable
private fun Access(state: UserDetailState, user: UserModel, onOpen: (UserSheet) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.access), action = EditButton(state.canEdit) { onOpen(UserSheet.ACCESS) })
    AccessFact(Res.string.access_to_all_apps, user.allAppsVisible, RowPosition(0, 2))
    AccessFact(Res.string.provisioning_allowed, user.provisioningAllowed, RowPosition(1, 2))
}

@Composable
private fun AccessFact(title: StringResource, isAllowed: Boolean, position: RowPosition) = StackListRow(
    stringResource(title),
    value = stringResource(if (isAllowed) Res.string.yes else Res.string.no),
    position = position,
)

@Composable
private fun VisibleAppsSection(apps: VisibleApps, canEdit: Boolean, onOpen: (UserSheet) -> Unit, onRetry: () -> Unit) = Column {
    StackSectionHeader(
        stringResource(Res.string.visible_apps),
        action = EditButton(canEdit && !apps.isLoading && apps.error == null) { onOpen(UserSheet.APPS) },
    )
    val shown = apps.apps.filter { it.id in apps.selected }
    when {
        apps.isLoading -> StackListRow(
            stringResource(Res.string.loading_apps),
            leading = { StackProgress(stringResource(Res.string.loading_apps)) },
            position = RowPosition(0, 1),
        )

        apps.error != null -> StackInlineError(apps.error.asString(), Modifier.padding(horizontal = screenMargin()), onRetry)

        shown.isEmpty() -> StackListRow(stringResource(Res.string.no_apps), position = RowPosition(0, 1))

        else -> shown.forEachIndexed { index, app ->
            StackListRow(
                app.name,
                subtitle = app.bundleId,
                leading = { StackAppIcon(app.iconUrl) },
                position = RowPosition(index, shown.size),
            )
        }
    }
    StackSectionFooter(stringResource(Res.string.this_user_can_only_see_the_selected_apps))
}

@Composable
private fun Invitation(user: UserModel) = Column {
    StackSectionHeader(stringResource(Res.string.invitation))
    StackListRow(
        stringResource(Res.string.invitation_expires),
        value = user.expirationDate?.asDateTime() ?: MISSING,
        position = RowPosition(0, 1),
    )
}

// Previews

@StackScreenPreview
@Composable
private fun UserDetailPreview() = PreviewTheme {
    UserDetailScreen(
        UserDetailState(
            isLoading = false,
            user = previewUsers[1],
            canEdit = true,
            canEditRole = true,
            canRemove = true,
            visibleApps = VisibleApps(isLoading = false, apps = previewApps, selected = setOf("1")),
        ),
        isWriting = false,
        {},
        {},
        {},
        {},
        {},
        rememberStackSnackbarState(),
    )
}

internal val previewApps = listOf(
    AppModel("1", "Trailhead", "com.northwind.trailhead", accountId = "a"),
    AppModel("2", "Ledger", "com.northwind.ledger", accountId = "a"),
)
