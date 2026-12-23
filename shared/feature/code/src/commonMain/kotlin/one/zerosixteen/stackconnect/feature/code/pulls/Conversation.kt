package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import kotlin.time.Instant

/** One comment of a conversation, taken out of its thread to be read in the order it was written. */
@Immutable
data class ConversationItem(
    val thread: CodeReviewThread,
    val comment: CodeReviewComment,
    /** The first one somebody else wrote since the last visit: a divider goes above. */
    val startsNew: Boolean = false,
) {
    val isReply: Boolean get() = thread.comments.first().id != comment.id
    val isLast: Boolean get() = thread.comments.last().id == comment.id
    val key: String get() = "${thread.id}/${comment.id}"
}

/** Oldest first; one without a date is older than any. */
internal fun List<CodeReviewThread>.toConversation(lastVisit: Instant?): List<ConversationItem> {
    val items = flatMap { thread -> thread.comments.map { ConversationItem(thread, it) } }
        .sortedBy { it.comment.createdAt ?: Instant.DISTANT_PAST }
    val firstNew = lastVisit?.let { visit ->
        items.indexOfFirst { item -> !item.comment.isViewer && item.comment.createdAt?.let { it > visit } == true }
    } ?: -1
    return if (firstNew < 0) items else items.mapIndexed { index, item -> if (index == firstNew) item.copy(startsNew = true) else item }
}

/** A comment of the viewer with this text that was not there before: the one whose answer never came. */
internal fun List<CodeReviewThread>.sentComment(body: String, known: Set<String>): ConversationItem? =
    flatMap { thread -> thread.comments.map { ConversationItem(thread, it) } }
        .lastOrNull { it.comment.isViewer && it.comment.id !in known && it.comment.body.trim() == body.trim() }

internal val List<CodeReviewThread>.commentIds: Set<String> get() = flatMap { it.comments }.map { it.id }.toSet()
