package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.initials
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_expiry
import one.zerosixteen.stackconnect.core.resources.account_wide_permissions_reach_every_app
import one.zerosixteen.stackconnect.core.resources.add_app
import one.zerosixteen.stackconnect.core.resources.android_play_apps_hint
import one.zerosixteen.stackconnect.core.resources.android_play_saving
import one.zerosixteen.stackconnect.core.resources.android_play_user_not_found
import one.zerosixteen.stackconnect.core.resources.app_permissions_c656
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel_invitation
import one.zerosixteen.stackconnect.core.resources.google_returned_only_part_of_this_users_5be9
import one.zerosixteen.stackconnect.core.resources.loses_access_to
import one.zerosixteen.stackconnect.core.resources.loses_access_to_this_play_console
import one.zerosixteen.stackconnect.core.resources.no_app_access_yet
import one.zerosixteen.stackconnect.core.resources.no_app_specific_permissions_the_account
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.remove_access
import one.zerosixteen.stackconnect.core.resources.remove_user
import one.zerosixteen.stackconnect.core.resources.this_is_the_service_account_stackconnect_e958
import one.zerosixteen.stackconnect.feature.googleplay.common.EditBar
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

/** @param onBack `null` beside the list of people. */
@Composable
internal fun User(accountId: String, email: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<UserViewModel> { parametersOf(accountId, email) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    // Beside the list there is nothing to go back to: only the changes go.
    val back = rememberGuardedClose(viewModel.hasChanges) { if (onBack == null) viewModel.discard() else onBack() }
    var grant by remember { mutableStateOf<GrantRequest?>(null) }
    var grantToRemove by rememberSaveable { mutableStateOf<String?>(null) }
    var isRemoving by rememberSaveable { mutableStateOf(false) }
    FeatureScreen(viewModel, snackbar) {
        UserScreen(
            state,
            UserEdits(viewModel.permissions, viewModel.expiration, viewModel.now, viewModel.hasChanges, isWriting),
            snackbar,
            UserActions(
                onBack = if (onBack == null) null else back,
                onPermissions = viewModel::allow,
                onExpiration = viewModel::expireOn,
                onDiscard = viewModel::discard,
                onSave = viewModel::save,
                onOpenGrant = {
                    viewModel.tap(if (it == null) AnalyticsButton.ADD_APP else AnalyticsButton.EDIT_ACCESS)
                    viewModel.openGrant()
                    grant = GrantRequest(it)
                },
                onRemoveGrant = {
                    viewModel.tap(AnalyticsButton.REMOVE_APP_ACCESS)
                    grantToRemove = it.packageName
                },
                onRemove = {
                    viewModel.tap(AnalyticsButton.REMOVE)
                    isRemoving = true
                },
            ),
        )
        grant?.let { request ->
            GrantDialog(
                request,
                state.freeApps,
                state.apps,
                viewModel.permissions,
                { saved -> viewModel.saveGrant(saved) { grant = null } },
                request.grant?.let { { grantToRemove = it.packageName } },
                viewModel::tap,
                { grant = null },
                isWriting,
                state.grantFailure,
            )
        }
        grantToRemove?.let { packageName ->
            StackConfirmDialog(
                stringResource(Res.string.remove_access),
                stringResource(Res.string.loses_access_to, email, state.apps.named(packageName).name),
                stringResource(Res.string.remove),
                {
                    viewModel.removeGrant(packageName)
                    grantToRemove = null
                    grant = null
                },
                { grantToRemove = null },
                isDestructive = true,
            )
        }
        state.user?.takeIf { isRemoving }?.let { user ->
            RemoveUserDialog(
                user,
                {
                    isRemoving = false
                    viewModel.remove { onBack?.invoke() }
                },
                { isRemoving = false },
            )
        }
    }
}

/** Removing a person, or taking back an invitation. */
@Composable
internal fun RemoveUserDialog(user: GooglePlayUserModel, onConfirm: () -> Unit, onClose: () -> Unit) {
    val isInvited = user.accessState.isPendingInvitation
    StackConfirmDialog(
        stringResource(if (isInvited) Res.string.cancel_invitation else Res.string.remove_user),
        stringResource(Res.string.loses_access_to_this_play_console, user.email),
        stringResource(if (isInvited) Res.string.cancel_invitation else Res.string.remove),
        onConfirm,
        onClose,
        isDestructive = true,
    )
}

/** What is being changed, and not saved yet. */
@Immutable
internal data class UserEdits(
    val permissions: List<String>,
    val expiration: Instant?,
    val now: Instant,
    val hasChanges: Boolean = false,
    val isSaving: Boolean = false,
)

internal class UserActions(
    val onBack: (() -> Unit)? = {},
    val onPermissions: (List<String>) -> Unit = {},
    val onExpiration: (Instant?) -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onOpenGrant: (GooglePlayGrantModel?) -> Unit = {},
    val onRemoveGrant: (GooglePlayGrantModel) -> Unit = {},
    val onRemove: () -> Unit = {},
)

@Composable
internal fun UserScreen(state: UserState, edits: UserEdits, snackbar: StackSnackbarState, actions: UserActions) = StackScaffold(
    topBar = { StackTopAppBar(state.user?.displayName.orEmpty(), onBack = actions.onBack, scrollBehavior = it) },
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.android_play_saving).takeIf { edits.isSaving },
    bottomBar = { if (edits.hasChanges) EditBar(actions.onDiscard, actions.onSave, edits.isSaving) },
) { padding ->
    when {
        state.isLoading -> StackLoading(Modifier.padding(padding))
        state.user == null -> StackErrorState(stringResource(Res.string.android_play_user_not_found), Modifier.padding(padding))
        else -> UserSections(state, state.user, edits, actions, padding)
    }
}

