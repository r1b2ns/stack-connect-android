package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app
import one.zerosixteen.stackconnect.core.resources.app_permissions
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.every_app_of_this_account_already_has
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.no_permissions
import one.zerosixteen.stackconnect.core.resources.pick_one_app_its_permissions_apply_to
import one.zerosixteen.stackconnect.core.resources.remove_access
import one.zerosixteen.stackconnect.core.resources.remove_access_to_this_app
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_package
import one.zerosixteen.stackconnect.core.resources.turn_on_at_least_one_permission_for_this
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.MenuRow
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import org.jetbrains.compose.resources.stringResource

/** What someone may do with one app. @param grant `null` to pick the app first. */
@Immutable
internal data class GrantRequest(val grant: GooglePlayGrantModel? = null)

/** An app that can be picked, or that has a grant. */
@Immutable
internal data class GrantApp(val packageName: String, val name: String, val iconUrl: String? = null)

internal fun GooglePlayAppItem.toGrantApp() = GrantApp(packageName, title?.ifBlank { null } ?: packageName, iconUrl)

/** The name of an app that is not in the list is its package. */
internal fun List<GrantApp>.named(packageName: String): GrantApp =
    firstOrNull { it.packageName == packageName } ?: GrantApp(packageName, packageName)

/**
 * The permissions of one app.
 *
 * @param apps the ones without a grant yet, to pick from.
 * @param accountValues what the person has for all apps.
 * @param onRemove `null` for a grant that is not saved yet, or that may not be removed.
 */
@Composable
internal fun GrantDialog(
    request: GrantRequest,
    apps: List<GrantApp>,
    allApps: List<GrantApp>,
    accountValues: List<String>,
    onSave: (GooglePlayGrantModel) -> Unit,
    onRemove: (() -> Unit)?,
    onTap: (AnalyticsButton) -> Unit,
    onClose: () -> Unit,
    isSaving: Boolean = false,
    failure: PlayFailure? = null,
) = TrackedScreen(AnalyticsScreen.GOOGLE_PLAY_APP_PERMISSIONS) {
    val first = request.grant
    var packageName by rememberSaveable { mutableStateOf(first?.packageName) }
    var values by rememberSaveable { mutableStateOf(first?.appLevelPermissions.orEmpty()) }
    var isMissing by rememberSaveable { mutableStateOf(false) }
    val picked = packageName
    val cancel = {
        onTap(AnalyticsButton.CANCEL)
        onClose()
    }
    if (picked == null) {
        AppPicker(
            apps,
            {
                onTap(AnalyticsButton.SELECT)
                packageName = it
            },
            cancel,
        )
        return@TrackedScreen
    }
    StackFormDialog(
        stringResource(Res.string.app_permissions),
        // An app that was only picked: the list comes back.
        onClose = {
            if (first == null) {
                packageName = null
                values = emptyList()
                isMissing = false
            } else {
                cancel()
            }
        },
        stringResource(Res.string.save),
        onConfirm = {
            onTap(AnalyticsButton.SAVE)
            isMissing = values.isEmpty()
            if (!isMissing) onSave(GooglePlayGrantModel(picked, PlayPermissionCatalog.normalized(values, PlayPermissionLevel.APP)))
        },
        hasChanges = values.toSet() != first?.appLevelPermissions.orEmpty().toSet(),
        isSaving = isSaving,
        isNested = first == null,
    ) { padding ->
        CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
            StackFormColumn(padding) {
                failure?.let { InlineFailure(it, onTap = onTap) }
                if (isMissing) StackInlineError(stringResource(Res.string.turn_on_at_least_one_permission_for_this))
                val app = allApps.named(picked)
                StackListRow(
                    app.name,
                    subtitle = app.packageName.takeIf { it != app.name },
                    leading = { StackAppIcon(app.iconUrl) },
                    position = RowPosition(0, 1),
                )
                AppPermissions(
                    values,
                    accountValues,
                    {
                        values = it
                        isMissing = false
                    },
                    isEnabled = !isSaving,
                )
                onRemove?.let {
                    StackButton(
                        stringResource(Res.string.remove_access_to_this_app),
                        it,
                        Modifier.fillMaxWidth(),
                        emphasis = ButtonEmphasis.OUTLINED,
                        icon = StackIcons.Delete,
                        enabled = !isSaving,
                        isDestructive = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppPicker(apps: List<GrantApp>, onPick: (String) -> Unit, onClose: () -> Unit) = StackFormDialog(
    stringResource(Res.string.app),
    onClose,
    confirmText = null,
    onConfirm = {},
    hasChanges = false,
) { padding ->
    if (apps.isEmpty()) {
        StackEmptyState(
            stringResource(Res.string.no_apps),
            Modifier.padding(padding),
            stringResource(Res.string.every_app_of_this_account_already_has),
            StackIcons.AppsFilled,
        )
        return@StackFormDialog
    }
    val query = rememberTextFieldState()
    val typed = query.text.trim().toString()
    val found = StackSearch.filter(apps, typed) { listOf(it.name, it.packageName) }
    TrackSearch(typed, found.size)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") {
            FilterField(
                query,
                stringResource(Res.string.search_by_name_or_package),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            )
        }
        if (found.isEmpty()) item(key = "none") { StackNoResults(typed) }
        stackGroup(found, key = GrantApp::packageName) { app, position ->
            StackListRow(
                app.name,
                subtitle = app.packageName.takeIf { it != app.name },
                leading = { StackAppIcon(app.iconUrl) },
                onClick = { onPick(app.packageName) },
                position = position,
            )
        }
        item(key = "footer") { StackSectionFooter(stringResource(Res.string.pick_one_app_its_permissions_apply_to)) }
    }
}

/** The apps someone has their own permissions for. */
@Composable
internal fun GrantRows(
    grants: List<GooglePlayGrantModel>,
    apps: List<GrantApp>,
    onOpen: ((GooglePlayGrantModel) -> Unit)?,
    onRemove: ((GooglePlayGrantModel) -> Unit)?,
) = grants.forEachIndexed { index, grant ->
    val app = apps.named(grant.packageName)
    MenuRow(
        app.name,
        listOf(
            listOfNotNull(
                onRemove?.let { remove ->
                    StackAction(stringResource(Res.string.remove_access), StackIcons.Delete, isDestructive = true) { remove(grant) }
                },
            ),
        ),
        position = RowPosition(index, grants.size),
        action = onOpen?.let { RowAction.Click { it(grant) } } ?: RowAction.None,
        leading = { StackAppIcon(app.iconUrl) },
        supporting = {
            Text(
                (permissionWords(grant.appLevelPermissions, PlayPermissionLevel.APP) ?: UiText.of(Res.string.no_permissions)).asString(),
            )
        },
    )
}

internal val previewGrantApps = listOf(
    GrantApp("com.northwind.trailhead", "Trailhead"),
    GrantApp("com.northwind.ledger", "Ledger Pocket"),
)

@StackScreenPreview
@Composable
private fun GrantPreview() = PreviewTheme {
    GrantDialog(
        GrantRequest(GooglePlayGrantModel("com.northwind.trailhead", listOf("CAN_REPLY_TO_REVIEWS"))),
        emptyList(),
        previewGrantApps,
        listOf("CAN_VIEW_FINANCIAL_DATA_GLOBAL"),
        {},
        {},
        {},
        {},
    )
}

@StackScreenPreview
@Composable
private fun AppPickerPreview() = PreviewTheme { AppPicker(previewGrantApps, {}, {}) }
