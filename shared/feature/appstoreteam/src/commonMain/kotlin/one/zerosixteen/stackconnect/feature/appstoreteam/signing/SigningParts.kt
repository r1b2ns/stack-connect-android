package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.details
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.inactive
import one.zerosixteen.stackconnect.core.resources.open_app_store_connect
import one.zerosixteen.stackconnect.core.resources.program_license_agreement_required
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.share_link
import one.zerosixteen.stackconnect.core.resources.your_teams_account_holder_must_accept
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.FabSpace
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** The words of one of the four lists. */
internal class SigningListTexts(
    val title: StringResource,
    val search: StringResource,
    val empty: StringResource,
    val emptyMessage: StringResource,
    val icon: DrawableResource,
)

internal class SigningListActions<T>(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (T) -> Unit = {},
    val onShareLink: (String) -> Unit = {},
)

/**
 * Certificates, identifiers, devices and profiles are the same screen with other rows.
 *
 * @param groups what is shown, each under its title. @param fields what the search looks at.
 * @param addAction what adds one, when the account may.
 */
@Composable
internal fun <T> SigningListScreen(
    texts: SigningListTexts,
    state: SigningListState<T>,
    actions: SigningListActions<T>,
    snackbar: StackSnackbarState,
    id: (T) -> String,
    groups: List<Pair<String?, List<T>>>,
    fields: (T) -> List<String?>,
    addAction: @Composable () -> Unit,
    row: @Composable SigningRowScope.(T) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    filter: (@Composable () -> Unit)? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(texts.title),
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    floatingActionButton = { if (state.canAdd) addAction() },
) { padding ->
    val empty: (@Composable (Modifier) -> Unit)? = when {
        state.needsAgreement -> ({ AgreementNeeded(it, actions.onShareLink) })
        state.items.isEmpty() -> ({ StackEmptyState(stringResource(texts.empty), it, stringResource(texts.emptyMessage), texts.icon) })
        else -> null
    }
    LoadedList(state.load, padding, actions.onRefresh, empty, FabSpace) {
        item(key = "search") { SigningSearch(texts.search, state.items, id, fields, actions.onOpen, row) }
        filter?.let { item(key = "filter") { it() } }
        groups.forEach { (title, items) ->
            title?.let { item(key = "group-$it") { StackSectionHeader(it) } }
            stackGroup(items, key = id) { item, position ->
                val action = RowAction.Click(selectedId?.let { it == id(item) }) { actions.onOpen(item) }
                SigningRowScope(action, position).row(item)
            }
        }
    }
}

/** Where a row is and what it does. */
internal class SigningRowScope(val action: RowAction, val position: RowPosition?)

@Composable
private fun <T> SigningSearch(
    hint: StringResource,
    items: List<T>,
    id: (T) -> String,
    fields: (T) -> List<String?>,
    onOpen: (T) -> Unit,
    row: @Composable SigningRowScope.(T) -> Unit,
) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(hint), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(items, text, fields)
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = id) { item ->
                    val action = RowAction.Click {
                        close()
                        onOpen(item)
                    }
                    SigningRowScope(action, position = null).row(item)
                }
            }
        }
    }
}

/** Apple gives nothing of this until the account holder accepts the license of the program. */
@Composable
private fun AgreementNeeded(modifier: Modifier, onShareLink: (String) -> Unit) {
    val browser = LocalUriHandler.current
    StackEmptyState(
        stringResource(Res.string.program_license_agreement_required),
        modifier,
        stringResource(Res.string.your_teams_account_holder_must_accept),
        StackIcons.Description,
        stringResource(Res.string.open_app_store_connect),
        { browser.openUri(AGREEMENTS_PAGE) },
        extra = {
            StackButton(
                stringResource(Res.string.share_link),
                { onShareLink(AGREEMENTS_PAGE) },
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.Share,
            )
        },
    )
}

private const val AGREEMENTS_PAGE = "https://appstoreconnect.apple.com/agreements"

