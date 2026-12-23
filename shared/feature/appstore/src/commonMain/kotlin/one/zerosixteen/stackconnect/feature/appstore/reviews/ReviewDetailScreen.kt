package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_review_app
import one.zerosixteen.stackconnect.core.resources.android_review_country
import one.zerosixteen.stackconnect.core.resources.android_review_date
import one.zerosixteen.stackconnect.core.resources.android_review_from
import one.zerosixteen.stackconnect.core.resources.android_review_missing
import one.zerosixteen.stackconnect.core.resources.android_review_rating
import one.zerosixteen.stackconnect.core.resources.android_review_reply
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.customer_review
import one.zerosixteen.stackconnect.core.resources.delete_reply
import one.zerosixteen.stackconnect.core.resources.developer_response
import one.zerosixteen.stackconnect.core.resources.edit_reply
import one.zerosixteen.stackconnect.core.resources.pending
import one.zerosixteen.stackconnect.core.resources.published_2ef4
import one.zerosixteen.stackconnect.core.resources.reply_templates
import one.zerosixteen.stackconnect.core.resources.review
import one.zerosixteen.stackconnect.core.resources.review_a64d
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.today_review_related_crash_spike
import one.zerosixteen.stackconnect.core.resources.write_a_reply
import one.zerosixteen.stackconnect.core.resources.your_reply
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import one.zerosixteen.stackconnect.feature.appstore.common.StatusLabelView
import one.zerosixteen.stackconnect.feature.appstore.common.asDateTime
import one.zerosixteen.stackconnect.feature.appstore.common.countryName
import one.zerosixteen.stackconnect.feature.appstore.common.rememberTextSharer
import one.zerosixteen.stackconnect.feature.appstore.templates.ReplyTemplates
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ReviewDetail(route: ReviewRoute, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<ReviewDetailViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val failure by viewModel.replyFailure.collectAsStateWithLifecycle()
    val isWide = currentWidthClass() >= WidthClass.EXPANDED
    var isReplying by rememberSaveable { mutableStateOf(false) }
    var picksTemplate by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    val shared = state.review?.let { sharedText(it, state.access.app?.name) }
    val subject = stringResource(
        Res.string.review_a64d,
        state.access.app
            ?.name
            .orEmpty(),
    ).trim()
    val review = state.review
    // The text lives here, so that a template, the pane and the dialog write in the same one.
    val draft = review?.let { key(it.responseBody) { rememberReplyDraft(it) } }

    val isInPage = isWide && (isReplying || review?.responseBody == null)

    fun reply() {
        val target = review ?: return
        val text = draft ?: return
        viewModel.reply(target, text.text.text.toString()) { isReplying = false }
    }
    FeatureScreen(viewModel, snackbar) {
        ReviewDetailScreen(
            state,
            snackbar,
            ReviewDetailActions(
                onBack = onBack,
                onShare = {
                    if (shared != null) {
                        viewModel.tap(AnalyticsButton.SHARE)
                        share(shared, subject)
                    }
                },
                onReply = {
                    viewModel.tap(if (review?.responseBody == null) AnalyticsButton.REPLY else AnalyticsButton.EDIT)
                    viewModel.startReply()
                    isReplying = true
                },
                onTemplates = {
                    viewModel.tap(AnalyticsButton.REPLY_TEMPLATES)
                    picksTemplate = true
                },
                onDelete = {
                    viewModel.tap(AnalyticsButton.DELETE)
                    isDeleting = true
                },
                onRetry = viewModel::search,
            ),
            composer = if (isInPage && draft != null) {
                {
                    InlineComposer(
                        state,
                        draft,
                        failure,
                        isWriting,
                        onTemplate = {
                            viewModel.tap(AnalyticsButton.REPLY_TEMPLATES)
                            draft.text.setTextAndPlaceCursorAtEnd(it.body)
                        },
                        onSend = ::reply,
                        onCancel = if (review.responseBody == null) {
                            null
                        } else {
                            {
                                draft.text.setTextAndPlaceCursorAtEnd(draft.original)
                                isReplying = false
                            }
                        },
                    )
                }
            } else {
                null
            },
        )
        if (isReplying && !isWide && draft != null) {
            TrackedScreen(AnalyticsScreen.REVIEW_REPLY) {
                ReplyDialog(review, state.access, draft, failure, isWriting, { reply() }) {
                    viewModel.tap(AnalyticsButton.CANCEL, AnalyticsScreen.REVIEW_REPLY)
                    draft.text.setTextAndPlaceCursorAtEnd(draft.original)
                    isReplying = false
                }
            }
        }
        if (picksTemplate) {
            ScreenScope {
                ReplyTemplates(
                    route.accountId,
                    onPick = {
                        picksTemplate = false
                        draft?.text?.setTextAndPlaceCursorAtEnd(it.body)
                        viewModel.startReply()
                        isReplying = true
                    },
                    onClose = { picksTemplate = false },
                )
            }
        }
        if (isDeleting && review != null) {
            DeleteReplyDialog({
                isDeleting = false
                viewModel.deleteReply(review)
            }) {
                viewModel.tap(AnalyticsButton.CANCEL)
                isDeleting = false
            }
        }
    }
}

