package one.zerosixteen.stackconnect.feature.appstore.submissions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.ReviewSubmissionStates
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel_submission
import one.zerosixteen.stackconnect.core.resources.contact_information
import one.zerosixteen.stackconnect.core.resources.date
import one.zerosixteen.stackconnect.core.resources.demo_account
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.messages_exchanged_with_app_review_are
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.no
import one.zerosixteen.stackconnect.core.resources.notes_for_reviewer
import one.zerosixteen.stackconnect.core.resources.open_resolution_center
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.phone
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.resubmit
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.resources.submission_8d11
import one.zerosixteen.stackconnect.core.resources.submission_detail
import one.zerosixteen.stackconnect.core.resources.submitted_by
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.username
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.core.resources.yes
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.appstore.common.AppStoreLinks
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.MISSING
import one.zerosixteen.stackconnect.feature.appstore.common.StatusLabelView
import one.zerosixteen.stackconnect.feature.appstore.common.asDateTime
import one.zerosixteen.stackconnect.feature.appstore.common.rememberCopy
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun SubmissionDetail(accountId: String, appId: String, submissionId: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<SubmissionDetailViewModel> { parametersOf(accountId, appId, submissionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val copy = rememberCopy()
    val secrets = koinInject<SecretClipboard>()
    // Beside the list it stays, with the new state.
    LaunchedEffect(state.isDone) { if (state.isDone) onBack?.invoke() }
    FeatureScreen(viewModel, snackbar) {
        SubmissionDetailScreen(
            state,
            isWriting,
            snackbar,
            SubmissionDetailActions(
                onBack = onBack,
                onRetry = viewModel::load,
                onAct = viewModel::ask,
                onOpenResolutionCenter = {
                    viewModel.tap(AnalyticsButton.RESOLUTION_CENTER)
                    browser.openUri(AppStoreLinks.resolutionCenter(appId))
                },
                onCopy = copy,
                onCopyPassword = { secrets.copy(it, SecretClipboard.CREDENTIAL_LIFETIME) },
            ),
        )
        state.prompt?.let { SubmissionDialog(it, viewModel::confirm, viewModel::closePrompt, isInList = false) }
    }
}

internal class SubmissionDetailActions(
    val onBack: (() -> Unit)? = {},
    val onRetry: () -> Unit = {},
    val onAct: (SubmissionAction) -> Unit = {},
    val onOpenResolutionCenter: () -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onCopyPassword: (String) -> Unit = {},
)

@Composable
internal fun SubmissionDetailScreen(
    state: SubmissionDetailState,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    actions: SubmissionDetailActions,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.submission_detail), onBack = actions.onBack, scrollBehavior = it) },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
    bottomBar = { state.row?.let { SubmissionButtons(it, isWriting, actions.onAct) } },
) { padding ->
    val row = state.row
    when {
        row != null -> Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(bottom = Spacing.xl),
        ) {
            SubmissionFacts(row)
            StackMessageCard(
                stringResource(Res.string.messages_exchanged_with_app_review_are),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
            ) { StackExternalLink(stringResource(Res.string.open_resolution_center), actions.onOpenResolutionCenter) }
            state.contact?.let { ContactSections(it, actions) }
        }

        state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

        else -> StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), actions.onRetry)
    }
}

/** Taking it back is one click away from a question: outlined, not red. */
@Composable
private fun SubmissionButtons(row: SubmissionRow, isWriting: Boolean, onAct: (SubmissionAction) -> Unit) {
    if (!row.canSubmit && !row.canDiscard) return
    val isDraft = row.submission.state == ReviewSubmissionStates.READY_FOR_REVIEW
    StackActionBar {
        if (row.canDiscard) {
            StackButton(
                stringResource(if (isDraft) Res.string.discard else Res.string.cancel_submission),
                { onAct(SubmissionAction.DISCARD) },
                emphasis = ButtonEmphasis.OUTLINED,
                enabled = !isWriting,
            )
        }
        if (row.canSubmit) {
            StackButton(
                stringResource(Res.string.resubmit),
                { onAct(SubmissionAction.SUBMIT) },
                icon = StackIcons.Send,
                enabled = !isWriting,
            )
        }
    }
}

