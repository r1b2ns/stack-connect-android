package one.zerosixteen.stackconnect.feature.accounts.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.call.save
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_name
import one.zerosixteen.stackconnect.core.resources.account_name_is_required
import one.zerosixteen.stackconnect.core.resources.all_apps
import one.zerosixteen.stackconnect.core.resources.android_choose_permissions
import one.zerosixteen.stackconnect.core.resources.android_date_in_past
import one.zerosixteen.stackconnect.core.resources.android_export_not_saved
import one.zerosixteen.stackconnect.core.resources.android_export_ready
import one.zerosixteen.stackconnect.core.resources.android_export_saved
import one.zerosixteen.stackconnect.core.resources.android_no_app_to_share
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.apps_permissions
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.choose_which_apps_the_recipient_can
import one.zerosixteen.stackconnect.core.resources.confirm_password
import one.zerosixteen.stackconnect.core.resources.copy_password
import one.zerosixteen.stackconnect.core.resources.encryption
import one.zerosixteen.stackconnect.core.resources.expiration
import one.zerosixteen.stackconnect.core.resources.expiration_date
import one.zerosixteen.stackconnect.core.resources.export_3664
import one.zerosixteen.stackconnect.core.resources.export_account
import one.zerosixteen.stackconnect.core.resources.export_failed
import one.zerosixteen.stackconnect.core.resources.export_successful
import one.zerosixteen.stackconnect.core.resources.exporting_an_account_is_a_convenient_way
import one.zerosixteen.stackconnect.core.resources.generate_strong_password
import one.zerosixteen.stackconnect.core.resources.no_apps_synced_yet_sync_this_account
import one.zerosixteen.stackconnect.core.resources.not_configured
import one.zerosixteen.stackconnect.core.resources.of_apps
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.passwords_do_not_match
import one.zerosixteen.stackconnect.core.resources.permissions_abcc
import one.zerosixteen.stackconnect.core.resources.set_expiration_date
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.share_access_with_your_team
import one.zerosixteen.stackconnect.core.resources.the_account_was_exported_successfully
import one.zerosixteen.stackconnect.core.resources.the_exported_file_will_be_encrypted_you
import one.zerosixteen.stackconnect.core.resources.the_password_was_copied_to_your
import one.zerosixteen.stackconnect.core.resources.use_at_least_characters_tip_tap_generate
import one.zerosixteen.stackconnect.core.resources.when_set_the_imported_account_will_stop
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberFileSaver
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberFileSharing
import one.zerosixteen.stackconnect.feature.accounts.ui.asDate
import one.zerosixteen.stackconnect.feature.accounts.ui.explanation
import one.zerosixteen.stackconnect.feature.accounts.ui.summary
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** Over the screen that opened it. [snackbar] of that screen would be behind it, so it has its own. */
@Composable
internal fun ExportAccount(viewModel: ExportAccountViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val scope = rememberCoroutineScope()

    fun say(text: StringResource) = scope.launch { snackbar.show(getString(text)) }

    val save = rememberFileSaver { isSaved -> say(if (isSaved) Res.string.android_export_saved else Res.string.android_export_not_saved) }
    val share = rememberFileSharing()
    ProtectedWindow()
    TrackedScreen(AnalyticsScreen.EXPORT_ACCOUNT) {
        val file = state.file
        StackFormDialog(
            title = stringResource(Res.string.export_account),
            onClose = {
                if (file == null) viewModel.tap(AnalyticsButton.CANCEL)
                onClose()
            },
            confirmText = stringResource(Res.string.export_3664).takeIf { file == null },
            onConfirm = viewModel::export,
            hasChanges = viewModel.hasChanges(state),
            isSaving = state.isExporting,
            snackbar = snackbar,
        ) { padding ->
            if (file != null) {
                Exported(
                    state.account?.name.orEmpty(),
                    onShare = share?.let { send ->
                        {
                            viewModel.tap(AnalyticsButton.SHARE)
                            scope.launch { if (!send(file)) say(Res.string.android_no_app_to_share) }
                        }
                    },
                    onSave = { save(file) },
                    Modifier.padding(padding),
                )
            } else {
                ExportForm(state, viewModel.fields, viewModel.actions(), padding)
            }
        }
        state.failure?.let {
            TrackErrorShown(it.toString(), AnalyticsErrorPresentation.FULL_SCREEN, AnalyticsErrorCategory.UNKNOWN)
            StackErrorDialog(stringResource(Res.string.export_failed), it.asString(), viewModel::onFailureClosed)
        }
    }
}

private fun ExportAccountViewModel.actions() = ExportActions(
    onPermissions = ::choosePermissions,
    onApps = ::chooseApps,
    onHasExpiration = ::setHasExpiration,
    onExpiration = ::setExpiration,
    onGenerate = ::generatePassword,
    onCopy = ::copyPassword,
    onTap = ::tap,
)

