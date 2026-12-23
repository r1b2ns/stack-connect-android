package one.zerosixteen.stackconnect.feature.authenticator.intro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroStage
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressRing
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepPage
import one.zerosixteen.stackconnect.core.designsystem.component.groupedCode
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIssuerTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_a_code_in_seconds
import one.zerosixteen.stackconnect.core.resources.add_first_code
import one.zerosixteen.stackconnect.core.resources.bring_the_codes_you_already_have
import one.zerosixteen.stackconnect.core.resources.code_copied
import one.zerosixteen.stackconnect.core.resources.get_started
import one.zerosixteen.stackconnect.core.resources.import_from_google_authenticator_by
import one.zerosixteen.stackconnect.core.resources.point_the_camera_at_the_qr_code_the
import one.zerosixteen.stackconnect.core.resources.stored_in_the_keychain_protected_by_the
import one.zerosixteen.stackconnect.core.resources.tap_a_code_to_copy_it_the_secrets_stay
import one.zerosixteen.stackconnect.core.resources.tap_to_copy_only_on_this_device
import one.zerosixteen.stackconnect.core.resources.the_6_digit_codes_you_use_to_sign_in_to
import one.zerosixteen.stackconnect.core.resources.your_two_factor_codes_next_to_your
import org.jetbrains.compose.resources.stringResource

/** What the tab is for, on the first visit. @param hasCodes whether there is nothing left to add. */
@Composable
internal fun AuthenticatorIntro(hasCodes: Boolean, onTap: (AnalyticsButton) -> Unit, onClose: () -> Unit, onAddCode: () -> Unit) {
    val pager = rememberPagerState { PAGES }
    StackIntroSheet(
        pager,
        finishText = stringResource(if (hasCodes) Res.string.get_started else Res.string.add_first_code),
        onFinish = {
            onTap(if (hasCodes) AnalyticsButton.DONE else AnalyticsButton.ADD)
            onClose()
            if (!hasCodes) onAddCode()
        },
        onSkip = {
            onTap(AnalyticsButton.SKIP)
            onClose()
        },
        onDismiss = onClose,
        onNext = { onTap(AnalyticsButton.CONTINUE) },
    ) { index, isActive -> IntroPage(index, isActive) }
}

private const val PAGES = 4

@Composable
private fun IntroPage(index: Int, isActive: Boolean) {
    val (title, message) = when (index) {
        0 -> Res.string.your_two_factor_codes_next_to_your to Res.string.the_6_digit_codes_you_use_to_sign_in_to
        1 -> Res.string.add_a_code_in_seconds to Res.string.point_the_camera_at_the_qr_code_the
        2 -> Res.string.bring_the_codes_you_already_have to Res.string.import_from_google_authenticator_by
        else -> Res.string.tap_to_copy_only_on_this_device to Res.string.tap_a_code_to_copy_it_the_secrets_stay
    }
    StackStepPage(stringResource(title), stringResource(message)) {
        StackIntroStage(isActive) { isShown ->
            when (index) {
                0 -> LiveCodesStage(isShown)
                1 -> WaysToAddStage(isShown)
                2 -> ImportStage(isShown)
                else -> CopyStage(isShown)
            }
        }
    }
}

@Composable
private fun appearing(isShown: Boolean, delay: Int = 0): Float {
    val progress by animateFloatAsState(if (isShown) 1f else 0f, tween(durationMillis = 400, delayMillis = if (isShown) delay else 0))
    return progress
}

private fun Modifier.rising(progress: Float): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * Spacing.xl.toPx()
}

