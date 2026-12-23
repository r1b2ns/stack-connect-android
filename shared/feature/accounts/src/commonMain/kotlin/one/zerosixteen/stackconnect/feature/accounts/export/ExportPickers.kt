package one.zerosixteen.stackconnect.feature.accounts.export

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.allAccountPermissions
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.apps_permissions
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_new_release_compare_with_none
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.ok
import one.zerosixteen.stackconnect.core.resources.search_apps
import one.zerosixteen.stackconnect.core.resources.select_all
import one.zerosixteen.stackconnect.core.resources.select_none
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.stringResource

/** The choice counts with "OK": dismissing the sheet changes nothing. */
@Composable
internal fun PermissionPicker(
    resource: AccountRuleResource,
    chosen: List<AccountPermission>?,
    onChosen: (List<AccountPermission>?) -> Unit,
    onDismiss: () -> Unit,
) = StackBottomSheet(onDismiss, title = resource.title().asString()) {
    val tracker = LocalAnalyticsTracker.current
    TrackedScreen(AnalyticsScreen.PERMISSION_PICKER) {
        PermissionChoice(chosen, { tracker?.track(AnalyticsEvent.buttonTap(it, AnalyticsScreen.PERMISSION_PICKER)) }, onChosen)
    }
}

@Composable
internal fun PermissionChoice(
    chosen: List<AccountPermission>?,
    onTap: (AnalyticsButton) -> Unit,
    onChosen: (List<AccountPermission>?) -> Unit,
) = Column {
    // As the user picked them: what follows from another one is not a pick, and goes away with it.
    var picked by rememberSaveable { mutableStateOf(chosen?.map { it.raw }.orEmpty()) }
    var isNone by rememberSaveable { mutableStateOf(chosen?.isEmpty() == true) }
    val permissions = picked.map(AccountPermission::fromRaw)
    val all = permissions.withImplied
    val rows = allAccountPermissions.size + 1
    allAccountPermissions.forEachIndexed { index, permission ->
        val isImplied = permission in (permissions - permission).withImplied
        StackCheckRow(
            permission.title.asString(),
            isChecked = permission in all,
            onChange = { isOn ->
                onTap(AnalyticsButton.TOGGLE_PERMISSION)
                isNone = false
                picked = if (isOn) picked + permission.raw else picked - permission.raw
            },
            enabled = !isImplied,
            position = RowPosition(index, rows),
        )
    }
    StackCheckRow(
        stringResource(Res.string.code_new_release_compare_with_none),
        isChecked = isNone,
        onChange = { isOn ->
            onTap(AnalyticsButton.SELECT_NONE)
            isNone = isOn
            picked = emptyList()
        },
        position = RowPosition(rows - 1, rows),
    )
    StackButton(
        stringResource(Res.string.ok),
        onClick = {
            onTap(AnalyticsButton.OK)
            onChosen(if (isNone) emptyList() else all.ifEmpty { null })
        },
        Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l),
        size = ButtonSize.MEDIUM,
    )
}

/** Which apps the recipient sees. */
@Composable
internal fun AppsPicker(apps: List<ExportableApp>, selected: Set<String>, onChosen: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    var picked by rememberSaveable { mutableStateOf(selected.toList()) }
    val tracker = LocalAnalyticsTracker.current

    fun tap(button: AnalyticsButton) = tracker?.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.APPS_PERMISSION_PICKER))

    TrackedScreen(AnalyticsScreen.APPS_PERMISSION_PICKER) {
        StackFormDialog(
            title = stringResource(Res.string.apps_permissions),
            onClose = onDismiss,
            confirmText = stringResource(Res.string.ok),
            onConfirm = {
                tap(AnalyticsButton.OK)
                onChosen(picked.toSet())
            },
            hasChanges = picked.toSet() != selected,
            isNested = true,
        ) { padding ->
            AppChoice(
                apps,
                picked.toSet(),
                onToggle = { id ->
                    tap(AnalyticsButton.TOGGLE_APP)
                    picked = if (id in picked) picked - id else picked + id
                },
                onToggleAll = { isAll ->
                    tap(if (isAll) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE)
                    picked = if (isAll) apps.map { it.id } else emptyList()
                },
                padding,
            )
        }
    }
}

@Composable
internal fun AppChoice(
    apps: List<ExportableApp>,
    picked: Set<String>,
    onToggle: (String) -> Unit,
    onToggleAll: (Boolean) -> Unit,
    padding: PaddingValues,
) {
    val query = rememberTextFieldState()
    val text = query.text.toString()
    val found = StackSearch.filter(apps, text) { listOf(it.name, it.id) }
    TrackSearch(text, found.size)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "search", contentType = "search") {
            StackTextField(
                query,
                stringResource(Res.string.search_apps),
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                leading = { StackIcon(StackIcons.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            )
        }
        item(key = "all", contentType = "all") {
            val hasAll = picked.size == apps.size
            StackButton(
                stringResource(if (hasAll) Res.string.select_none else Res.string.select_all),
                { onToggleAll(!hasAll) },
                Modifier.padding(horizontal = Spacing.l),
                emphasis = ButtonEmphasis.TEXT,
            )
        }
        itemsIndexed(found, key = { _, app -> app.id }, contentType = { _, _ -> "app" }) { index, app ->
            StackCheckRow(
                app.name,
                isChecked = app.id in picked,
                onChange = { onToggle(app.id) },
                Modifier.padding(horizontal = Spacing.l),
                subtitle = app.id,
                leading = { StackAppIcon(app.iconUrl) },
                position = RowPosition(index, found.size),
            )
        }
        if (found.isEmpty()) {
            item(key = "none", contentType = "none") { StackNoResults(text, Modifier.fillParentMaxHeight(HALF)) }
        }
    }
}

private const val HALF = 0.5f

@StackScreenPreview
@Composable
private fun PermissionsPreview() = PreviewTheme { PermissionChoice(listOf(AccountPermission.ADD), onTap = {}, onChosen = {}) }

@StackScreenPreview
@Composable
private fun AppsPreview() = PreviewTheme {
    AppChoice(
        listOf(ExportableApp("example.tide", "Tide Tables", null), ExportableApp("example.trail", "Trail Mix", null)),
        setOf("example.tide"),
        onToggle = {},
        onToggleAll = {},
        PaddingValues(),
    )
}
