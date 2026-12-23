package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.all_apps
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_remove_this
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel_invitation
import one.zerosixteen.stackconnect.core.resources.cancel_the_invitation_sent_to
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.invite_user
import one.zerosixteen.stackconnect.core.resources.no_users
import one.zerosixteen.stackconnect.core.resources.no_users_found_matching_the_selected
import one.zerosixteen.stackconnect.core.resources.pending
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.remove_user
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_email
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.users
import one.zerosixteen.stackconnect.core.resources.users_and_access
import one.zerosixteen.stackconnect.feature.appstoreteam.UserRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.FabSpace
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.initialsOf
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun UsersPanes(accountId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> Users(accountId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { UserDetail(accountId, id, onBack) } } },
        )
    } else {
        Users(accountId, navigator, onOpen = { navigator.open(UserRoute(accountId, it)) })
    }
}

@Composable
private fun Users(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<UsersViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        UsersScreen(
            state,
            UsersActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.USER)
                    onOpen(it)
                },
                onFilter = viewModel::filter,
                onInvite = viewModel::openInvite,
                onRemove = viewModel::askToRemove,
                onRefresh = viewModel::refresh,
            ),
            snackbar,
            selectedId = selectedId,
        )
        state.prompt?.let { RemoveUserDialog(it, viewModel::confirmRemoval, viewModel::closePrompt) }
        if (state.invites) ScreenScope { InviteUser(accountId, viewModel::closeInvite) }
    }
}

internal class UsersActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onFilter: (String?) -> Unit = {},
    val onInvite: () -> Unit = {},
    val onRemove: (UserModel) -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun UsersScreen(
    state: UsersState,
    actions: UsersActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.users_and_access),
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.busyId != null },
    floatingActionButton = {
        if (state.canInvite) StackFab(stringResource(Res.string.invite_user), StackIcons.Add, actions.onInvite)
    },
) { padding ->
    LoadedList(state.load, padding, actions.onRefresh, bottomSpace = FabSpace) {
        item(key = "search") { UserSearch(state.users, actions.onOpen) }
        item(key = "roles") {
            val names = UsersViewModel.roles.associateWith { UserRoles.name(it).asString() } +
                (null to stringResource(Res.string.all))
            StackFilterChips(listOf(null) + UsersViewModel.roles, state.role, { names[it].orEmpty() }, actions.onFilter)
        }
        if (state.shown.isEmpty()) {
            item(key = "empty") {
                StackEmptyState(
                    stringResource(Res.string.no_users),
                    message = stringResource(Res.string.no_users_found_matching_the_selected),
                    icon = StackIcons.Group,
                )
            }
        } else {
            item(key = "header") { StackSectionHeader("${stringResource(Res.string.users)} (${state.shown.size.formatted()})") }
        }
        stackGroup(state.shown, key = { it.id }) { user, position ->
            UserItem(
                user,
                position,
                isBusy = state.busyId == user.id,
                isSelected = selectedId?.let { it == user.id },
                canRemove = state.canRemove && !user.isAccountHolder,
                actions,
            )
        }
    }
}

@Composable
private fun UserItem(
    user: UserModel,
    position: RowPosition,
    isBusy: Boolean,
    isSelected: Boolean?,
    canRemove: Boolean,
    actions: UsersActions,
) {
    val remove = StackAction(stringResource(user.removalText), StackIcons.Delete, isDestructive = true) { actions.onRemove(user) }
    ActionRow(
        actions = listOf(remove).takeIf { canRemove && !isBusy }.orEmpty(),
        swipe = remove,
        action = RowAction.Click(isSelected) { actions.onOpen(user.id) },
        position = position,
        isBusy = isBusy,
        leading = { StackAvatar(user.initials) },
        supporting = { UserFacts(user) },
    ) { Text(user.displayName) }
}

@Composable
private fun UserFacts(user: UserModel) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    user.email?.takeIf { it != user.displayName }?.let { Text(it) }
    if (user.roles.isNotEmpty()) Text(user.roles.map { UserRoles.name(it).asString() }.joinToString(", "))
    UserBadge(user)
}

/** An invitation that waits, or the access to everything. */
@Composable
internal fun UserBadge(user: UserModel) = when {
    user.isPending -> StackStatusLabel(stringResource(Res.string.pending), StatusTone.WARNING)
    user.allAppsVisible -> StackTag(stringResource(Res.string.all_apps))
    else -> Unit
}

@Composable
private fun UserSearch(users: List<UserModel>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_name_or_email), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(users, text) { listOf(it.displayName, it.email) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { user ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(user.id)
                        },
                        leading = { StackAvatar(user.initials) },
                        supporting = { UserFacts(user) },
                    ) { Text(user.displayName) }
                }
            }
        }
    }
}

internal val UserModel.initials: String get() = initialsOf(firstName, lastName, email)

internal val UserModel.removalText: StringResource get() = if (isPending) Res.string.cancel_invitation else Res.string.remove_user

@Composable
internal fun RemoveUserDialog(user: UserModel, onConfirm: () -> Unit, onClose: () -> Unit) = if (user.isPending) {
    StackConfirmDialog(
        title = stringResource(Res.string.cancel_invitation),
        message = stringResource(Res.string.cancel_the_invitation_sent_to, user.email ?: user.displayName),
        confirmText = stringResource(Res.string.cancel_invitation),
        onConfirm = onConfirm,
        onDismiss = onClose,
        isDestructive = true,
        dismissText = stringResource(Res.string.close),
    )
} else {
    StackConfirmDialog(
        title = stringResource(Res.string.remove_user),
        message = stringResource(Res.string.are_you_sure_you_want_to_remove_this, user.displayName),
        confirmText = stringResource(Res.string.remove),
        onConfirm = onConfirm,
        onDismiss = onClose,
        isDestructive = true,
    )
}

// Previews

internal val previewUsers = listOf(
    UserModel("1", "Ana", "Souza", "ana@northwind.example", listOf("ACCOUNT_HOLDER", "ADMIN"), allAppsVisible = true),
    UserModel("2", "Leo", "Park", "leo@northwind.example", listOf("DEVELOPER", "CREATE_APPS"), provisioningAllowed = true),
    UserModel("3", "Mia", "Chen", "mia@northwind.example", listOf("MARKETING"), isPending = true),
)

@StackScreenPreview
@Composable
private fun UsersPreview() = PreviewTheme {
    UsersScreen(
        UsersState(LoadState(hasContent = true), previewUsers, canInvite = true, canRemove = true, busyId = "3"),
        UsersActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoUsersPreview() = PreviewTheme {
    UsersScreen(
        UsersState(LoadState(hasContent = true), previewUsers, role = "FINANCE"),
        UsersActions(),
        rememberStackSnackbarState(),
    )
}
