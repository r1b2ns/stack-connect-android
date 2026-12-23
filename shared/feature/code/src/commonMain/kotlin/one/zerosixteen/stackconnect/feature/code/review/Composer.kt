package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_review_comment_empty
import one.zerosixteen.stackconnect.core.resources.code_issues_someone
import one.zerosixteen.stackconnect.core.resources.code_review_add_to_review
import one.zerosixteen.stackconnect.core.resources.code_review_composer_edit_title
import one.zerosixteen.stackconnect.core.resources.code_review_composer_field
import one.zerosixteen.stackconnect.core.resources.code_review_composer_line
import one.zerosixteen.stackconnect.core.resources.code_review_composer_note
import one.zerosixteen.stackconnect.core.resources.code_review_composer_reply_note
import one.zerosixteen.stackconnect.core.resources.code_review_composer_reply_title
import one.zerosixteen.stackconnect.core.resources.code_review_composer_reply_to
import one.zerosixteen.stackconnect.core.resources.code_review_composer_title
import one.zerosixteen.stackconnect.core.resources.code_review_send_now
import one.zerosixteen.stackconnect.core.resources.code_review_send_reply
import one.zerosixteen.stackconnect.core.resources.code_review_toast_replied
import one.zerosixteen.stackconnect.core.resources.code_review_toast_sent
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeScreenLayer
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies
import one.zerosixteen.stackconnect.feature.code.pulls.commentIds
import one.zerosixteen.stackconnect.feature.code.pulls.sentComment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What a comment is about. It survives the process, with what was typed. */
@Serializable
sealed interface ComposerRequest {
    /** The line of code the comment is about. */
    val code: String?

    @Serializable
    data class NewComment(val position: CodeReviewLinePosition, override val code: String?) : ComposerRequest

    @Serializable
    data class Edit(val id: String, val position: CodeReviewLinePosition, val body: String, override val code: String?) : ComposerRequest

    @Serializable
    data class Reply(val threadId: String, val author: String?, val body: String, override val code: String? = null) : ComposerRequest
}

internal val composerSaver: Saver<ComposerRequest?, String> = Saver(
    save = { request -> request?.let { Json.encodeToString(ComposerRequest.serializer(), it) }.orEmpty() },
    restore = { text -> text.ifEmpty { null }?.let { Json.decodeFromString(ComposerRequest.serializer(), it) } },
)

/** Writes comments: some wait for the review, the others go at once. */
class ComposerViewModel(
    target: RepositoryRef,
    number: Int,
    hosts: CodeHosts,
    private val dependencies: PullDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_FILE_DIFF, target) {
    private val pull = dependencies.store.of(target, number)
    private val kind = mapOf(AnalyticsParameterKey.KIND to host.raw.analytics)

    /** Keeps the comment on the device until the review is sent. */
    fun keep(request: ComposerRequest, body: String, onDone: () -> Unit) {
        tap(AnalyticsButton.ADD_TO_REVIEW)
        single {
            val outcome = when (request) {
                is ComposerRequest.NewComment -> dependencies.reviews.addComment(pull.key, request.position, body)
                is ComposerRequest.Edit -> dependencies.reviews.updateComment(pull.key, request.id, body)
                is ComposerRequest.Reply -> return@single
            }
            if (outcome is Outcome.Failure) show(outcome.error.toProblem(host)) else onDone()
        }
    }

    fun send(request: ComposerRequest, body: String, onDone: (StringResource) -> Unit) {
        when (request) {
            is ComposerRequest.NewComment -> sendLine(request.position, body, null, onDone)
            is ComposerRequest.Edit -> sendLine(request.position, body, request.id, onDone)
            is ComposerRequest.Reply -> reply(request, body, onDone)
        }
    }

    /** @param pendingId the comment of the review that goes now, on its own. */
    private fun sendLine(position: CodeReviewLinePosition, body: String, pendingId: String?, onDone: (StringResource) -> Unit) {
        val detail = pull.detail.value.value ?: return
        if (isWriting.value) return
        tap(AnalyticsButton.SEND_COMMENT_NOW)
        val known = pull.threads.value.value
            .orEmpty()
            .commentIds
        write<CodeReviewThread?>(
            CodeHostWrite.REVIEWS,
            AnalyticsAction.SEND_REVIEW_COMMENT,
            Operation.REVIEW,
            kind,
            recover = { recovered(body, known) },
            change = { pullRequests.addLineComment(it, detail, position, body) },
        ) { thread ->
            thread?.let(pull::add)
            pendingId?.let { val _ = dependencies.reviews.removeComment(pull.key, it) }
            onDone(Res.string.code_review_toast_sent)
        }
    }

    private fun reply(request: ComposerRequest.Reply, body: String, onDone: (StringResource) -> Unit) {
        val detail = pull.detail.value.value ?: return
        val thread = pull.threads.value.value
            ?.firstOrNull { it.id == request.threadId } ?: return
        if (isWriting.value) return
        val known = pull.threads.value.value
            .orEmpty()
            .commentIds
        write<CodeReviewComment?>(
            CodeHostWrite.REVIEWS,
            AnalyticsAction.REPLY_REVIEW_THREAD,
            Operation.REVIEW,
            kind,
            recover = { recovered(body, known) },
            change = { pullRequests.reply(it, detail, thread, body) },
        ) { comment ->
            comment?.let { pull.addReply(thread.id, it) }
            onDone(Res.string.code_review_toast_replied)
        }
    }

    /** The answer never came: the comment is there, or it was not sent. */
    private suspend fun <T> recovered(body: String, known: Set<String>): Outcome<T?>? =
        pull
            .readThreads()
            .getOrNull()
            ?.sentComment(body, known)
            ?.let { Outcome.Success(null) }
}

