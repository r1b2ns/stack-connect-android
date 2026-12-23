package one.zerosixteen.stackconnect.feature.appstore.submissions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_discard_or_resubmit_text
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.apple_allows_up_to_review_submissions_in
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_discard_the
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_discard_the_a130
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_resubmit
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_submit_version
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.concurrency_limits
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.discard_or_resubmit
import one.zerosixteen.stackconnect.core.resources.discard_submission
import one.zerosixteen.stackconnect.core.resources.manage_submissions
import one.zerosixteen.stackconnect.core.resources.no_review_submissions_found_for_this_app
import one.zerosixteen.stackconnect.core.resources.no_submissions
import one.zerosixteen.stackconnect.core.resources.of_submissions_in_progress
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.resubmit
import one.zerosixteen.stackconnect.core.resources.resubmit_submission
import one.zerosixteen.stackconnect.core.resources.review_submissions
import one.zerosixteen.stackconnect.core.resources.search_submissions
import one.zerosixteen.stackconnect.core.resources.see_how_many_submissions_are_in_review
import one.zerosixteen.stackconnect.core.resources.submission
import one.zerosixteen.stackconnect.core.resources.submissions
import one.zerosixteen.stackconnect.core.resources.submit
import one.zerosixteen.stackconnect.core.resources.submit_for_review
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.track_your_app_store_review_submissions
import one.zerosixteen.stackconnect.core.resources.youve_hit_apples_limit_discard_a_draft
import one.zerosixteen.stackconnect.feature.appstore.SubmissionRoute
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

@Composable
internal fun SubmissionsPanes(accountId: String, appId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> Submissions(accountId, appId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { SubmissionDetail(accountId, appId, id, onBack) } } },
        )
    } else {
        Submissions(accountId, appId, navigator, onOpen = { navigator.open(SubmissionRoute(accountId, appId, it)) })
    }
}

@Composable
private fun Submissions(accountId: String, appId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<SubmissionsViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        SubmissionsScreen(
            state,
            snackbar,
            navigator::back,
            onOpen = {
                viewModel.tap(AnalyticsButton.SUBMISSION)
                onOpen(it)
            },
            onAct = viewModel::ask,
            onRefresh = viewModel::refresh,
            selectedId = selectedId,
        )
        state.prompt?.let { SubmissionDialog(it, viewModel::confirm, viewModel::closePrompt, isInList = true) }
        if (state.showsIntro) SubmissionsIntro(viewModel::closeIntro)
    }
}

@Composable
internal fun SubmissionsScreen(
    state: SubmissionsState,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAct: (SubmissionAction, ReviewSubmissionModel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.submissions),
            subtitle = state.appName,
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.busyId != null || (state.isRefreshing && !state.isLoading) },
) { padding ->
    StackPullToRefresh(state.isRefreshing, onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), onRefresh)

            state.rows.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_submissions),
                Modifier.padding(padding),
                stringResource(Res.string.no_review_submissions_found_for_this_app),
                StackIcons.Send,
            )

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "search") { SubmissionSearch(state.rows, onOpen) }
                item(key = "limit") { LimitCard(state.unfinished) }
                stackGroup(state.rows, key = { it.submission.id }) { row, position ->
                    SubmissionItem(
                        row,
                        position,
                        state.busyId == row.submission.id,
                        selectedId?.let { it == row.submission.id },
                        onOpen,
                        onAct,
                    )
                }
            }
        }
    }
}

/** How close the app is to what Apple allows at once. */
@Composable
private fun LimitCard(count: Int) {
    val limit = AppStoreErrors.CONCURRENT_SUBMISSIONS
    val isReached = count >= limit
    StackCard(
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        title = stringResource(Res.string.of_submissions_in_progress, count, limit),
        accessory = if (isReached) {
            { StackIcon(StackIcons.ErrorFilled, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
        } else {
            null
        },
    ) {
        StackProgressBar(count.coerceAtMost(limit) / limit.toFloat(), tone = StatusTone.ERROR.takeIf { isReached })
        Text(
            if (isReached) {
                stringResource(Res.string.youve_hit_apples_limit_discard_a_draft)
            } else {
                stringResource(Res.string.apple_allows_up_to_review_submissions_in, limit)
            },
            Modifier.padding(top = Spacing.s),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SubmissionItem(
    row: SubmissionRow,
    position: RowPosition,
    isBusy: Boolean,
    isSelected: Boolean?,
    onOpen: (String) -> Unit,
    onAct: (SubmissionAction, ReviewSubmissionModel) -> Unit,
) {
    val submit = StackAction(stringResource(Res.string.submit), StackIcons.Send) { onAct(SubmissionAction.SUBMIT, row.submission) }
    val discard = StackAction(stringResource(Res.string.discard), StackIcons.Delete, isDestructive = true) {
        onAct(SubmissionAction.DISCARD, row.submission)
    }
    val menu = listOfNotNull(submit.takeIf { row.canSubmit }, discard.takeIf { row.canDiscard }).takeIf { !isBusy }.orEmpty()
    var isMenuOpen by remember { mutableStateOf(false) }
    StackSwipeRow(Modifier, endAction = discard.takeIf { it in menu }) {
        Box {
            StackRow(
                action = RowAction.Click(isSelected) { onOpen(row.submission.id) },
                position = position,
                trailing = when {
                    isBusy -> ({ StackProgress(stringResource(Res.string.syncing)) })
                    menu.isEmpty() -> null
                    else -> ({ StackOverflowMenu(listOf(menu)) })
                },
                supporting = { SubmissionFacts(row) },
                onLongClick = if (menu.isEmpty()) null else ({ isMenuOpen = true }),
                onLongClickLabel = stringResource(Res.string.android_more_options),
                name = row.submission.name(),
            ) { Text(row.submission.name()) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(menu))
            }
        }
    }
}

@Composable
private fun SubmissionFacts(row: SubmissionRow) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    val platform = row.submission.platform?.let { Platforms.name(it).asString() }
    StackStatusLine(row.label.text.asString(), row.label.tone, detail = platform?.takeIf { row.submission.versionString != null })
    val facts = listOfNotNull(row.submission.submittedDate?.asDate(), row.submission.submittedByName)
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "))
}

/** The version, or the platform when the submission has none. */
@Composable
internal fun ReviewSubmissionModel.name(): String =
    versionString ?: stringResource(Res.string.submission, Platforms.name(platform ?: "IOS").asString())

@Composable
private fun SubmissionSearch(rows: List<SubmissionRow>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_submissions), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val words = rows.map { row -> row to listOf(row.submission.name(), row.label.text.asString()) }
        val found = StackSearch.filter(words, text) { (row, names) ->
            names + listOf(row.submission.submittedByName, row.submission.submittedByEmail)
        }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { (row, _) -> row.submission.id }) { (row, _) ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(row.submission.id)
                        },
                        supporting = { SubmissionFacts(row) },
                    ) { Text(row.submission.name()) }
                }
            }
        }
    }
}

