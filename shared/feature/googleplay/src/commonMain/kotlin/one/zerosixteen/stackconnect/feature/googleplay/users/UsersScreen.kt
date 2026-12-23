package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.initials
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_saving
import one.zerosixteen.stackconnect.core.resources.android_play_users_hint
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel_invitation
import one.zerosixteen.stackconnect.core.resources.developer_id
import one.zerosixteen.stackconnect.core.resources.enter_this_accounts_developer_id_once_to
import one.zerosixteen.stackconnect.core.resources.first_time_setup
import one.zerosixteen.stackconnect.core.resources.google_cant_tell_which_developer_account
import one.zerosixteen.stackconnect.core.resources.google_play_cant_resend_an_invitation
import one.zerosixteen.stackconnect.core.resources.google_play_found_no_developer_account
import one.zerosixteen.stackconnect.core.resources.manage_play_console_users
import one.zerosixteen.stackconnect.core.resources.no_users
import one.zerosixteen.stackconnect.core.resources.no_users_found_matching_the_selected
import one.zerosixteen.stackconnect.core.resources.remove_user
import one.zerosixteen.stackconnect.core.resources.resend
import one.zerosixteen.stackconnect.core.resources.resend_invitation
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_email
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.users_c589
import one.zerosixteen.stackconnect.feature.googleplay.common.FailureState
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.MenuRow
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.writes.question
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class UsersActions(
    val onOpen: (UserRow) -> Unit = {},
    val onRemove: (UserRow) -> Unit = {},
    val onResend: (UserRow) -> Unit = {},
    val onSaveDeveloperId: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

private enum class Question { REMOVE, RESEND }

/** The people of the account, below the bar and the tabs of the screen. @param selected the one open beside the list. */
@Composable
internal fun UsersTab(viewModel: UsersViewModel, padding: PaddingValues, selected: String?, onOpen: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var asked by remember { mutableStateOf<Pair<Question, UserRow>?>(null) }
    UsersContent(
        state,
        viewModel.developerId,
        UsersActions(
            onOpen = {
                viewModel.tap(AnalyticsButton.USER)
                onOpen(it.email)
            },
            onRemove = { row ->
                viewModel.tap(AnalyticsButton.REMOVE)
                viewModel.refuses(PlayUsersAccess::refusalToRemove, row) { asked = Question.REMOVE to row }
            },
            onResend = { row ->
                viewModel.tap(AnalyticsButton.RESEND_INVITE)
                viewModel.refuses(PlayUsersAccess::refusalToResend, row) { asked = Question.RESEND to row }
            },
            onSaveDeveloperId = viewModel::saveDeveloperId,
            onRefresh = viewModel::refresh,
            onTap = viewModel::tap,
        ),
        padding,
        selected,
    )
    asked?.let { (question, row) ->
        when (question) {
            Question.REMOVE -> RemoveUserDialog(
                row.user,
                {
                    asked = null
                    viewModel.remove(row)
                },
                { asked = null },
            )

            Question.RESEND -> StackConfirmDialog(
                stringResource(Res.string.resend_invitation),
                stringResource(Res.string.google_play_cant_resend_an_invitation, row.email),
                stringResource(Res.string.resend),
                {
                    asked = null
                    viewModel.resend(row)
                },
                { asked = null },
            )
        }
    }
}

@Composable
internal fun UsersContent(
    state: UsersState,
    developerId: TextFieldState,
    actions: UsersActions,
    padding: PaddingValues,
    selected: String? = null,
) = when {
    state.developerId != null -> DeveloperIdForm(state.developerId, developerId, actions, padding)

    state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

    state.users.isEmpty() && state.failure != null -> FailureState(
        state.failure,
        actions.onRefresh,
        Modifier.padding(padding),
        actions.onTap,
    )

    state.users.isEmpty() -> StackEmptyState(stringResource(Res.string.no_users), Modifier.padding(padding), icon = StackIcons.Group)

    else -> StackPullToRefresh(state.isSyncing, actions.onRefresh) { People(state, actions, padding, selected) }
}

@Composable
private fun People(state: UsersState, actions: UsersActions, padding: PaddingValues, selected: String?) {
    var filter by rememberSaveable { mutableStateOf(UserFilter.ALL) }
    val shown = state.users.filter { filter.shows(it.user) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = FAB_SPACE)) {
        item(key = "search") { UserSearch(state.users, actions.onOpen) }
        item(key = "filters") {
            val titles = UserFilter.entries.associateWith { stringResource(it.title) }
            StackFilterChips(
                UserFilter.entries,
                filter,
                titles::getValue,
                {
                    actions.onTap(AnalyticsButton.FILTER)
                    filter = it
                },
            )
        }
        state.failure?.let { failure ->
            item(key = "failure") {
                InlineFailure(
                    failure,
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                    actions.onRefresh,
                    actions.onTap,
                )
            }
        }
        item(key = "header") { StackSectionHeader(stringResource(Res.string.users_c589, shown.size)) }
        if (shown.isEmpty()) {
            item(key = "none") { StackPlaceholderRow(stringResource(Res.string.no_users_found_matching_the_selected)) }
        }
        stackGroup(shown, key = UserRow::email) { row, position ->
            UserItem(row, position, actions, selected?.let { row.user.matches(it) })
        }
        item(key = "footer") { StackSectionFooter(stringResource(Res.string.android_play_users_hint)) }
    }
}