/** What a certificate, a device or a profile says about itself. A tap on the icon copies a value. */
internal class SigningFact(val title: StringResource, val value: UiText, val copies: String? = null, val isMonospaced: Boolean = false)

internal fun signingFact(title: StringResource, value: String?, isMonospaced: Boolean = false, copies: Boolean = false): SigningFact? =
    value?.ifBlank { null }?.let { SigningFact(title, UiText.Plain(it), it.takeIf { copies }, isMonospaced) }

internal fun LazyListScope.signingFacts(facts: List<SigningFact>, onCopy: (String) -> Unit) {
    item(key = "facts") { StackSectionHeader(stringResource(Res.string.details)) }
    stackGroup(facts, key = { "fact-${it.title.key}" }) { fact, position ->
        val title = stringResource(fact.title)
        if (fact.copies == null) {
            StackListRow(title, value = fact.value.asString(), position = position)
        } else {
            StackCopyableRow(title, fact.value.asString(), { onCopy(fact.copies) }, isMonospaced = fact.isMonospaced, position = position)
        }
    }
}

/** The name of something and its state, above what is known about it. */
@Composable
internal fun SigningHeader(icon: DrawableResource, title: String, subtitle: String, status: StatusLabel) = Row(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l).fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    StackIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        StatusLabelView(status)
    }
}

/** Keeps the file of something, or gives it to another app. [isFinal]: nothing else on the screen is its main action. */
@Composable
internal fun FileActions(
    isBusy: Boolean,
    enabled: Boolean,
    onFile: (saves: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isFinal: Boolean = true,
) =
    FlowRow(modifier.padding(horizontal = screenMargin(), vertical = Spacing.l), Arrangement.spacedBy(Spacing.s)) {
        StackButton(
            stringResource(Res.string.android_save_to_device),
            { onFile(true) },
            emphasis = if (isFinal) ButtonEmphasis.FILLED else ButtonEmphasis.TONAL,
            icon = StackIcons.Download,
            enabled = enabled,
            isBusy = isBusy,
        )
        StackButton(
            stringResource(Res.string.share),
            { onFile(false) },
            emphasis = if (isFinal) ButtonEmphasis.TONAL else ButtonEmphasis.OUTLINED,
            icon = StackIcons.Share,
            enabled = enabled && !isBusy,
        )
    }

/** The menu with what cannot be undone, away from the rest. */
@Composable
internal fun detailMenu(onRefresh: () -> Unit, delete: StringResource, canDelete: Boolean, onDelete: () -> Unit): List<List<StackAction>> {
    val last = StackAction(stringResource(delete), StackIcons.Delete, isDestructive = true, onClick = onDelete)
    return refreshMenu(onRefresh) + if (canDelete) listOf(listOf(last)) else emptyList()
}

@Composable
internal fun ConfirmDialog(title: String, message: String, confirm: StringResource, onConfirm: () -> Unit, onClose: () -> Unit) =
    StackConfirmDialog(title, message, stringResource(confirm), onConfirm, onClose, isDestructive = true)

/** Everything a detail does around its content: files, failures, and leaving once the thing is gone. */
@Composable
internal fun <T : Any> SigningDetail(
    viewModel: SigningDetailViewModel<T>,
    state: SigningDetailState<T>,
    onBack: (() -> Unit)?,
    snackbar: StackSnackbarState,
    content: @Composable () -> Unit,
) {
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onBack?.invoke() }
    ExportFiles(viewModel.exports, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) { if (state.isDeleted) StackNothingSelected() else content() }
}

internal fun certificateStatus(certificate: CertificateModel, now: Instant): StatusLabel = when {
    certificate.isExpired(now) -> StatusLabel(UiText.of(Res.string.expired), StatusTone.ERROR)
    certificate.isActivated -> StatusLabel(UiText.of(Res.string.active), StatusTone.SUCCESS)
    else -> StatusLabel(UiText.of(Res.string.inactive), StatusTone.NEUTRAL)
}