@Immutable
internal class ReviewDetailActions(
    val onBack: (() -> Unit)? = {},
    val onShare: () -> Unit = {},
    val onReply: () -> Unit = {},
    val onTemplates: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** @param composer with room for it, the reply is written in the page and not over it. */
@Composable
internal fun ReviewDetailScreen(
    state: ReviewDetailState,
    snackbar: StackSnackbarState,
    actions: ReviewDetailActions,
    modifier: Modifier = Modifier,
    composer: (@Composable () -> Unit)? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.review),
            subtitle = state.access.app?.name,
            onBack = actions.onBack,
            actions = listOf(
                StackAction(
                    stringResource(Res.string.share),
                    StackIcons.Share,
                    isEnabled = state.review != null,
                    onClick = actions.onShare,
                ),
            ),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    val review = state.review
    when {
        state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

        review == null -> StackErrorState(stringResource(Res.string.android_review_missing), Modifier.padding(padding), actions.onRetry)

        else -> Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding.withExtra(top = Spacing.s, bottom = Spacing.xl))
                .imePadding()
                .padding(horizontal = screenMargin())
                .widthIn(max = MAX_WIDTH),
            Arrangement.spacedBy(Spacing.l),
        ) {
            state.crashSpikeVersion?.let {
                StackMessageCard(
                    stringResource(Res.string.today_review_related_crash_spike, it),
                    tone = StatusTone.ERROR,
                    icon = StackIcons.LocalFireDepartmentFilled,
                )
            }
            ReviewCard(review)
            if (review.responseBody != null) ReplyCard(review, state, actions, composer)
            when {
                review.responseBody != null || !state.access.canReply -> {}

                composer != null -> {
                    composer()
                }

                else -> {
                    ReplyButtons(state, actions)
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(review: CustomerReviewModel) = StackCard(title = stringResource(Res.string.customer_review)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), itemVerticalAlignment = Alignment.CenterVertically) {
        RatingStars(review.rating, size = 20.dp)
        review.createdDate?.let { Quiet(it.asDateTime()) }
    }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            review.title?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            review.body?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
    Quiet(listOfNotNull(review.reviewerNickname, countryName(review.territory)).joinToString(" · "))
}

@Composable
private fun ReplyCard(
    review: CustomerReviewModel,
    state: ReviewDetailState,
    actions: ReviewDetailActions,
    composer: (@Composable () -> Unit)?,
) {
    val isPending = review.responseState != null && review.responseState != PUBLISHED
    StackCard(title = stringResource(Res.string.your_reply), subtitle = stringResource(Res.string.developer_response)) {
        StatusLabelView(
            StatusLabel(
                UiText.of(if (isPending) Res.string.pending else Res.string.published_2ef4),
                if (isPending) StatusTone.WARNING else StatusTone.SUCCESS,
            ),
        )
        if (composer != null) {
            composer()
            return@StackCard
        }
        SelectionContainer { Text(review.responseBody.orEmpty(), style = MaterialTheme.typography.bodyLarge) }
        review.responseDate?.let { Quiet(it.asDateTime()) }
        if (state.access.canReply || state.canDeleteReply) {
            FlowRow(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (state.canDeleteReply) {
                    StackButton(stringResource(Res.string.delete_reply), actions.onDelete, emphasis = ButtonEmphasis.TEXT)
                }
                if (state.access.canReply) {
                    StackButton(stringResource(Res.string.edit_reply), actions.onReply, emphasis = ButtonEmphasis.TONAL)
                }
            }
        }
    }
}

@Composable
private fun ReplyButtons(state: ReviewDetailState, actions: ReviewDetailActions) = Column(
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackButton(stringResource(Res.string.write_a_reply), actions.onReply, emphasis = ButtonEmphasis.TONAL, icon = StackIcons.Reply)
        StackButton(stringResource(Res.string.reply_templates), actions.onTemplates, emphasis = ButtonEmphasis.OUTLINED)
    }
    state.access.traits
        ?.composeNote
        ?.let { Quiet(it.asString()) }
}

