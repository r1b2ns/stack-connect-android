package one.zerosixteen.stackconnect.feature.accounts.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.providers.AccountFeature
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.account_detail_from_backup
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.android_account_gone
import one.zerosixteen.stackconnect.core.resources.app_store_alerts_and_revenue
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bundle_ids_and_their_capabilities
import one.zerosixteen.stackconnect.core.resources.certificates
import one.zerosixteen.stackconnect.core.resources.connected
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.credentials
import one.zerosixteen.stackconnect.core.resources.delete_account
import one.zerosixteen.stackconnect.core.resources.developer_id
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.expiration_date
import one.zerosixteen.stackconnect.core.resources.export_account
import one.zerosixteen.stackconnect.core.resources.identifiers
import one.zerosixteen.stackconnect.core.resources.keys_and_tokens_saved_in_the_keychain
import one.zerosixteen.stackconnect.core.resources.live_ci_runs_and_alerts
import one.zerosixteen.stackconnect.core.resources.name_role_and_permissions
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.origin
import one.zerosixteen.stackconnect.core.resources.profiles
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.provisioning_profiles_for_this_account
import one.zerosixteen.stackconnect.core.resources.push_notifications
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.registered_devices_for_testing
import one.zerosixteen.stackconnect.core.resources.remove_this_account_and_all_its_data
import one.zerosixteen.stackconnect.core.resources.revenue_release_and_rollout_alerts
import one.zerosixteen.stackconnect.core.resources.role
import one.zerosixteen.stackconnect.core.resources.share_credentials_and_rules_with_others
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.signing_certificates_for_this_account
import one.zerosixteen.stackconnect.core.resources.update_token
import one.zerosixteen.stackconnect.feature.accounts.list.DeleteAccountDialog
import one.zerosixteen.stackconnect.feature.accounts.ui.AccountStatusBadge
import one.zerosixteen.stackconnect.feature.accounts.ui.asDateAndTime
import one.zerosixteen.stackconnect.feature.accounts.ui.connection
import one.zerosixteen.stackconnect.feature.accounts.ui.hasRole
import one.zerosixteen.stackconnect.feature.accounts.ui.message
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Where the rows lead. */
internal enum class AccountPlace(val button: AnalyticsButton) {
    CERTIFICATES(AnalyticsButton.CERTIFICATES),
    IDENTIFIERS(AnalyticsButton.IDENTIFIERS),
    DEVICES(AnalyticsButton.DEVICES),
    PROFILES(AnalyticsButton.PROFILES),
    SETTINGS(AnalyticsButton.EDIT),
    CREDENTIALS(AnalyticsButton.ACCOUNT_CREDENTIALS),
    PUSH(AnalyticsButton.ACCOUNT_PUSH_SETTINGS),
    EXPORT(AnalyticsButton.EXPORT),
}

internal class AccountDetailActions(
    val onBack: (() -> Unit)? = {},
    val onOpen: (AccountPlace) -> Unit = {},
    val onRepair: (Repair) -> Unit = {},
    val onAskDelete: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

@Composable
internal fun AccountDetailScreen(state: AccountDetailState, actions: AccountDetailActions) {
    var asksDelete by rememberSaveable { mutableStateOf(false) }
    val account = state.account
    StackScaffold(topBar = { StackTopAppBar(account?.name.orEmpty(), onBack = actions.onBack, scrollBehavior = it) }) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            account == null -> StackErrorState(stringResource(Res.string.android_account_gone), Modifier.padding(padding))

            else -> StackFormColumn(padding) {
                StatusCard(account, state, actions.onRepair)
                Facts(account)
                if (state.showsProvisioning) Places(provisioning, actions.onOpen)
                Places(managing(account.providerType, LocalHasPush.current), actions.onOpen)
                ShareAndDelete(
                    state.exportDenial,
                    onExport = { actions.onOpen(AccountPlace.EXPORT) },
                    onDelete = {
                        actions.onAskDelete()
                        asksDelete = true
                    },
                )
            }
        }
    }
    if (asksDelete && account != null) {
        DeleteAccountDialog(
            account.name,
            onDelete = {
                asksDelete = false
                actions.onDelete()
            },
            onDismiss = {
                asksDelete = false
                actions.onCancel()
            },
        )
    }
}

