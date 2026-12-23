package one.zerosixteen.stackconnect.feature.accounts.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCollapsibleHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_expired
import one.zerosixteen.stackconnect.core.resources.accounts_8a7c
import one.zerosixteen.stackconnect.core.resources.add_account
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_this_bad8
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.clear_search
import one.zerosixteen.stackconnect.core.resources.connect_an_account
import one.zerosixteen.stackconnect.core.resources.connect_app_stores_analytics_and_code
import one.zerosixteen.stackconnect.core.resources.connect_your_accounts
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_account
import one.zerosixteen.stackconnect.core.resources.import_stackconnect_export_file
import one.zerosixteen.stackconnect.core.resources.imported
import one.zerosixteen.stackconnect.core.resources.no_accounts
import one.zerosixteen.stackconnect.core.resources.no_accounts_for
import one.zerosixteen.stackconnect.core.resources.no_accounts_yet_add_one_or_import_a_file
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.search_accounts
import one.zerosixteen.stackconnect.core.resources.search_by_account_name_store_or_how_its
import one.zerosixteen.stackconnect.core.resources.text_ce12
import one.zerosixteen.stackconnect.core.resources.the_account_has_expired_re_import_its_c160
import one.zerosixteen.stackconnect.feature.accounts.data.AccountStatus
import one.zerosixteen.stackconnect.feature.accounts.ui.AccountStatusBadge
import one.zerosixteen.stackconnect.feature.accounts.ui.connection
import one.zerosixteen.stackconnect.feature.accounts.ui.hasRole
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class AccountsActions(
    val onBack: () -> Unit = {},
    val onOpen: (AccountModel) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onToggle: (AccountGroup) -> Unit = {},
    /** Asks first. */
    val onAskDelete: () -> Unit = {},
    val onDelete: (AccountModel) -> Unit = {},
    val onReimport: () -> Unit = {},
    val onExpiredClosed: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

@Composable
internal fun AccountsScreen(state: AccountsState, actions: AccountsActions, modifier: Modifier = Modifier, selectedId: String? = null) {
    val list = rememberLazyListState()
    var deletedId by rememberSaveable { mutableStateOf<String?>(null) }
    val askDelete = { account: AccountModel ->
        actions.onAskDelete()
        deletedId = account.id
    }
    val isEmpty = state.groups.isEmpty()
    OnTabReselected { list.animateScrollToItem(0) }
    StackScaffold(
        topBar = { behavior ->
            StackLargeTopAppBar(
                stringResource(Res.string.accounts_8a7c),
                behavior,
                onBack = actions.onBack,
                menu = listOf(
                    listOfNotNull(
                        StackAction(
                            stringResource(Res.string.import_stackconnect_export_file),
                            StackIcons.Download,
                            onClick = actions.onImport,
                        ).takeIf { !isEmpty },
                    ),
                ).filter { it.isNotEmpty() },
            )
        },
        modifier = modifier,
        floatingActionButton = {
            // The empty list has its own button for it.
            if (!isEmpty) {
                StackFab(
                    stringResource(Res.string.add_account),
                    StackIcons.Add,
                    actions.onAdd,
                    isExtended = !list.canScrollBackward || list.lastScrolledBackward,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))
            isEmpty -> NoAccounts(state.showsFirstAccountCard, actions, Modifier.padding(padding))
            else -> AccountList(state, actions, askDelete, list, padding, selectedId)
        }
    }
    state.rows.map { it.account }.firstOrNull { it.id == deletedId }?.let { account ->
        DeleteAccountDialog(
            account.name,
            onDelete = {
                deletedId = null
                actions.onDelete(account)
            },
            onDismiss = {
                deletedId = null
                actions.onCancel()
            },
        )
    }
    state.expired?.let { account ->
        StackConfirmDialog(
            title = stringResource(Res.string.account_expired),
            message = stringResource(Res.string.the_account_has_expired_re_import_its_c160, account.name),
            confirmText = stringResource(Res.string.re_import_file),
            onConfirm = actions.onReimport,
            onDismiss = actions.onExpiredClosed,
        )
    }
}

@Composable
internal fun DeleteAccountDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.delete_account),
    message = stringResource(Res.string.are_you_sure_you_want_to_delete_this_bad8, name),
    confirmText = stringResource(Res.string.delete),
    onConfirm = onDelete,
    onDismiss = onDismiss,
    isDestructive = true,
)

@Composable
private fun NoAccounts(isInviting: Boolean, actions: AccountsActions, modifier: Modifier) {
    val importButton: @Composable ColumnScope.() -> Unit = {
        StackButton(
            stringResource(Res.string.import_stackconnect_export_file),
            actions.onImport,
            emphasis = ButtonEmphasis.TEXT,
        )
    }
    if (isInviting) {
        FirstAccountPrompt(actions.onAdd, modifier, importButton)
    } else {
        StackEmptyState(
            title = stringResource(Res.string.no_accounts),
            modifier = modifier,
            message = stringResource(Res.string.no_accounts_yet_add_one_or_import_a_file),
            icon = StackIcons.Link,
            actionText = stringResource(Res.string.add_account),
            onAction = actions.onAdd,
            extra = importButton,
        )
    }
}

/** What Home, Now and the list of accounts show before there is any account. */
@Composable
internal fun FirstAccountPrompt(onConnect: () -> Unit, modifier: Modifier = Modifier, extra: @Composable ColumnScope.() -> Unit = {}) =
    StackEmptyState(
        title = stringResource(Res.string.connect_your_accounts),
        modifier = modifier,
        message = stringResource(Res.string.connect_app_stores_analytics_and_code),
        icon = StackIcons.Link,
        actionText = stringResource(Res.string.connect_an_account),
        onAction = onConnect,
        extra = extra,
    )

