package one.zerosixteen.stackconnect.feature.onboarding.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.not_now
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The words of one of the two steps. */
@Immutable
internal data class SheetStep(
    val eyebrow: String,
    val title: String,
    val message: String,
    val checks: List<String> = emptyList(),
    val primary: String,
)

/**
 * First why, then what to do: the frame of the notices that ask for something. Only its buttons close it. Back returns to
 * the first step, and does nothing there.
 *
 * @param icon the tile of both steps
 * @param onStep the step that shows, 1 or 2, each time it is another one
 * @param extra under the second step
 */
@Composable
internal fun TwoStepSheet(
    icon: DrawableResource,
    color: Color,
    first: SheetStep,
    second: SheetStep,
    onContinue: () -> Unit,
    onPrimary: () -> Unit,
    onNotNow: () -> Unit,
    onStep: @Composable (Int) -> Unit = {},
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    onStep(step)
    StackNoticeSheet(
        onBack = { step = 1 },
        footer = {
            TwoStepFooter(
                step,
                if (step == 1) first.primary else second.primary,
                onPrimary = {
                    if (step == 1) {
                        onContinue()
                        step = 2
                    } else {
                        onPrimary()
                    }
                },
                onNotNow,
            )
        },
    ) {
        TwoStepContent(icon, color, if (step == 1) first else second) { if (step == 2) extra() }
    }
}

@Composable
private fun TwoStepContent(
    icon: DrawableResource,
    color: Color,
    texts: SheetStep,
    extra: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier.fillMaxWidth().padding(start = Spacing.xl, top = Spacing.xl, end = Spacing.xl),
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    StackIconTile(icon, color, size = TILE)
    StackStepHeader(texts.title, eyebrow = texts.eyebrow, message = texts.message)
    if (texts.checks.isNotEmpty()) Column { texts.checks.forEach { StackBulletRow(it) } }
    extra()
}

/** The first step keeps the room of "Not now": the button would move under the finger, and a second tap would answer. */
@Composable
private fun TwoStepFooter(
    step: Int,
    primary: String,
    onPrimary: () -> Unit,
    onNotNow: () -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        .padding(horizontal = Spacing.xl, vertical = Spacing.l),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    StackPageDots(step - 1, STEPS)
    StackButton(primary, onPrimary, Modifier.fillMaxWidth(), size = ButtonSize.MEDIUM)
    Box(Modifier.heightIn(min = Sizes.minTarget)) {
        if (step == 2) StackButton(stringResource(Res.string.not_now), onNotNow, emphasis = ButtonEmphasis.TEXT)
    }
}

private val TILE = 56.dp
private const val STEPS = 2