/** @param isInList the list says it frees a place, the submission itself that it leaves App Review. */
@Composable
internal fun SubmissionDialog(prompt: SubmissionPrompt, onConfirm: () -> Unit, onClose: () -> Unit, isInList: Boolean) {
    val name = prompt.submission.name()
    val isDiscard = prompt.action == SubmissionAction.DISCARD
    StackConfirmDialog(
        title = when {
            isDiscard -> stringResource(Res.string.discard_submission)
            isInList -> stringResource(Res.string.submit_for_review)
            else -> stringResource(Res.string.resubmit_submission)
        },
        message = when {
            isDiscard && isInList -> {
                stringResource(Res.string.are_you_sure_you_want_to_discard_the, name, AppStoreErrors.CONCURRENT_SUBMISSIONS)
            }

            isDiscard -> {
                stringResource(Res.string.are_you_sure_you_want_to_discard_the_a130, name)
            }

            isInList -> {
                stringResource(Res.string.are_you_sure_you_want_to_submit_version, name)
            }

            else -> {
                stringResource(Res.string.are_you_sure_you_want_to_resubmit, name)
            }
        },
        confirmText = when {
            isDiscard -> stringResource(Res.string.discard)
            isInList -> stringResource(Res.string.submit)
            else -> stringResource(Res.string.resubmit)
        },
        onConfirm = onConfirm,
        onDismiss = onClose,
        isDestructive = isDiscard,
    )
}

/** What the screen is for, once. */
@Composable
internal fun SubmissionsIntro(
    onContinue: () -> Unit,
) = StackBottomSheet(onContinue, title = stringResource(Res.string.review_submissions), opensFully = true) {
    val facts = listOf(
        Triple(StackIcons.SendFilled, Res.string.manage_submissions, Res.string.track_your_app_store_review_submissions),
        Triple(StackIcons.Undo, Res.string.discard_or_resubmit, Res.string.android_discard_or_resubmit_text),
        Triple(StackIcons.Speed, Res.string.concurrency_limits, Res.string.see_how_many_submissions_are_in_review),
    )
    facts.forEach { (icon, title, text) ->
        StackListRow(
            stringResource(title),
            subtitle = stringResource(text),
            leading = { StackIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        )
    }
    StackButton(
        stringResource(Res.string.continue_text),
        onContinue,
        Modifier.fillMaxWidth().padding(horizontal = Spacing.l).padding(top = Spacing.l),
        size = ButtonSize.MEDIUM,
    )
}

// Previews

internal val previewSubmissions = listOf(
    ReviewSubmissionModel("1", "1", "IOS", state = "READY_FOR_REVIEW", versionString = "4.3.0"),
    ReviewSubmissionModel("2", "1", "MAC_OS", Instant.parse("2026-01-09T10:00:00Z"), "IN_REVIEW", "2.8.0", "v2", "Ana Souza"),
    ReviewSubmissionModel("3", "1", "IOS", Instant.parse("2026-01-02T10:00:00Z"), "COMPLETE", "4.2.0", "v1", "Leo Park"),
).map { SubmissionRow(it, canSubmit = it.id == "1", canDiscard = it.id != "3") }

@Composable
private fun PreviewSubmissions(state: SubmissionsState) =
    PreviewTheme { SubmissionsScreen(state, rememberStackSnackbarState(), {}, {}, { _, _ -> }, {}) }

@StackScreenPreview
@Composable
private fun SubmissionsPreview() = PreviewSubmissions(
    SubmissionsState("Trailhead", isLoading = false, rows = previewSubmissions, busyId = "2"),
)

@StackScreenPreview
@Composable
private fun SubmissionLimitPreview() = PreviewSubmissions(
    SubmissionsState(
        "Trailhead",
        isLoading = false,
        rows = List(5) { index -> previewSubmissions[1].let { it.copy(submission = it.submission.copy(id = "$index")) } },
    ),
)

@StackScreenPreview
@Composable
private fun NoSubmissionsPreview() = PreviewSubmissions(SubmissionsState("Trailhead", isLoading = false))

@StackScreenPreview
@Composable
private fun SubmissionsIntroPreview() = PreviewTheme { SubmissionsIntro {} }
