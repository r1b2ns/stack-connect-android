@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.next
import one.zerosixteen.stackconnect.core.resources.page_of
import one.zerosixteen.stackconnect.core.resources.skip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The top of one step of a flow. TalkBack says its title when the step takes the place of another one. */
@Composable
fun StackStepHeader(title: String, modifier: Modifier = Modifier, eyebrow: String? = null, message: String? = null) {
    Column(modifier.fillMaxWidth().namesPane(title), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (eyebrow != null) Text(eyebrow, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** How far a flow is, under its app bar. [label] says it: "Step 2 of 5". */
@Composable
fun StackStepProgress(current: Int, total: Int, label: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }) {
        StackProgressBar(if (total == 0) 0f else current / total.toFloat())
    }
}

/** The pages of a walkthrough. The current dot is wider. Swiping and the buttons change the page: dots are not controls. */
@Composable
fun StackPageDots(current: Int, total: Int, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.page_of, current + 1, total)
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.clearAndSetSemantics {
            contentDescription = label
            // The button that turns the page keeps the focus: this says that it did something.
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        repeat(total) { index ->
            val width by animateDpAsState(
                if (index ==
                    current
                ) {
                    24.dp
                } else {
                    8.dp
                },
                MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "dot",
            )
            Box(Modifier.width(width).height(8.dp).background(if (index == current) scheme.primary else scheme.outlineVariant, CircleShape))
        }
    }
}