/** @param onCancel only for a reply that exists: an empty composer has nothing to go back to. */
@Composable
private fun InlineComposer(
    state: ReviewDetailState,
    draft: ReplyDraft,
    failure: UiText?,
    isSending: Boolean,
    onTemplate: (ReplyTemplateModel) -> Unit,
    onSend: () -> Unit,
    onCancel: (() -> Unit)?,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
    if (state.templates.isNotEmpty()) {
        StackFilterChipFlow(state.templates, { draft.text.text.toString() == it.body }, { it.title }, onTemplate)
    }
    failure?.let { StackInlineError(it.asString()) }
    ReplyField(draft, state.access, isSending)
    Row(Modifier.align(Alignment.End), Arrangement.spacedBy(Spacing.s)) {
        onCancel?.let { StackButton(stringResource(Res.string.cancel), it, emphasis = ButtonEmphasis.TEXT, enabled = !isSending) }
        StackButton(
            stringResource(if (onCancel == null) Res.string.send else Res.string.save),
            { if (draft.check(state.access.traits, state.access.isPlay)) onSend() },
            isBusy = isSending,
        )
    }
}

@Composable
private fun Quiet(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

/** The review as a message to a colleague. */
@Composable
private fun sharedText(review: CustomerReviewModel, app: String?): String = listOfNotNull(
    app?.let { stringResource(Res.string.android_review_app, it) },
    review.reviewerNickname?.let { stringResource(Res.string.android_review_from, it) },
    review.createdDate?.let { stringResource(Res.string.android_review_date, it.asDateTime()) },
    stringResource(Res.string.android_review_rating, review.rating),
    countryName(review.territory)?.let { stringResource(Res.string.android_review_country, it) },
    review.title?.ifBlank { null }?.let { "\n$it" },
    review.body,
    review.responseBody?.let { "\n" + stringResource(Res.string.android_review_reply, it) },
).joinToString("\n")

private const val PUBLISHED = "PUBLISHED"
private val MAX_WIDTH = 720.dp

// Previews

@Composable
private fun PreviewReview(state: ReviewDetailState) = PreviewTheme {
    ReviewDetailScreen(state.copy(isLoading = false), rememberStackSnackbarState(), ReviewDetailActions())
}

@StackScreenPreview
@Composable
private fun ReviewPreview() = PreviewReview(
    ReviewDetailState(review = previewReviews[0], access = ReviewAccess(canReply = true), crashSpikeVersion = "4.3.0"),
)

@StackScreenPreview
@Composable
private fun AnsweredReviewPreview() =
    PreviewReview(ReviewDetailState(review = previewReviews[1], access = ReviewAccess(canReply = true, canDelete = true)))

@StackScreenPreview
@Composable
private fun MissingReviewPreview() = PreviewReview(ReviewDetailState())