/** The last row scrolls above the button that invites. */
private val FAB_SPACE = 88.dp

@Composable
private fun UserItem(row: UserRow, position: RowPosition, actions: UsersActions, isSelected: Boolean?) {
    val isInvited = row.user.accessState.isPendingInvitation
    MenuRow(
        row.user.displayName,
        listOf(
            listOfNotNull(
                StackAction(
                    stringResource(if (isInvited) Res.string.cancel_invitation else Res.string.remove_user),
                    StackIcons.Delete,
                    isDestructive = true,
                ) { actions.onRemove(row) }.takeIf { row.canRemove },
            ),
        ),
        position = position,
        action = RowAction.Click(isSelected) { actions.onOpen(row) },
        leading = { StackAvatar(row.user.initials) },
        trailing = {
            if (row.isBusy) StackProgress(stringResource(Res.string.android_play_saving))
        },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                if (row.user.displayName != row.email) Text(row.email)
                // "2 apps" alone is what the badge says.
                if (row.access.singleOrNull() != row.badge?.text) Text(row.access.map { it.asString() }.joinToString(" · "))
                row.badge?.let { StackStatusLabel(it.text.asString(), it.tone) }
                if (row.canResend) {
                    StackButton(
                        stringResource(Res.string.resend_invitation),
                        { actions.onResend(row) },
                        emphasis = ButtonEmphasis.TEXT,
                        enabled = !row.isBusy,
                    )
                }
            }
        },
        enabled = !row.isBusy,
    )
}

@Composable
private fun UserSearch(users: List<UserRow>, onOpen: (UserRow) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_name_or_email), Modifier.padding(vertical = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(users, text) { listOf(it.user.displayName, it.email) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = UserRow::email) { row ->
                    StackPersonRow(
                        row.user.displayName,
                        row.user.initials,
                        subtitle = row.email,
                        badge = row.badge?.let { { StackStatusLabel(it.text.asString(), it.tone) } },
                        onClick = {
                            close()
                            onOpen(row)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeveloperIdForm(state: DeveloperIdState, field: TextFieldState, actions: UsersActions, padding: PaddingValues) =
    StackFormColumn(padding) {
        if (state.failure == null) {
            StackStepHeader(
                stringResource(Res.string.manage_play_console_users),
                eyebrow = stringResource(Res.string.first_time_setup),
                message = stringResource(Res.string.enter_this_accounts_developer_id_once_to),
            )
        } else {
            InlineFailure(state.failure, onRetry = actions.onRefresh, onTap = actions.onTap)
        }
        StackTextField(
            field,
            stringResource(Res.string.developer_id),
            supportingText = state.hint?.asString(),
            errorText = state.fieldError?.asString(),
            placeholder = "4829103756618820931",
            enabled = !state.isBusy,
            maxLines = 3,
            // Not a keyboard for numbers: a whole address can be pasted.
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            onImeAction = actions.onSaveDeveloperId,
        )
        StackButton(
            stringResource(Res.string.save),
            actions.onSaveDeveloperId,
            Modifier.fillMaxWidth(),
            size = ButtonSize.MEDIUM,
            isBusy = state.isBusy,
        )
    }

// Previews

private val previewRights = PlayUsersAccess(
    AccountModel("play", "Northwind Play", ProviderType.GOOGLE_PLAY, createdAt = Instant.fromEpochSeconds(1_770_000_000)),
    ownEmail = null,
)

private val previewUsers = listOf(
    GooglePlayUserModel(
        "dana.whitfield@northwind.example",
        accessStateRaw = "ACCESS_GRANTED",
        developerAccountPermissions = listOf(GOOGLE_PLAY_ADMIN_PERMISSION),
    ),
    previewUser,
    GooglePlayUserModel("joana@northwind.example", accessStateRaw = "INVITATION_EXPIRED"),
    GooglePlayUserModel("ci-publisher@northwind-labs.iam.example", accessStateRaw = "ACCESS_GRANTED"),
).inOrder().map { it.toRow(previewRights) }

@StackScreenPreview
@Composable
private fun UsersPreview() = PreviewTheme {
    UsersContent(UsersState(false, users = previewUsers, canInvite = true), TextFieldState(), UsersActions(), PaddingValues())
}

@StackScreenPreview
@Composable
private fun DeveloperIdPreview() = PreviewTheme {
    UsersContent(
        UsersState(developerId = DeveloperIdState(hint = UiText.of(Res.string.google_cant_tell_which_developer_account))),
        TextFieldState(),
        UsersActions(),
        PaddingValues(),
    )
}

@StackScreenPreview
@Composable
private fun RefusedDeveloperIdPreview() = PreviewTheme {
    UsersContent(
        UsersState(
            developerId = DeveloperIdState(
                PlayFailure(UiText.of(Res.string.google_play_found_no_developer_account)),
                UiText.of(Res.string.the_developer_id_must_be_the_number_from),
            ),
        ),
        TextFieldState("12ab"),
        UsersActions(),
        PaddingValues(),
    )
}
