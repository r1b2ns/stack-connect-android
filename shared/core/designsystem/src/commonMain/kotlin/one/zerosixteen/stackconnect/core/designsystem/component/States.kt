package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_no_results_message
import one.zerosixteen.stackconnect.core.resources.choose_an_item_from_the_list
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.no_data_available
import one.zerosixteen.stackconnect.core.resources.no_internet_connection
import one.zerosixteen.stackconnect.core.resources.no_results_for
import one.zerosixteen.stackconnect.core.resources.nothing_selected
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.resources.share_error
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** Nothing to show, why, and the one thing to do about it. Scrolls when the text is large. */
@Composable
fun StackEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: DrawableResource? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                // What it is in may scroll already, as a bottom sheet does.
                .then(if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .heightIn(min = if (constraints.hasBoundedHeight) maxHeight else 0.dp)
                .padding(horizontal = screenMargin(), vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
        ) {
            if (icon != null) StackIcon(icon, contentDescription = null, size = Sizes.iconHero, tint = variant)
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (message != null) {
                Text(
                    message,
                    Modifier.widthIn(max = MAX_TEXT_WIDTH),
                    style = MaterialTheme.typography.bodyMedium,
                    color = variant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionText != null && onAction != null) StackButton(actionText, onAction, Modifier.padding(top = Spacing.s))
            extra?.invoke(this)
        }
    }
}

private val MAX_TEXT_WIDTH = 400.dp

/** The first load failed. [onShare] sends the report of the error through the share sheet. */
@Composable
fun StackErrorState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    StackEmptyState(
        title = stringResource(Res.string.error),
        modifier = modifier,
        message = message,
        icon = StackIcons.Error,
        actionText = stringResource(Res.string.retry_9420),
        onAction = onRetry,
    ) {
        extra?.invoke(this)
        if (onShare != null) {
            StackButton(stringResource(Res.string.share_error), onShare, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Share)
        }
    }
}

@Composable
fun StackNoResults(query: String, modifier: Modifier = Modifier) {
    StackEmptyState(
        title = stringResource(Res.string.no_results_for, query),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        message = stringResource(Res.string.android_no_results_message),
        icon = StackIcons.Search,
    )
}

/** The detail pane before anything is picked. */
@Composable
fun StackNothingSelected(modifier: Modifier = Modifier) {
    StackEmptyState(
        title = stringResource(Res.string.nothing_selected),
        modifier = modifier,
        message = stringResource(Res.string.choose_an_item_from_the_list),
        icon = StackIcons.ViewSidebar,
    )
}

/** A small indicator that says what it waits for. Nothing shows for waits under 200 ms. */
@Composable
fun StackProgress(label: String, modifier: Modifier = Modifier, size: Dp = Sizes.icon) {
    if (isAfterDelay()) {
        CircularProgressIndicator(modifier.size(size).semantics { contentDescription = label }, strokeWidth = 3.dp)
    } else {
        Spacer(modifier.size(size))
    }
}

/** The first load of a screen without a skeleton. */
@Composable
fun StackLoading(modifier: Modifier = Modifier, label: String = stringResource(Res.string.loading)) {
    Box(modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) { StackProgress(label, size = 48.dp) }
}

@Composable
private fun isAfterDelay(): Boolean {
    var isLate by remember { mutableStateOf(false) }
    // Screenshots and previews show the state itself.
    if (LocalInspectionMode.current) return true
    LaunchedEffect(Unit) {
        delay(MIN_WAIT_MILLIS)
        isLate = true
    }
    return isLate
}

private const val MIN_WAIT_MILLIS = 200L

/** Rows of a list that loads for the first time, in the shape of the real ones. */
@Composable
fun StackSkeletonRows(modifier: Modifier = Modifier, count: Int = 6, label: String = stringResource(Res.string.loading)) {
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }) {
        repeat(count) { index ->
            StackRow(
                position = RowPosition(index, count),
                leading = { StackSkeleton(Modifier.size(40.dp), MaterialTheme.shapes.small) },
                supporting = { StackSkeleton(Modifier.padding(top = Spacing.xs).width(180.dp).height(12.dp)) },
            ) { StackSkeleton(Modifier.width(120.dp).height(16.dp)) }
        }
    }
}

/** One piece of a skeleton. It breathes, unless the user turned animations off. */
@Composable
fun StackSkeleton(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.extraSmall) {
    val opacity = if (LocalReducedMotion.current || LocalInspectionMode.current) 1f else breathing()
    Box(modifier.graphicsLayer { alpha = opacity }.background(MaterialTheme.colorScheme.surfaceContainerHighest, shape))
}

@Composable
private fun breathing(): Float {
    val opacity by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "opacity",
    )
    return opacity
}

/**
 * Loading, error or content. The first two only show while there is nothing else: with data on screen a failed
 * sync is a snackbar or a [StackInlineError].
 */
@Composable
fun StackLoadable(
    isLoading: Boolean,
    hasContent: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onShareError: (() -> Unit)? = null,
    loading: @Composable () -> Unit = { StackLoading() },
    content: @Composable () -> Unit,
) {
    val phase = when {
        hasContent -> Phase.CONTENT
        errorMessage != null -> Phase.ERROR
        isLoading -> Phase.LOADING
        else -> Phase.CONTENT
    }
    Crossfade(phase, modifier, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "loadable") { current ->
        when (current) {
            Phase.CONTENT -> content()
            Phase.LOADING -> loading()
            Phase.ERROR -> StackErrorState(errorMessage.orEmpty(), onRetry = onRetry, onShare = onShareError)
        }
    }
}