/** Three codes, the middle one alive. */
@Composable
private fun LiveCodesStage(isShown: Boolean) {
    val remaining by animateFloatAsState(if (isShown) 0.2f else 1f, tween(durationMillis = if (isShown) 3_000 else 300))
    Column(Modifier.padding(horizontal = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        sampleServices.forEachIndexed { index, (name, code) ->
            SampleCode(name, code, Modifier.rising(appearing(isShown, index * 150))) {
                if (index == 1) StackProgressRing(remaining, isEnding = false)
            }
        }
    }
}

private val sampleServices = listOf("Northwind ID" to "482913", "Repovale" to "730264", "Basalt Cloud" to "159087")

@Composable
private fun SampleCode(
    name: String,
    code: String,
    modifier: Modifier = Modifier,
    isHidden: Boolean = false,
    end: @Composable () -> Unit = {},
) {
    Surface(
        modifier.fillMaxWidth().widthIn(max = STAGE_WIDTH),
        MaterialTheme.shapes.medium,
        MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StackIssuerTile(name, size = Sizes.icon)
            Text(
                groupedCode(if (isHidden) "•".repeat(code.length) else code),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.monospace(),
                maxLines = 1,
            )
            end()
        }
    }
}

/** The camera, a picture or the key: each has its turn. */
@Composable
private fun WaysToAddStage(isShown: Boolean) {
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(isShown) {
        turn = 0
        while (isShown) {
            delay(TURN_MILLIS)
            turn = (turn + 1) % 3
        }
    }
    val ways = listOf(StackIcons.QrCodeScanner, StackIcons.PhotoLibrary, StackIcons.Keyboard)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
        ways.forEachIndexed { index, icon ->
            val emphasis by animateFloatAsState(if (index == turn) 1f else 0f, tween(durationMillis = 300))
            StackIconTile(
                icon,
                if (index == turn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                Modifier.graphicsLayer {
                    scaleX = 1f + emphasis * GROWTH
                    scaleY = 1f + emphasis * GROWTH
                },
                size = Sizes.iconHero,
            )
        }
    }
}

/** From two other apps into the list. */
@Composable
private fun ImportStage(isShown: Boolean) {
    Row(
        Modifier.padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            StackIconTile(StackIcons.QrCodeScanner, MaterialTheme.colorScheme.secondary, size = Sizes.iconHero)
            StackIconTile(StackIcons.UploadFile, MaterialTheme.colorScheme.tertiary, size = Sizes.iconHero)
        }
        StackIcon(
            StackIcons.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            sampleServices.forEachIndexed { index, (name, code) ->
                SampleCode(name, code, Modifier.rising(appearing(isShown, index * 250)))
            }
        }
    }
}

/** Dots, a tap, the code. */
@Composable
private fun CopyStage(isShown: Boolean) {
    var isCopied by remember { mutableStateOf(false) }
    val isStill = LocalReducedMotion.current
    LaunchedEffect(isShown, isStill) {
        isCopied = isStill
        if (isShown && !isStill) {
            delay(TAP_MILLIS)
            isCopied = true
        }
    }
    Column(
        Modifier.padding(horizontal = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        SampleCode(sampleServices[0].first, sampleServices[0].second, isHidden = !isCopied) {
            StackIcon(if (isCopied) StackIcons.Check else StackIcons.TouchApp, contentDescription = null, size = Sizes.iconSmall)
        }
        Text(
            stringResource(Res.string.code_copied),
            Modifier.graphicsLayer { alpha = if (isCopied) 1f else 0f },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(Res.string.stored_in_the_keychain_protected_by_the),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private const val TURN_MILLIS = 1_000L
private const val TAP_MILLIS = 1_200L
private const val GROWTH = 0.2f
private val STAGE_WIDTH = Spacing.xxxl * 8

@Composable
private fun PreviewPage(index: Int) = PreviewTheme { IntroPage(index, isActive = true) }

@StackPreview
@Composable
private fun CodesPagePreview() = PreviewPage(0)

@StackPreview
@Composable
private fun AddPagePreview() = PreviewPage(1)

@StackPreview
@Composable
private fun ImportPagePreview() = PreviewPage(2)

@StackPreview
@Composable
private fun CopyPagePreview() = PreviewPage(3)