@Composable
private fun AccountList(
    state: AccountsState,
    actions: AccountsActions,
    askDelete: (AccountModel) -> Unit,
    list: LazyListState,
    padding: PaddingValues,
    selectedId: String?,
) {
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
        item(key = "search", contentType = "search") { AccountSearch(state.rows, actions) }
        state.groups.forEach { (group, rows, isExpanded) ->
            item(key = group.id, contentType = "header") {
                StackCollapsibleHeader(group.title.asString(), rows.size, isExpanded, { actions.onToggle(group) })
            }
            if (isExpanded) {
                stackGroup(rows, key = { it.account.id }) { status, position ->
                    StackSwipeRow(
                        endAction = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) {
                            askDelete(status.account)
                        },
                    ) {
                        AccountRow(
                            status,
                            { actions.onOpen(status.account) },
                            position,
                            isSelected = selectedId?.let { it == status.account.id },
                            onDelete = { askDelete(status.account) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(
    status: AccountStatus,
    onOpen: () -> Unit,
    position: RowPosition? = null,
    isSelected: Boolean? = null,
    onDelete: (() -> Unit)? = null,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val account = status.account
    Box {
        StackRow(
            action = RowAction.Click(isSelected, onOpen),
            position = position,
            leading = { StackProviderTile(account.providerType, size = TILE, isDecorative = false) },
            supporting = { AccountDetails(status) },
            onLongClick = if (onDelete != null) ({ isMenuOpen = true }) else null,
            onLongClickLabel = stringResource(Res.string.android_more_options),
        ) { Text(account.name) }
        if (onDelete != null) {
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(
                    isMenuOpen,
                    onDismiss = { isMenuOpen = false },
                    listOf(
                        listOf(StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true, onClick = onDelete)),
                    ),
                )
            }
        }
    }
}

@Composable
private fun AccountDetails(status: AccountStatus) {
    val account = status.account
    val connection = account.connection.asString()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            if (account.role == AccountRole.UNSPECIFIED || !account.providerType.hasRole) {
                connection
            } else {
                stringResource(Res.string.text_ce12, connection, account.role.title.asString())
            },
        )
        if (account.origin == AccountOrigin.IMPORTED || status.issue != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (account.origin == AccountOrigin.IMPORTED) StackTag(stringResource(Res.string.imported))
                status.issue?.let { AccountStatusBadge(it) }
            }
        }
    }
}

@Composable
private fun AccountSearch(rows: List<AccountStatus>, actions: AccountsActions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_accounts)) { close ->
        val text = query.text.toString()
        // What a row shows can be searched, the group it is in too.
        val words = rows.associate { (account, _) ->
            account.id to listOf(
                account.name,
                account.providerType.style.name,
                AccountGroup.of(account.providerType)?.title?.asString(),
                account.connection.asString(),
            )
        }
        val found = StackSearch.filter(rows, text) { words.getValue(it.account.id) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_accounts_for, text),
                message = stringResource(Res.string.search_by_account_name_store_or_how_its),
                icon = StackIcons.Search,
                actionText = stringResource(Res.string.clear_search),
                onAction = { query.clearText() },
            )
        } else {
            LazyColumn {
                stackGroup(found, key = { it.account.id }) { status, _ ->
                    AccountRow(
                        status,
                        onOpen = {
                            close()
                            actions.onOpen(status.account)
                        },
                    )
                }
            }
        }
    }
}

private val TILE = 40.dp

/** The last row can scroll out from under the floating button. */
private val ROOM_FOR_BUTTON = Spacing.xxxl * 2

private fun previewStatus(
    id: String,
    name: String,
    provider: ProviderType,
    issue: AccountIssue? = null,
    origin: AccountOrigin = AccountOrigin.CREATED,
    method: AccountAuthMethod = AccountAuthMethod.KEY_FILE,
) = AccountStatus(
    AccountModel(id, name, provider, Instant.fromEpochSeconds(0), origin = origin, role = AccountRole.ADMIN, authMethod = method),
    issue,
)

private val previewGroups = listOf(
    AccountGroupRows(
        AccountGroup.APP_STORE_CONNECT,
        listOf(
            previewStatus("a", "Northwind Studio", ProviderType.APPLE),
            previewStatus("b", "Contoso", ProviderType.APPLE, AccountIssue.SHARE_EXPIRES_SOON, AccountOrigin.IMPORTED),
            previewStatus(
                "c",
                "Tailspin Toys",
                ProviderType.APPLE,
                AccountIssue.SIGN_IN_EXPIRED,
                method = AccountAuthMethod.APPLE_ID_SIGN_IN,
            ),
        ),
        isExpanded = true,
    ),
    AccountGroupRows(AccountGroup.FIREBASE, listOf(previewStatus("d", "Northwind Apps", ProviderType.FIREBASE)), isExpanded = false),
    AccountGroupRows(
        AccountGroup.CODE,
        listOf(previewStatus("e", "driftwood", ProviderType.GITHUB, method = AccountAuthMethod.ACCESS_TOKEN)),
        isExpanded = true,
    ),
)

@StackScreenPreview
@Composable
private fun AccountsPreview() = PreviewTheme { AccountsScreen(AccountsState(isLoading = false, previewGroups), AccountsActions()) }

@StackScreenPreview
@Composable
private fun FirstAccountPreview() =
    PreviewTheme { AccountsScreen(AccountsState(isLoading = false, showsFirstAccountCard = true), AccountsActions()) }

@StackScreenPreview
@Composable
private fun NoAccountsPreview() = PreviewTheme { AccountsScreen(AccountsState(isLoading = false), AccountsActions()) }