private enum class Phase { LOADING, ERROR, CONTENT }

/** A failure above content that stays. */
@Composable
fun StackInlineError(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
) {
    StackMessageCard(
        message,
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        tone = StatusTone.ERROR,
        actions = if (onRetry == null && onShare == null) {
            null
        } else {
            (
                {
                    val colors = MaterialTheme.colorScheme.onErrorContainer
                    CompositionLocalProvider(LocalContentColor provides colors) {
                        if (onRetry != null) {
                            StackButton(
                                stringResource(Res.string.retry_9420),
                                onRetry,
                                emphasis = ButtonEmphasis.TEXT,
                                isDestructive = true,
                            )
                        }
                        if (onShare != null) {
                            StackButton(
                                stringResource(Res.string.share_error),
                                onShare,
                                emphasis = ButtonEmphasis.TEXT,
                                isDestructive = true,
                            )
                        }
                    }
                }
            )
        },
    )
}

/** A card or a chart without data keeps its size. */
@Composable
fun StackNoData(modifier: Modifier = Modifier, message: String = stringResource(Res.string.no_data_available), height: Dp = 80.dp) {
    Box(modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.Center) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The device has no connection. The shell shows it once, above every screen. */
@Composable
fun StackOfflineBanner(isOffline: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(isOffline, modifier, expandVertically() + fadeIn(), shrinkVertically() + fadeOut()) {
        // Below the status bar, whose icons are drawn for the surface of the app.
        Surface(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
            color = scheme.inverseSurface,
            contentColor = scheme.inverseOnSurface,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = Spacing.l, vertical = Spacing.xs)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StackIcon(StackIcons.WifiOff, contentDescription = null, size = Sizes.iconInText.scaledWithText())
                Text(stringResource(Res.string.no_internet_connection), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** An action succeeded and the flow ends here. */
@Composable
fun StackDoneState(
    title: String,
    message: String,
    buttonText: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.SUCCESS,
    icon: DrawableResource = StackIcons.CheckCircleFilled,
) {
    val colors = tone.colors
    Column(
        // It takes the place of a form: TalkBack says that it is done.
        modifier
            .fillMaxWidth()
            .namesPane(title)
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Box(Modifier.size(72.dp).background(colors.container, CircleShape), contentAlignment = Alignment.Center) {
            StackIcon(icon, contentDescription = null, size = Sizes.iconHero, tint = colors.onContainer)
        }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        StackButton(buttonText, onButton, Modifier.padding(top = Spacing.s))
    }
}

/**
 * A screen that needs the user first: a permission, a new sign-in, a feature to turn on. [notice] says what comes
 * next, [feedback] what the last try gave.
 */
@Composable
fun StackPermissionRequest(
    title: String,
    message: String,
    primaryText: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawableResource = StackIcons.Lock,
    notice: String? = null,
    feedback: String? = null,
    isWorking: Boolean = false,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    StackEmptyState(title, modifier, message, icon) {
        if (notice != null) StackNoticeRow(notice, Modifier.widthIn(max = MAX_TEXT_WIDTH))
        if (feedback != null) {
            Text(
                feedback,
                Modifier.widthIn(max = MAX_TEXT_WIDTH).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        StackButton(primaryText, onPrimary, Modifier.padding(top = Spacing.s), isBusy = isWorking)
        if (secondaryText != null && onSecondary != null) StackButton(secondaryText, onSecondary, emphasis = ButtonEmphasis.TEXT)
    }
}

enum class SyncStatus { SYNCING, SYNCED, FAILED }

@Composable
fun StackSyncStatus(status: SyncStatus, text: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (status) {
            SyncStatus.SYNCING -> CircularProgressIndicator(Modifier.size(Sizes.icon).clearAndSetSemantics { }, strokeWidth = 3.dp)
            SyncStatus.SYNCED -> StackIcon(StackIcons.CheckCircle, contentDescription = null, tint = StatusTone.SUCCESS.colors.color)
            SyncStatus.FAILED -> StackIcon(StackIcons.SyncProblem, contentDescription = null, tint = StatusTone.ERROR.colors.color)
        }
        Text(text, style = MaterialTheme.typography.labelMedium)
        if (status == SyncStatus.FAILED && onRetry != null) {
            StackButton(stringResource(Res.string.retry_9420), onRetry, emphasis = ButtonEmphasis.TEXT)
        }
    }
}

@StackScreenPreview
@Composable
private fun EmptyPreview() = PreviewTheme {
    StackEmptyState("No accounts", message = "Connect one to see your apps here.", actionText = "Add account", onAction = {})
}

@StackScreenPreview
@Composable
private fun ErrorPreview() = PreviewTheme { StackErrorState("The server did not answer.", onRetry = {}, onShare = {}) }

@StackPreview
@Composable
private fun SmallStatesPreview() = PreviewTheme {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackOfflineBanner(isOffline = true)
        StackSkeletonRows(count = 3)
        StackInlineError("The last sync failed.", Modifier.padding(horizontal = Spacing.l), onRetry = {})
        StackNoData()
        StackSyncStatus(SyncStatus.FAILED, "Sync failed", onRetry = {})
        StackDoneState("Review sent", "The author gets a notification.", "Done", onButton = {})
    }
}