/** A line of what something offers. */
@Composable
fun StackBulletRow(text: String, modifier: Modifier = Modifier, icon: DrawableResource = StackIcons.Check) {
    val line = with(LocalDensity.current) {
        MaterialTheme.typography.bodyLarge.lineHeight
            .toDp()
    }
    Row(modifier.fillMaxWidth().padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Box(Modifier.height(line), contentAlignment = Alignment.Center) {
            StackIcon(icon, contentDescription = null, size = Sizes.iconSmall.scaledWithText(), tint = MaterialTheme.colorScheme.primary)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * The bottom of a step: the action that goes on and, below, the one that does not.
 *
 * @param primaryEmphasis less than filled when going on means to skip what the step asks for
 */
@Composable
fun StackFlowActions(
    primaryText: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimaryBusy: Boolean = false,
    isPrimaryEnabled: Boolean = true,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
    primaryEmphasis: ButtonEmphasis = ButtonEmphasis.FILLED,
    accessory: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = screenMargin(), vertical = Spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        accessory?.invoke()
        StackButton(
            primaryText,
            onPrimary,
            Modifier.fillMaxWidth(),
            emphasis = primaryEmphasis,
            size = ButtonSize.MEDIUM,
            enabled = isPrimaryEnabled,
            isBusy = isPrimaryBusy,
        )
        if (secondaryText != null && onSecondary != null) StackButton(secondaryText, onSecondary, emphasis = ButtonEmphasis.TEXT)
    }
}

/** A short walkthrough: swipe or use the button, which ends it on the last page. */
@Composable
fun StackPagedSteps(
    pager: PagerState,
    finishText: String,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    skipText: String? = null,
    onSkip: (() -> Unit)? = null,
    nextText: String = stringResource(Res.string.next),
    onNext: () -> Unit = {},
    page: @Composable (index: Int, isActive: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == pager.pageCount - 1
    Column(modifier) {
        HorizontalPager(pager, Modifier.weight(1f, fill = false)) { index -> page(index, index == pager.settledPage) }
        StackFlowActions(
            primaryText = if (isLast) finishText else nextText,
            onPrimary = {
                if (isLast) {
                    onFinish()
                } else {
                    onNext()
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            },
            secondaryText = skipText.takeUnless { isLast },
            onSecondary = onSkip,
            accessory = { StackPageDots(pager.currentPage, pager.pageCount) },
        )
    }
}

/** What a tab is about, on the first visit. Swiping it down is the same as [onSkip]. */
@Composable
fun StackIntroSheet(
    pager: PagerState,
    finishText: String,
    onFinish: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onNext: () -> Unit = {},
    page: @Composable (index: Int, isActive: Boolean) -> Unit,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()

    fun closeThen(action: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { action() }
    }
    CountsAsOpenWindow()
    ModalBottomSheet(onDismiss, modifier, sheet) {
        OwnWindow {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = screenMargin()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.page_of, pager.currentPage + 1, pager.pageCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StackButton(stringResource(Res.string.skip), { closeThen(onSkip) }, emphasis = ButtonEmphasis.TEXT)
            }
            StackPagedSteps(
                pager,
                finishText,
                onFinish = { closeThen(onFinish) },
                nextText = stringResource(Res.string.continue_text),
                onNext = onNext,
                page = page,
            )
        }
    }
}

/** One page of a walkthrough. It scrolls when the text is large. */
@Composable
fun StackStepPage(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = screenMargin(), vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (icon != null) StackIcon(icon, contentDescription = null, size = Sizes.iconHero, tint = MaterialTheme.colorScheme.primary)
        content()
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            message,
            Modifier.widthIn(max = Sizes.maxButtonWidth),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The drawing area of an intro page. It loops while its page is on screen: [content] gets whether the final state
 * shows, which it always does when the user turned animations off. Decorative: TalkBack skips it.
 */
@Composable
fun StackIntroStage(isActive: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.(isShown: Boolean) -> Unit) {
    val isStill = LocalReducedMotion.current || LocalInspectionMode.current
    var isShown by remember { mutableStateOf(isStill) }
    LaunchedEffect(isActive, isStill) {
        if (isStill) {
            isShown = true
            return@LaunchedEffect
        }
        while (isActive) {
            isShown = true
            delay(STAGE_HOLD_MILLIS)
            isShown = false
            delay(STAGE_REST_MILLIS)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            // With large text the drawing is taller: it grows instead of losing its edges.
            .heightIn(min = 200.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = Spacing.l)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) { content(isShown) }
}

private const val STAGE_HOLD_MILLIS = 3_400L
private const val STAGE_REST_MILLIS = 900L

/** A name and its price. [price] comes from the store: `null` shows the name alone, never a made-up price. */
@Composable
fun StackPriceCard(
    title: String,
    price: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    tag: String? = null,
) {
    StackOptionCard(title, onClick, modifier, message = price, fact = note, isSelected = isSelected, tag = tag)
}

/** How a long operation that locks the app goes. */
@Immutable
data class BlockingStep(val id: String, val title: String, val state: StepState, val stateLabel: String, val detail: String? = null)

/**
 * An operation that must not be interrupted. Back and taps outside do nothing until it ends.
 *
 * @param extra above the steps, such as the items the running step goes through.
 */
@Composable
fun StackBlockingTask(
    title: String,
    subtitle: String,
    progress: Float,
    counterText: String,
    steps: List<BlockingStep>,
    footer: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null,
) {
    CountsAsOpenWindow()
    Dialog(onDismissRequest = {
    }, fullScreenDialogProperties(dismissOnBackPress = false)) {
        FullScreenDialogSystemBars()
        Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(screenMargin()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = Sizes.maxContentWidth).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    leading?.invoke()
                    StackStepHeader(title, message = subtitle)
                    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                        StackProgressBar(progress)
                        Text(counterText, Modifier.padding(top = Spacing.s), style = MaterialTheme.typography.labelMedium.tabularNumbers())
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        steps.forEach { StackProgressStepRow(it.title, it.state, it.stateLabel, detail = it.detail) }
                        // The margin is around everything here.
                        extra?.let { CompositionLocalProvider(LocalGroupMargin provides 0.dp, it) }
                    }
                    Text(footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** What a step of a guide lets the user do. */
@Immutable
data class GuideAction(val label: String, val isExternal: Boolean, val onClick: () -> Unit)

@Immutable
data class GuideStep(val text: String, val detail: String? = null, val action: GuideAction? = null)

@Immutable
data class GuideBlock(val title: String, val icon: DrawableResource, val steps: List<GuideStep>)

/** How to do something outside the app, step by step. */
@Composable
fun StackGuide(blocks: List<GuideBlock>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        blocks.forEach { block ->
            StackCard(title = block.title, icon = block.icon) {
                block.steps.forEachIndexed { index, step ->
                    StackNumberedStepRow(
                        index + 1,
                        step.text,
                        detail = step.detail,
                        accessory = step.action?.let { action ->
                            {
                                if (action.isExternal) {
                                    StackExternalLink(action.label, action.onClick)
                                } else {
                                    StackButton(action.label, action.onClick, emphasis = ButtonEmphasis.OUTLINED)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@StackPreview
@Composable
private fun FlowsPreview() = PreviewTheme {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackStepProgress(2, 5, "Step 2 of 5")
        StackStepHeader("Connect your first account", Modifier.padding(horizontal = Spacing.l), "Step 2", "Your keys stay on this device.")
        StackBulletRow("Alerts when a review changes", Modifier.padding(horizontal = Spacing.l))
        StackFlowActions("Continue", onPrimary = {}, secondaryText = "Not now", onSecondary = {}, accessory = { StackPageDots(1, 4) })
    }
}
