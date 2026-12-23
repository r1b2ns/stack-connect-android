package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.text.input.KeyboardCapitalization
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviews
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_reply_empty
import one.zerosixteen.stackconnect.core.resources.android_too_long
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.edit_reply
import one.zerosixteen.stackconnect.core.resources.longer_replies_may_be_rejected
import one.zerosixteen.stackconnect.core.resources.reply_to_review
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.your_reply
import org.jetbrains.compose.resources.stringResource

/** What the user is writing to a review. It survives a rotation and the end of the process. */
@Stable
internal class ReplyDraft(val text: TextFieldState, val original: String) {
    var error: UiText? by mutableStateOf(null)
        private set

    val hasChanges: Boolean get() = text.text.toString() != original

    /** A store that only refuses long replies sometimes gets them. */
    fun check(traits: CustomerReviews.Traits?, isPlay: Boolean): Boolean {
        val limit = traits?.replyLimit
        error = when {
            text.text.isBlank() -> UiText.of(Res.string.android_reply_empty)
            limit != null && !isPlay && text.text.length > limit -> UiText.of(Res.string.android_too_long, limit)
            else -> null
        }
        return error == null
    }
}

/** @param start a template, or `null` to go on with the reply the review has. */
@Composable
internal fun rememberReplyDraft(review: CustomerReviewModel, start: String? = null): ReplyDraft {
    val original = review.responseBody.orEmpty()
    val text = rememberTextFieldState(start ?: original)
    return remember(text, original) { ReplyDraft(text, original) }
}

/** The answer to a review, with the review on top. */
@Composable
internal fun ReplyDialog(
    review: CustomerReviewModel,
    access: ReviewAccess,
    draft: ReplyDraft,
    failure: UiText?,
    isSending: Boolean,
    onSend: (String) -> Unit,
    onClose: () -> Unit,
) {
    val isEdit = review.responseBody != null
    StackFormDialog(
        stringResource(if (isEdit) Res.string.edit_reply else Res.string.reply_to_review),
        onClose,
        stringResource(if (isEdit) Res.string.save else Res.string.send),
        { if (draft.check(access.traits, access.isPlay)) onSend(draft.text.text.toString()) },
        draft.hasChanges,
        isSaving = isSending,
    ) { padding ->
        StackFormColumn(padding) {
            StackCard {
                RatingStars(review.rating)
                review.title?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                review.body?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            failure?.let { StackInlineError(it.asString()) }
            ReplyField(draft, access, isSending)
        }
    }
}

@Composable
internal fun ReplyField(draft: ReplyDraft, access: ReviewAccess, isSending: Boolean, modifier: Modifier = Modifier) {
    val limit = access.traits?.replyLimit
    val isLong = access.isPlay && limit != null && draft.text.text.length > limit
    StackTextField(
        draft.text,
        stringResource(Res.string.your_reply),
        modifier,
        supportingText = if (isLong) {
            stringResource(Res.string.longer_replies_may_be_rejected)
        } else {
            access.traits?.replyVisibilityNote?.asString()
        },
        errorText = draft.error?.asString(),
        limit = limit,
        enabled = !isSending,
        minLines = 6,
        maxLines = Int.MAX_VALUE,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
}

@StackScreenPreview
@Composable
private fun ReplyPreview() = PreviewTheme {
    ReplyDialog(previewReviews[1], ReviewAccess(), rememberReplyDraft(previewReviews[1]), failure = null, isSending = false, {}, {})
}