/** @param onDone the sheet closed with this to tell, `null` when nothing was sent. */
@Composable
internal fun Composer(
    target: RepositoryRef,
    number: Int,
    request: ComposerRequest,
    navigator: Navigator,
    onClose: () -> Unit,
    onDone: (StringResource?) -> Unit,
) = ScreenScope {
    val viewModel = koinViewModel<ComposerViewModel> { parametersOf(target, number) }
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val initial = (request as? ComposerRequest.Edit)?.body.orEmpty()
    val text = rememberTextFieldState(initial)
    CodeScreenLayer(viewModel, navigator) {
        ComposerSheet(
            request,
            text,
            hasChanges = text.text.toString() != initial,
            isSending,
            onKeep = { viewModel.keep(request, text.text.toString().trim()) { onDone(null) } },
            onSend = { viewModel.send(request, text.text.toString().trim(), onDone) },
            onClose = onClose,
        )
    }
}

@Composable
private fun ComposerSheet(
    request: ComposerRequest,
    text: TextFieldState,
    hasChanges: Boolean,
    isSending: Boolean,
    onKeep: () -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    var showsEmpty by rememberSaveable { mutableStateOf(false) }
    val isReply = request is ComposerRequest.Reply
    val check = { action: () -> Unit -> if (text.text.isBlank()) showsEmpty = true else action() }
    // A form of its own on every window: a sheet would go away with what was typed.
    StackFormDialog(
        composerTitle(request),
        onClose = { if (!isSending) onClose() },
        confirmText = null,
        onConfirm = {},
        hasChanges = hasChanges,
        isSaving = isSending,
        bottomBar = {
            StackFlowActions(
                stringResource(
                    when (request) {
                        is ComposerRequest.NewComment -> Res.string.code_review_add_to_review
                        is ComposerRequest.Edit -> Res.string.save
                        is ComposerRequest.Reply -> Res.string.code_review_send_reply
                    },
                ),
                { check(if (isReply) onSend else onKeep) },
                isPrimaryBusy = isSending,
                secondaryText = if (isReply) null else stringResource(Res.string.code_review_send_now),
                onSecondary = if (isReply) null else ({ check(onSend) }),
            )
        },
    ) { padding ->
        StackFormColumn(padding) {
            if (request is ComposerRequest.Reply) {
                Text(
                    stringResource(
                        Res.string.code_review_composer_reply_to,
                        request.author ?: stringResource(Res.string.code_issues_someone),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(request.body, style = MaterialTheme.typography.bodyMedium, maxLines = QUOTED_LINES, overflow = TextOverflow.Ellipsis)
            }
            request.code?.let { StackCodeBlock(it) }
            StackTextField(
                text,
                stringResource(Res.string.code_review_composer_field),
                errorText = stringResource(Res.string.android_code_review_comment_empty).takeIf { showsEmpty && text.text.isBlank() },
                enabled = !isSending,
                minLines = 4,
                maxLines = 10,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            StackSectionFooter(
                stringResource(if (isReply) Res.string.code_review_composer_reply_note else Res.string.code_review_composer_note),
            )
        }
    }
}

private const val QUOTED_LINES = 3

@Composable
private fun composerTitle(request: ComposerRequest): String = when (request) {
    is ComposerRequest.NewComment -> {
        val line = request.position.newLine ?: request.position.oldLine
        line?.let { stringResource(Res.string.code_review_composer_line, it) } ?: stringResource(Res.string.code_review_composer_title)
    }

    is ComposerRequest.Edit -> {
        stringResource(Res.string.code_review_composer_edit_title)
    }

    is ComposerRequest.Reply -> {
        stringResource(Res.string.code_review_composer_reply_title)
    }
}

@StackScreenPreview
@Composable
private fun ComposerPreview() = PreviewTheme {
    val position = CodeReviewLinePosition("Map.swift", newLine = 12, side = CodeReviewLineSide.NEW)
    ComposerSheet(ComposerRequest.NewComment(position, "let maxRegions = 12"), TextFieldState("Why 12?"), true, false, {}, {}, {})
}
