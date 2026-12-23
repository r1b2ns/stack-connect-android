package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeSide
import one.zerosixteen.stackconnect.core.designsystem.component.CheckMark
import one.zerosixteen.stackconnect.core.designsystem.component.IconButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.PasswordStrength
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackChecklistRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackCodeField
import one.zerosixteen.stackconnect.core.designsystem.component.StackCollapsibleHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorPicker
import one.zerosixteen.stackconnect.core.designsystem.component.StackComposer
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDiscardDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackKeyFileField
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackManagedValueRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMoreButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNumberedStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPasswordStrength
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSelectionTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepperField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTabs
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTagFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTimeDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackTipRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTokenField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackValueChange
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.model.with

internal val controlSamples = listOf(
    Sample("Buttons", StackIcons.Add) { ButtonSamples() },
    Sample("Rows", StackIcons.Stacks) { RowSamples() },
    Sample("Fields", StackIcons.Edit) { FieldSamples() },
    Sample("Choices", StackIcons.Tune) { ChoiceSamples() },
    Sample("Dialogs and sheets", StackIcons.Info) { DialogSamples() },
    Sample("App bars", StackIcons.Settings, isWholeScreen = true) { AppBarSamples() },
    Sample("Search", StackIcons.Search, isWholeScreen = true) { SearchSample() },
)