@Composable
private fun SubmissionFacts(row: SubmissionRow) {
    val submission = row.submission
    val person = submission.submittedByName ?: submission.submittedByEmail
    val email = submission.submittedByEmail?.takeIf { it != person }
    val facts = listOf(
        Triple(StackIcons.Stacks, Res.string.version, submission.versionString ?: MISSING),
        Triple(StackIcons.CalendarMonth, Res.string.date, submission.submittedDate?.asDateTime() ?: MISSING),
        Triple(
            StackIcons.PersonFilled,
            Res.string.submitted_by,
            listOfNotNull(
                person,
                email?.let {
                    "($it)"
                },
            ).joinToString(" ").ifEmpty { MISSING },
        ),
        Triple(StackIcons.Smartphone, Res.string.platform, Platforms.name(submission.platform).asString()),
    )
    StackSectionHeader(stringResource(Res.string.submission_8d11))
    facts.forEachIndexed { index, (icon, title, value) ->
        StackListRow(
            value,
            overline = stringResource(title),
            leading = { StackIcon(icon, contentDescription = null) },
            position = RowPosition(index, facts.size + 1),
        )
    }
    StackRow(
        position = RowPosition(facts.size, facts.size + 1),
        leading = { StackIcon(StackIcons.VerifiedUser, contentDescription = null) },
        overline = { Text(stringResource(Res.string.status)) },
    ) { StatusLabelView(ReviewSubmissionStates.label(submission.state)) }
}

@Composable
private fun ContactSections(contact: ReviewContactModel, actions: SubmissionDetailActions) {
    val person = listOfNotNull(
        listOfNotNull(contact.firstName, contact.lastName).joinToString(" ").ifBlank { null }?.let { Res.string.name to it },
        contact.email?.ifBlank { null }?.let { Res.string.email to it },
        contact.phone?.ifBlank { null }?.let { Res.string.phone to it },
    )
    if (person.isNotEmpty()) {
        StackSectionHeader(stringResource(Res.string.contact_information))
        person.forEachIndexed { index, (title, value) ->
            StackCopyableRow(stringResource(title), value, { actions.onCopy(value) }, position = RowPosition(index, person.size))
        }
    }
    DemoAccount(contact, actions)
    contact.notes?.ifBlank { null }?.let { notes ->
        StackSectionHeader(stringResource(Res.string.notes_for_reviewer))
        SelectionContainer(Modifier.padding(horizontal = screenMargin())) { Text(notes, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun DemoAccount(contact: ReviewContactModel, actions: SubmissionDetailActions) {
    val name = contact.demoAccountName?.ifBlank { null }
    val password = contact.demoAccountPassword?.ifBlank { null }
    if (contact.isDemoAccountRequired == null && name == null && password == null) return
    val count = 1 + listOfNotNull(name, password).size
    StackSectionHeader(stringResource(Res.string.demo_account))
    StackListRow(
        stringResource(if (contact.isDemoAccountRequired == true) Res.string.yes else Res.string.no),
        overline = stringResource(Res.string.required),
        position = RowPosition(0, count),
    )
    if (name != null) {
        StackCopyableRow(stringResource(Res.string.username), name, { actions.onCopy(name) }, position = RowPosition(1, count))
    }
    if (password != null) {
        var isRevealed by remember { mutableStateOf(false) }
        if (isRevealed) ProtectedWindow()
        StackSecretRow(
            stringResource(Res.string.password),
            password.takeIf { isRevealed },
            { isRevealed = !isRevealed },
            { actions.onCopyPassword(password) },
            position = RowPosition(count - 1, count),
        )
    }
}

@StackScreenPreview
@Composable
private fun SubmissionDetailPreview() = PreviewTheme {
    SubmissionDetailScreen(
        SubmissionDetailState(
            isLoading = false,
            row = previewSubmissions[1],
            contact = ReviewContactModel(
                "1",
                "Ana",
                "Souza",
                "ana@example.com",
                "+1 555 0100",
                "demo@example.com",
                "demo",
                true,
                "Use the demo trail.",
            ),
        ),
        isWriting = false,
        rememberStackSnackbarState(),
        SubmissionDetailActions(),
    )
}

@StackScreenPreview
@Composable
private fun DraftSubmissionPreview() = PreviewTheme {
    SubmissionDetailScreen(
        SubmissionDetailState(isLoading = false, row = previewSubmissions.first()),
        isWriting = false,
        rememberStackSnackbarState(),
        SubmissionDetailActions(),
    )
}