internal class ExportActions(
    val onPermissions: (AccountRuleResource, List<AccountPermission>?) -> Unit = { _, _ -> },
    val onApps: (Set<String>) -> Unit = {},
    val onHasExpiration: (Boolean) -> Unit = {},
    val onExpiration: (Long) -> Unit = {},
    val onGenerate: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

/** What to do with the file. The dialog stays until the user closes it: both can be done. */
@Composable
internal fun Exported(name: String, onShare: (() -> Unit)?, onSave: () -> Unit, modifier: Modifier = Modifier) = StackEmptyState(
    title = stringResource(Res.string.export_successful),
    modifier = modifier,
    message =
        stringResource(Res.string.the_account_was_exported_successfully, name) + "\n\n" + stringResource(Res.string.android_export_ready),
    icon = StackIcons.CheckCircleFilled,
) {
    if (onShare != null) StackButton(stringResource(Res.string.share), onShare, icon = StackIcons.Share)
    StackButton(
        stringResource(Res.string.android_save_to_device),
        onSave,
        emphasis = if (onShare == null) ButtonEmphasis.FILLED else ButtonEmphasis.TONAL,
        icon = StackIcons.Download,
    )
}

@Composable
internal fun ExportForm(state: ExportAccountState, fields: ExportFields, actions: ExportActions, padding: PaddingValues) {
    val account = state.account ?: return StackLoading(Modifier.padding(padding))
    var editing by rememberSaveable { mutableStateOf<AccountRuleResource?>(null) }
    var picksApps by rememberSaveable { mutableStateOf(false) }
    var picksDate by rememberSaveable { mutableStateOf(false) }
    val isEditable = !state.isExporting
    val scroll = rememberScrollState()
    var permissionsTop by remember { mutableIntStateOf(0) }
    var endTop by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.refusals) {
        // Not `bringIntoView`: behind the bar would count as visible.
        when {
            state.refusals == 0 -> Unit
            fields.name.text.isBlank() -> scroll.animateScrollTo(0)
            state.permissions.values.any { it == null } -> scroll.animateScrollTo(permissionsTop)
            else -> scroll.animateScrollTo(endTop)
        }
    }
    StackFormColumn(padding, scroll = scroll) {
        StackMessageCard(
            stringResource(Res.string.exporting_an_account_is_a_convenient_way),
            title = stringResource(Res.string.share_access_with_your_team),
            tone = StatusTone.INFO,
        )
        StackTextField(
            fields.name,
            stringResource(Res.string.account_name),
            errorText = stringResource(Res.string.account_name_is_required).takeIf { state.showsErrors && fields.name.text.isBlank() },
            enabled = isEditable,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        PermissionRows(
            state,
            account.providerType,
            isEditable,
            Modifier.onPlaced { permissionsTop = it.positionInParent().y.roundToInt() },
        ) {
            actions.onTap(AnalyticsButton.EDIT_PERMISSION)
            editing = it
        }
        AppsRow(state, isEditable) {
            actions.onTap(AnalyticsButton.SELECT_APPS)
            picksApps = true
        }
        Column(Modifier.onPlaced { endTop = it.positionInParent().y.roundToInt() }, Arrangement.spacedBy(Spacing.l)) {
            Encryption(state, fields, isEditable, actions)
            Expiration(state, isEditable, actions.onHasExpiration) { picksDate = true }
        }
    }
    editing?.let { resource ->
        PermissionPicker(
            resource,
            state.permissions[resource],
            onChosen = {
                actions.onPermissions(resource, it)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
    if (picksApps) {
        AppsPicker(
            state.apps,
            state.selectedApps,
            onChosen = {
                actions.onApps(it)
                picksApps = false
            },
            onDismiss = { picksApps = false },
        )
    }
    if (picksDate) {
        StackDateDialog(
            // The picker shows days of UTC.
            state.expiration
                .toJavaInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toEpochDay()
                .days.inWholeMilliseconds,
            onPick = {
                actions.onExpiration(it)
                picksDate = false
            },
            onDismiss = { picksDate = false },
        )
    }
}

@Composable
private fun PermissionRows(
    state: ExportAccountState,
    provider: ProviderType,
    isEditable: Boolean,
    modifier: Modifier,
    onEdit: (AccountRuleResource) -> Unit,
) =
    Column(modifier) {
        StackSectionHeader(stringResource(Res.string.permissions_abcc))
        val resources = state.permissions.keys.toList()
        resources.forEachIndexed { index, resource ->
            val chosen = state.permissions[resource]
            val isMissing = chosen == null && state.showsErrors
            StackListRow(
                resource.title().asString(),
                subtitle =
                    (chosen?.summary() ?: stringResource(Res.string.not_configured)) + "\n" + resource.explanation(provider).asString(),
                trailing = if (isMissing) {
                    { StackIcon(StackIcons.WarningFilled, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                } else {
                    null
                },
                onClick = { onEdit(resource) },
                enabled = isEditable,
                position = RowPosition(index, resources.size),
            )
        }
        if (state.showsErrors && state.permissions.values.any { it == null }) {
            FormError(stringResource(Res.string.android_choose_permissions))
        }
    }

/** For what is not a text field. */
@Composable
private fun FormError(text: String) = Text(
    text,
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.xs).semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.error,
    style = MaterialTheme.typography.bodySmall,
)

@Composable
private fun AppsRow(state: ExportAccountState, isEditable: Boolean, onPick: () -> Unit) = Column {
    val hasApps = state.apps.isNotEmpty()
    StackListRow(
        stringResource(Res.string.apps_permissions),
        subtitle = when {
            !hasApps -> stringResource(Res.string.no_apps_synced_yet_sync_this_account)
            state.selectedApps.isEmpty() -> stringResource(Res.string.all_apps)
            else -> stringResource(Res.string.of_apps, state.selectedApps.size, state.apps.size)
        },
        leading = { StackIcon(StackIcons.AppsFilled, contentDescription = null) },
        onClick = onPick,
        enabled = isEditable && hasApps,
        position = RowPosition(0, 1),
    )
    if (hasApps) StackSectionFooter(stringResource(Res.string.choose_which_apps_the_recipient_can))
}

@Composable
private fun Encryption(state: ExportAccountState, fields: ExportFields, isEditable: Boolean, actions: ExportActions) = Column {
    val problem = ExportAccountViewModel.passwordProblem(fields.password.text, fields.confirmation.text)
    val tooShort = stringResource(Res.string.use_at_least_characters_tip_tap_generate, ExportAccountViewModel.MINIMUM_PASSWORD)
    val note = when {
        problem == PasswordProblem.TOO_SHORT -> tooShort
        state.isPasswordCopied -> stringResource(Res.string.the_password_was_copied_to_your)
        else -> stringResource(Res.string.the_exported_file_will_be_encrypted_you)
    }
    StackSectionHeader(stringResource(Res.string.encryption))
    StackSecretField(
        fields.password,
        stringResource(Res.string.password),
        Modifier.semantics { contentType = ContentType.NewPassword },
        supportingText = note,
        errorText = tooShort.takeIf { state.showsErrors && problem == PasswordProblem.TOO_SHORT },
        enabled = isEditable,
        imeAction = ImeAction.Next,
    )
    StackSecretField(
        fields.confirmation,
        stringResource(Res.string.confirm_password),
        Modifier.padding(top = Spacing.betweenFields).semantics { contentType = ContentType.NewPassword },
        errorText = stringResource(Res.string.passwords_do_not_match)
            .takeIf { problem == PasswordProblem.DIFFERENT || (state.showsErrors && problem == PasswordProblem.NOT_CONFIRMED) },
        enabled = isEditable,
        imeAction = ImeAction.Done,
    )
    FlowRow(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackButton(
            stringResource(Res.string.generate_strong_password),
            actions.onGenerate,
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Key,
            enabled = isEditable,
        )
        if (fields.password.text.isNotEmpty()) {
            StackButton(
                stringResource(Res.string.copy_password),
                actions.onCopy,
                emphasis = ButtonEmphasis.TEXT,
                icon = if (state.isPasswordCopied) StackIcons.Check else StackIcons.ContentCopy,
                enabled = isEditable,
            )
        }
    }
}

@Composable
private fun Expiration(state: ExportAccountState, isEditable: Boolean, onChange: (Boolean) -> Unit, onPick: () -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.expiration))
    StackToggleRow(
        stringResource(Res.string.set_expiration_date),
        state.hasExpiration,
        onChange,
        enabled = isEditable,
        position = RowPosition(0, if (state.hasExpiration) 2 else 1),
    )
    if (state.hasExpiration) {
        StackListRow(
            stringResource(Res.string.expiration_date),
            subtitle = state.expiration.asDate(),
            trailing = { StackIcon(StackIcons.Edit, contentDescription = null, size = Sizes.iconSmall) },
            onClick = onPick,
            enabled = isEditable,
            position = RowPosition(1, 2),
        )
        if (state.showsErrors && state.isExpirationPast(Clock.System.now())) FormError(stringResource(Res.string.android_date_in_past))
    }
    StackSectionFooter(stringResource(Res.string.when_set_the_imported_account_will_stop))
}

private val previewState = ExportAccountState(
    account = AccountModel("a", "Northwind Studio", ProviderType.APPLE, Instant.fromEpochSeconds(1_780_000_000)),
    permissions = AccountRuleResource.of(ProviderType.APPLE).associateWith { listOf(AccountPermission.VIEW) },
    apps = listOf(ExportableApp("example.tide", "Tide Tables", null)),
    expiration = Instant.fromEpochSeconds(1_790_000_000),
    hasExpiration = true,
)

@StackScreenPreview
@Composable
private fun ExportPreview() = PreviewTheme { ExportForm(previewState, ExportFields(), ExportActions(), PaddingValues()) }

@StackScreenPreview
@Composable
private fun ExportedPreview() = PreviewTheme { Exported("Northwind Studio", onShare = {}, onSave = {}) }
