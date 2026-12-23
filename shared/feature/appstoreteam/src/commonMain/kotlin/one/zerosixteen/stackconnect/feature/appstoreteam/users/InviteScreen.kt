package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.ChoiceError
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.KeepsDrafts
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access
import one.zerosixteen.stackconnect.core.resources.access_to_all_apps
import one.zerosixteen.stackconnect.core.resources.additional_resources
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.control_whether_this_user_can_see_all
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.first_name
import one.zerosixteen.stackconnect.core.resources.invite_user
import one.zerosixteen.stackconnect.core.resources.last_name
import one.zerosixteen.stackconnect.core.resources.primary_role
import one.zerosixteen.stackconnect.core.resources.provisioning_allowed
import one.zerosixteen.stackconnect.core.resources.send_invite
import one.zerosixteen.stackconnect.core.resources.user_information
import one.zerosixteen.stackconnect.feature.appstoreteam.common.PersonField
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onClose gets whether the invitation was sent. */
@Composable
internal fun InviteUser(accountId: String, onClose: (Boolean) -> Unit) {
    val viewModel = koinViewModel<InviteViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsDrafts(viewModel.email, viewModel.firstName, viewModel.lastName)
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        InviteScreen(
            state,
            InviteFields(viewModel.email, viewModel.firstName, viewModel.lastName),
            isSending,
            onPick = viewModel::pick,
            onChange = viewModel::change,
            onSend = viewModel::send,
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose(false)
            },
        )
    }
}

internal class InviteFields(val email: DraftField, val firstName: DraftField, val lastName: DraftField) {
    val hasChanges: Boolean get() = listOf(email, firstName, lastName).any { it.isChanged }
}

@Composable
internal fun InviteScreen(
    state: InviteState,
    fields: InviteFields,
    isSending: Boolean,
    onPick: (String) -> Unit,
    onChange: ((AccessDraft) -> AccessDraft) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.invite_user),
    onClose,
    stringResource(Res.string.send_invite),
    onSend,
    hasChanges = fields.hasChanges || state.draft.role != null,
    isSaving = isSending,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        StackSectionHeader(stringResource(Res.string.user_information))
        PersonField(fields.email, Res.string.email, isSending, KeyboardType.Email, ContentType.EmailAddress)
        PersonField(fields.firstName, Res.string.first_name, isSending)
        PersonField(fields.lastName, Res.string.last_name, isSending, imeAction = ImeAction.Done)
        StackSectionHeader(stringResource(Res.string.primary_role))
        CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
            RoleRows(state.draft.role, onPick, !isSending)
            state.roleError?.let { ChoiceError(it) }
            AccessRows(state.draft, onChange, !isSending)
        }
        StackSectionFooter(stringResource(Res.string.control_whether_this_user_can_see_all))
    }
}

/** The main roles, one of them chosen, each with what it allows. */
@Composable
internal fun RoleRows(selected: String?, onPick: (String) -> Unit, enabled: Boolean) = Column(Modifier.selectableGroup()) {
    UserRoles.assignable.forEachIndexed { index, role ->
        StackRadioRow(
            UserRoles.name(role).asString(),
            role == selected,
            { onPick(role) },
            subtitle = UserRoles.description(role).asString(),
            enabled = enabled,
            position = RowPosition(index, UserRoles.assignable.size),
        )
    }
}

/** The extras the role allows, and what the person sees. */
@Composable
internal fun AccessRows(draft: AccessDraft, onChange: ((AccessDraft) -> AccessDraft) -> Unit, enabled: Boolean) {
    if (draft.possibleAddOns.isNotEmpty()) {
        StackSectionHeader(stringResource(Res.string.additional_resources))
        draft.possibleAddOns.forEachIndexed { index, addOn ->
            StackToggleRow(
                UserRoles.name(addOn).asString(),
                addOn in draft.addOns,
                { onChange { it.toggle(addOn) } },
                subtitle = UserRoles.description(addOn).asString(),
                enabled = enabled,
                position = RowPosition(index, draft.possibleAddOns.size),
            )
        }
    }
    StackSectionHeader(stringResource(Res.string.access))
    val count = if (draft.canAllowProvisioning) 2 else 1
    StackToggleRow(
        stringResource(Res.string.access_to_all_apps),
        draft.seesAllApps,
        { isOn -> onChange { it.copy(seesAllApps = isOn) } },
        enabled = enabled,
        position = RowPosition(0, count),
    )
    if (draft.canAllowProvisioning) {
        StackToggleRow(
            stringResource(Res.string.provisioning_allowed),
            draft.isProvisioningAllowed,
            { isOn -> onChange { it.copy(isProvisioningAllowed = isOn) } },
            enabled = enabled,
            position = RowPosition(1, count),
        )
    }
}

@StackScreenPreview
@Composable
private fun InvitePreview() = PreviewTheme {
    InviteScreen(
        InviteState(AccessDraft("DEVELOPER", setOf("CREATE_APPS")), error = UiText.Plain("A user with this email already exists.")),
        InviteFields(DraftField("leo@northwind.example"), DraftField("Leo"), DraftField("Park")),
        isSending = false,
        {},
        {},
        {},
        {},
    )
}