@Composable
private fun StatusCard(account: AccountModel, state: AccountDetailState, onRepair: (Repair) -> Unit) = StackCard {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
        StackProviderTile(account.providerType, size = Sizes.iconHero)
        Column(Modifier.weight(1f)) {
            Text(account.name, style = MaterialTheme.typography.titleLarge)
            Text(account.providerType.style.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    FlowRow(
        Modifier.padding(top = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (state.isFromBackup) StackStatusLabel(stringResource(Res.string.account_detail_from_backup), StatusTone.INFO)
        if (state.issue == null) {
            StackStatusLabel(stringResource(Res.string.connected), StatusTone.SUCCESS, icon = StackIcons.CheckCircleFilled)
        } else {
            AccountStatusBadge(state.issues)
        }
    }
    state.issues.forEach {
        Text(
            it.message.asString(),
            Modifier.padding(top = Spacing.m),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    state.repair?.let { repair ->
        // A token that works can be replaced too, but nothing asks for it.
        val isNeeded = state.issue?.isDisconnected == true
        StackButton(
            stringResource(repair.title),
            { onRepair(repair) },
            Modifier.padding(top = Spacing.m),
            emphasis = if (isNeeded) ButtonEmphasis.FILLED else ButtonEmphasis.TONAL,
            icon = repair.icon,
        )
    }
}

private val Repair.title: StringResource
    get() = when (this) {
        Repair.SIGN_IN -> Res.string.sign_in_again
        Repair.REIMPORT -> Res.string.re_import_file
        Repair.UPDATE_TOKEN -> Res.string.update_token
    }

private val Repair.icon: DrawableResource
    get() = when (this) {
        Repair.SIGN_IN -> StackIcons.Refresh
        Repair.REIMPORT -> StackIcons.Download
        Repair.UPDATE_TOKEN -> StackIcons.Key
    }

@Composable
private fun Facts(account: AccountModel) {
    val rows = listOfNotNull(
        Res.string.provider to account.providerType.style.name,
        Res.string.connection to account.connection.asString(),
        (Res.string.role to account.role.title.asString()).takeIf {
            account.role != AccountRole.UNSPECIFIED && account.providerType.hasRole
        },
        Res.string.origin to account.origin.title.asString(),
        Res.string.created to account.createdAt.asDateAndTime(),
        account.expirationDate?.let { Res.string.expiration_date to it.asDateAndTime() },
        (Res.string.developer_id to (account.googlePlayDeveloperId ?: stringResource(Res.string.not_set)))
            .takeIf { account.providerType == ProviderType.GOOGLE_PLAY },
    )
    Column {
        StackSectionHeader(stringResource(Res.string.account))
        rows.forEachIndexed { index, (title, value) ->
            StackListRow(stringResource(title), value = value, position = RowPosition(index, rows.size))
        }
    }
}

private class PlaceRow(val place: AccountPlace, val icon: DrawableResource, val title: StringResource, val subtitle: StringResource)

private val provisioning = listOf(
    PlaceRow(
        AccountPlace.CERTIFICATES,
        StackIcons.ShieldLock,
        Res.string.certificates,
        Res.string.signing_certificates_for_this_account,
    ),
    PlaceRow(AccountPlace.IDENTIFIERS, StackIcons.AppsFilled, Res.string.identifiers, Res.string.bundle_ids_and_their_capabilities),
    PlaceRow(AccountPlace.DEVICES, StackIcons.Smartphone, Res.string.devices, Res.string.registered_devices_for_testing),
    PlaceRow(AccountPlace.PROFILES, StackIcons.VerifiedUser, Res.string.profiles, Res.string.provisioning_profiles_for_this_account),
)

private fun managing(provider: ProviderType, hasPush: Boolean): List<PlaceRow> {
    val push = when (provider) {
        ProviderType.APPLE -> Res.string.app_store_alerts_and_revenue
        ProviderType.GOOGLE_PLAY -> Res.string.revenue_release_and_rollout_alerts
        ProviderType.FIREBASE, ProviderType.UNKNOWN -> null
        else -> Res.string.live_ci_runs_and_alerts
    }
    return listOfNotNull(
        PlaceRow(AccountPlace.SETTINGS, StackIcons.Tune, Res.string.account_settings, Res.string.name_role_and_permissions),
        PlaceRow(AccountPlace.CREDENTIALS, StackIcons.Key, Res.string.credentials, Res.string.keys_and_tokens_saved_in_the_keychain),
        push?.takeIf { hasPush }?.let { PlaceRow(AccountPlace.PUSH, StackIcons.NotificationsFilled, Res.string.push_notifications, it) },
    )
}

@Composable
private fun Places(rows: List<PlaceRow>, onOpen: (AccountPlace) -> Unit) = Column {
    rows.forEachIndexed { index, row ->
        StackListRow(
            stringResource(row.title),
            subtitle = stringResource(row.subtitle),
            leading = { StackIcon(row.icon, contentDescription = null) },
            onClick = { onOpen(row.place) },
            position = RowPosition(index, rows.size),
        )
    }
}

@Composable
private fun ShareAndDelete(denial: UiText?, onExport: () -> Unit, onDelete: () -> Unit) = Column {
    ExportRow(denial, onExport)
    StackListRow(
        stringResource(Res.string.delete_account),
        subtitle = stringResource(Res.string.remove_this_account_and_all_its_data),
        leading = { StackIcon(StackIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        onClick = onDelete,
        position = RowPosition(1, 2),
    )
}

/** Says why when the account cannot be shared. */
@Composable
internal fun ExportRow(denial: UiText?, onExport: () -> Unit, position: RowPosition = RowPosition(0, 2)) = StackListRow(
    stringResource(Res.string.export_account),
    subtitle = denial?.asString() ?: stringResource(Res.string.share_credentials_and_rules_with_others),
    leading = { StackIcon(StackIcons.Share, contentDescription = null) },
    onClick = onExport,
    enabled = denial == null,
    position = position,
)

private val previewAccount = AccountModel(
    "a",
    "Northwind Studio",
    ProviderType.APPLE,
    Instant.fromEpochSeconds(1_780_000_000),
    role = AccountRole.ADMIN,
)

@StackScreenPreview
@Composable
private fun DetailPreview() = PreviewTheme {
    AccountDetailScreen(AccountDetailState(isLoading = false, previewAccount, showsProvisioning = true), AccountDetailActions())
}

@StackScreenPreview
@Composable
private fun ExpiredDetailPreview() = PreviewTheme {
    val account = previewAccount.copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)
    AccountDetailScreen(
        AccountDetailState(
            isLoading = false,
            account,
            listOf(AccountIssue.SIGN_IN_EXPIRED),
            Repair.SIGN_IN,
            exportDenial = AccountFeature.EXPORT.denial(account),
        ),
        AccountDetailActions(),
    )
}
