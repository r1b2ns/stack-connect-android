package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_your
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_reply
import one.zerosixteen.stackconnect.core.resources.replied
import one.zerosixteen.stackconnect.core.resources.widget_out_of_5_stars
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** One stop for TalkBack: "4 out of 5 stars". */
@Composable
internal fun RatingStars(rating: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val text = stringResource(Res.string.widget_out_of_5_stars, rating)
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        repeat(MAX_RATING) { index ->
            StackIcon(
                if (index < rating) StackIcons.StarFilled else StackIcons.Star,
                contentDescription = null,
                size = size,
                tint = if (index < rating) StatusTone.WARNING.colors.color else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/** Their stars, when, and what they wrote. [below] is what the list lets do with it. */
@Composable
internal fun ReviewRow(
    review: CustomerReviewModel,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    isSelected: Boolean? = null,
    lines: Int = 3,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) = StackRow(
    modifier,
    RowAction.Click(isSelected, onOpen),
    position,
    trailing = trailing,
    overline = {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            RatingStars(review.rating)
            review.createdDate?.let { Text(it.asDate()) }
        }
    },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            review.body?.ifBlank { null }?.let { Text(it, maxLines = lines, overflow = TextOverflow.Ellipsis) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), itemVerticalAlignment = Alignment.CenterVertically) {
                review.reviewerNickname?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                if (review.responseBody != null) StatusLabelView(StatusLabel(UiText.of(Res.string.replied), StatusTone.SUCCESS))
            }
            if (below != null) Box(Modifier.align(Alignment.End)) { below() }
        }
    },
    name = review.title?.ifBlank { null } ?: review.reviewerNickname,
) {
    // Google Play reviews have no title.
    review.title?.ifBlank { null }?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
internal fun DeleteReplyDialog(onDelete: () -> Unit, onClose: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.delete_reply),
    message = stringResource(Res.string.are_you_sure_you_want_to_delete_your),
    confirmText = stringResource(Res.string.delete),
    onConfirm = onDelete,
    onDismiss = onClose,
    isDestructive = true,
)

private const val MAX_RATING = 5

internal val previewReviews = listOf(
    CustomerReviewModel(
        "1",
        5,
        "Saved my weekend",
        "The offline map kept me on the right fork. The elevation profile is spot on.",
        "ridgewalker",
        Instant.parse("2026-01-09T10:00:00Z"),
        "USA",
    ),
    CustomerReviewModel(
        "2",
        2,
        "Download keeps failing",
        "The region download stops at 70% every time. Tried on two networks.",
        "hikerjoe",
        Instant.parse("2026-01-06T10:00:00Z"),
        "CHE",
        responseId = "r",
        responseBody = "Sorry about that! The next version can resume downloads.",
        responseState = "PUBLISHED",
        responseDate = Instant.parse("2026-01-07T10:00:00Z"),
    ),
)