@Composable
private fun ButtonSamples() {
    ButtonSize.entries.forEach { size ->
        FlowRow(
            Modifier.padding(horizontal = screenMargin()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            StackButton("Publish", {}, size = size)
            StackButton("Connect", {}, emphasis = ButtonEmphasis.TONAL, size = size, icon = StackIcons.Add)
            StackButton("Edit", {}, emphasis = ButtonEmphasis.OUTLINED, size = size)
            StackButton("Not now", {}, emphasis = ButtonEmphasis.TEXT, size = size)
        }
    }
    Inset {
        StackButton("Saving", {}, isBusy = true)
        StackButton("Not possible", {}, enabled = false)
        StackButton("Delete account", {}, isDestructive = true)
        StackButton("Remove", {}, emphasis = ButtonEmphasis.OUTLINED, isDestructive = true)
        StackButton("Submit for review", {}, Modifier.fillMaxWidth(), size = ButtonSize.MEDIUM)
        Row {
            IconButtonEmphasis.entries.forEach { StackIconButton(StackIcons.Refresh, "Refresh", {}, emphasis = it) }
            StackCopyButton({})
            StackMoreButton({})
        }
        StackExternalLink("Privacy policy", {})
        StackFab("New release", StackIcons.Add, {})
    }
}

@Composable
private fun RowSamples() {
    var isOn by remember { mutableStateOf(true) }
    var choice by remember { mutableIntStateOf(0) }
    var isChecked by remember { mutableStateOf(true) }
    var isRevealed by remember { mutableStateOf(false) }
    Column {
        StackSectionHeader("Accounts")
        ProviderType.entries.filter { it != ProviderType.UNKNOWN }.forEachIndexed { index, provider ->
            StackListRow(
                "Northwind Labs",
                subtitle = provider.style.name,
                value = "${index * 3}",
                leading = { StackProviderTile(provider) },
                onClick = {},
                isNew = index == 1,
                position = RowPosition(index, ProviderType.entries.size - 1),
            )
        }
        StackSectionFooter("Accounts stay on this device.")
        StackSectionHeader("Settings")
        StackToggleRow(
            "Group by account",
            isOn,
            { isOn = it },
            subtitle = "Codes under the account they open",
            position = RowPosition(0, 3),
        )
        StackCopyableRow("Bundle ID", "com.northwind.harbor", {}, isMonospaced = true, position = RowPosition(1, 3))
        StackSecretRow("API key", if (isRevealed) "nw-example" else null, { isRevealed = !isRevealed }, {}, position = RowPosition(2, 3))
        StackSectionHeader("When to release")
        listOf("As soon as it is approved", "By hand").forEachIndexed { index, text ->
            StackRadioRow(text, choice == index, { choice = index }, position = RowPosition(index, 2))
        }
        StackSectionHeader("Apps")
        StackCheckRow("Harbor", isChecked, { isChecked = it }, subtitle = "com.northwind.harbor", position = RowPosition(0, 2))
        StackCheckRow("Lighthouse", false, {}, subtitle = "Not available", enabled = false, position = RowPosition(1, 2))
        StackSectionHeader("Before the review")
        CheckMark.entries.forEachIndexed { index, mark ->
            StackChecklistRow(
                "Screenshots",
                mark,
                mark.name.lowercase(),
                detail = "Two sizes are missing",
                position = RowPosition(index, 4),
            )
        }
        StackSectionHeader("People")
        StackPersonRow("Alex Morgan", "AM", subtitle = "alex@example.com", badge = { StackTag("Admin") }, onClick = {})
        StackPersonRow("Sam Rivera", "SR", subtitle = "Invited", onClick = {}, isSelected = true)
        StackPersonHeader("Jordan Lee", "JL", subtitle = "jordan@example.com")
        StackNumberedStepRow(1, "Open the console", detail = "Users and access, then Keys")
        StackManagedValueRow("Role", "Set by the export file")
        StackPlaceholderRow("No notes yet")
        StackNoticeRow("Only admins can change this.")
        StackTipRow("\u2615", "Coffee", "A small thank you", "$0.99", {})
    }
    Inset {
        StackValueChange(
            listOf(ChangeSide("Before", "false", ChangeSide.Kind.BEFORE), ChangeSide("After", "true", ChangeSide.Kind.AFTER)),
        )
    }
}

@Composable
private fun FieldSamples() {
    var role by remember { mutableStateOf("Admin") }
    var approvals by remember { mutableIntStateOf(2) }
    var countries by remember { mutableStateOf(listOf("BR", "PT")) }
    Inset {
        StackTextField(rememberTextFieldState("Northwind"), "Name", supportingText = "Only you see it", limit = 40)
        StackTextField(rememberTextFieldState("not a key"), "Issuer ID", errorText = "Copy it from Users and access")
        StackTextField(rememberTextFieldState("This text is longer than it may be"), "Subtitle", limit = 30)
        StackTextField(rememberTextFieldState(), "What is new", minLines = 4, maxLines = 8)
        StackTextField(rememberTextFieldState("Not editable"), "Bundle ID", enabled = false)
        StackSecretField(rememberTextFieldState("example"), "Token", onPaste = {})
        StackDropdownField("Role", listOf("Admin", "Developer"), role, { it }, { role = it })
        StackStepperField("Approvals", approvals, { approvals = it }, 0..5)
        StackTokenField("Countries", countries, { countries = it })
        PasswordStrength.entries.forEach { StackPasswordStrength(it) }
        StackProgressBar(0.4f)
        StackCodeField(rememberTextFieldState("123"), 6, "Code")
        StackCodeField(rememberTextFieldState("123456"), 6, "Code", errorText = "This code has expired")
        StackKeyFileField(rememberTextFieldState(), "Key file", "Choose a file", {}, {}, supportingText = "The .p8 or .json file")
    }
    StackComposer(rememberTextFieldState("Looks good"), "Comment", "Send", {})
}

@Composable
private fun ChoiceSamples() {
    val periods = listOf("Day", "Week", "Month")
    val filters = listOf("All", "Failed", "Running", "Mine", "Release")
    val colors = with(TileColors) { listOf(blue, green, orange, red, purple, pink, teal, indigo, yellow, gray) }
    var period by remember { mutableStateOf("Week") }
    var filter by remember { mutableStateOf("Failed") }
    var labels by remember { mutableStateOf(setOf("bug")) }
    var color by remember { mutableStateOf(colors[1]) }
    var isExpanded by remember { mutableStateOf(true) }
    Inset { StackSegmentedChoice(periods, period, { it }, { period = it }) }
    StackFilterChips(filters, filter, { it }, { filter = it })
    Inset {
        StackFilterChipFlow(listOf("bug", "docs", "ios", "android"), { it in labels }, { it }, {
            labels = if (it in labels) labels - it else labels + it
        })
        StackTagFlow(List(12) { "label $it" })
    }
    Inset { StackColorPicker(colors, color, { it }, { "Color ${colors.indexOf(it) + 1}" }, { color = it }) }
    StackTabs(listOf("Overview", "Files", "Checks"), rememberPagerState { 3 })
    StackCollapsibleHeader("Work", 4, isExpanded, { isExpanded = !isExpanded })
}

@Composable
private fun DialogSamples() {
    var open by remember { mutableStateOf<String?>(null) }
    val close = { open = null }
    val names = listOf("Confirm", "Error", "Name", "Discard", "Form", "Sheet", "Actions", "Date", "Time")
    Inset { names.forEach { StackButton(it, { open = it }, emphasis = ButtonEmphasis.TONAL) } }
    when (open) {
        "Confirm" -> StackConfirmDialog("Delete this account?", "Its keys leave this device.", "Delete", close, close, isDestructive = true)

        "Error" -> StackErrorDialog("The build was not sent", "The server did not answer in time.", close, onShare = {})

        "Name" -> StackNameDialog("New group", "Name", "", { close() }, close, limit = 30)

        "Discard" -> StackDiscardDialog(close, close)

        "Form" -> StackFormDialog("New release", close, "Save", close, hasChanges = true) { padding ->
            StackFormColumn(padding) { StackTextField(rememberTextFieldState("3.0.0"), "Version") }
        }

        "Sheet" -> StackBottomSheet(close, title = "Build 412") { StackListRow("Uploaded", value = "Today") }

        "Actions" -> StackActionSheet(
            "Build 412",
            listOf(StackAction("Share", StackIcons.Share) {}, StackAction("Delete", StackIcons.Delete, isDestructive = true) {}),
            close,
        )

        "Date" -> StackDateDialog(null, { close() }, close)

        "Time" -> StackTimeDialog("Quiet from", 22, 0, { _, _ -> close() }, close)
    }
}

@Composable
private fun AppBarSamples() {
    val snackbar = rememberStackSnackbarState()
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    StackScaffold(
        topBar = { behavior ->
            StackLargeTopAppBar(
                "Releases",
                behavior,
                subtitle = "Northwind Labs",
                actions = listOf(StackAction("Refresh", StackIcons.Refresh) { isRefreshing = !isRefreshing }),
                menu = listOf(
                    listOf(
                        StackAction("Archive", StackIcons.Inbox) {
                        },
                    ),
                    listOf(StackAction("Delete", StackIcons.Delete, isDestructive = true) {}),
                ),
            )
        },
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        syncLabel = if (isRefreshing) "Syncing" else null,
        bottomBar = {
            StackActionBar {
                StackIconButton(StackIcons.Share, "Share", { scope.launch { snackbar.show("Link copied") } })
                StackIconButton(StackIcons.Delete, "Delete", { scope.launch { snackbar.show("Release deleted", "Undo") } })
            }
        },
    ) { padding ->
        StackPullToRefresh(isRefreshing, { isRefreshing = true }) {
            LazyColumn(contentPadding = padding) {
                item { StackSelectionTopAppBar(3, {}, actions = listOf(StackAction("Archive", StackIcons.Inbox) {})) }
                stackGroup(List(20) { "3.0.$it" }) { name, position ->
                    StackSwipeRow(endAction = StackAction("Archive", StackIcons.Inbox) {}) { StackListRow(name, position = position) }
                }
            }
        }
    }
}

@Composable
private fun SearchSample() {
    val apps = listOf("Harbor", "Lighthouse", "Compass", "José's Diary")
    val query = rememberTextFieldState()
    StackScaffold(topBar = { StackTopAppBar("Search", scrollBehavior = it) }) { padding ->
        Column(Modifier.padding(padding)) {
            StackSearchBar(query, "Search apps") { close ->
                val found = StackSearch.filter(apps, query.text.toString()) { listOf(it) }
                if (found.isEmpty()) StackNoResults(query.text.toString())
                found.forEach { StackListRow(it, onClick = close) }
            }
            apps.forEach { StackListRow(it, leading = { StackAppIcon(null) }) }
        }
    }
}