@Composable
private fun UserSections(state: UserState, user: GooglePlayUserModel, edits: UserEdits, actions: UserActions, padding: PaddingValues) =
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        val canEdit = state.canEdit && !edits.isSaving
        StackFormColumn(padding) {
            val label = user.accessState.label
            StackPersonHeader(
                user.displayName,
                user.initials,
                subtitle = user.email.takeIf { it != user.displayName },
                badge = { StackStatusLabel(label.text.asString(), label.tone) },
            )
            state.partialText?.let { StackNoticeRow(it.asString()) }
            if (state.isSelf) StackNoticeRow(stringResource(Res.string.this_is_the_service_account_stackconnect_e958))
            Column {
                StackSectionHeader(stringResource(Res.string.access_expiry))
                ExpiryRows(edits.expiration, edits.now, actions.onExpiration, canEdit)
            }
            Column {
                AccountPermissions(edits.permissions, actions.onPermissions, canEdit && state.canEditAccount, isAdminLocked = state.isSelf)
                if (state.isScoped) StackSectionFooter(stringResource(Res.string.account_wide_permissions_reach_every_app))
            }
            if (GOOGLE_PLAY_ADMIN_PERMISSION !in edits.permissions || user.grants.isNotEmpty()) {
                Grants(state, user, edits.permissions, canEdit, actions)
            }
            if (state.canRemove) {
                val isInvited = user.accessState.isPendingInvitation
                StackButton(
                    stringResource(if (isInvited) Res.string.cancel_invitation else Res.string.remove_user),
                    actions.onRemove,
                    Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.OUTLINED,
                    enabled = !edits.isSaving,
                    isDestructive = true,
                )
            }
        }
    }

@Composable
private fun Grants(
    state: UserState,
    user: GooglePlayUserModel,
    permissions: List<String>,
    canEdit: Boolean,
    actions: UserActions,
) = Column {
    StackSectionHeader(stringResource(Res.string.app_permissions_c656, user.grants.size)) {
        if (canEdit && GOOGLE_PLAY_ADMIN_PERMISSION !in permissions) {
            StackButton(
                stringResource(Res.string.add_app),
                { actions.onOpenGrant(null) },
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.Add,
            )
        }
    }
    if (user.grants.isEmpty()) {
        StackSectionFooter(
            stringResource(
                if (permissions.isEmpty()) Res.string.no_app_access_yet else Res.string.no_app_specific_permissions_the_account,
            ),
        )
    } else {
        GrantRows(
            user.grants,
            state.apps,
            actions.onOpenGrant.takeIf { canEdit },
            actions.onRemoveGrant.takeIf { canEdit },
        )
        if (canEdit) StackSectionFooter(stringResource(Res.string.android_play_apps_hint))
    }
}

// Previews

internal val previewUser = GooglePlayUserModel(
    "omar.haddad@northwind.example",
    accessStateRaw = "ACCESS_GRANTED",
    developerAccountPermissions = listOf("CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL", "CAN_REPLY_TO_REVIEWS_GLOBAL"),
    grants = listOf(GooglePlayGrantModel("com.northwind.trailhead", listOf("CAN_MANAGE_PUBLIC_APKS", "CAN_MANAGE_TRACK_APKS"))),
)

@Composable
private fun PreviewPerson(state: UserState, hasChanges: Boolean = false) = PreviewTheme {
    UserScreen(
        state,
        UserEdits(state.user?.developerAccountPermissions.orEmpty(), null, Instant.fromEpochSeconds(1_770_000_000), hasChanges),
        rememberStackSnackbarState(),
        UserActions(),
    )
}

@StackScreenPreview
@Composable
private fun UserPreview() = PreviewPerson(
    UserState(false, previewUser, previewGrantApps, canEdit = true, canEditAccount = true, canRemove = true),
    hasChanges = true,
)

@StackScreenPreview
@Composable
private fun ReadOnlyUserPreview() = PreviewPerson(
    UserState(false, previewUser, previewGrantApps, partialText = UiText.of(Res.string.google_returned_only_part_of_this_users_5be9)),
)
