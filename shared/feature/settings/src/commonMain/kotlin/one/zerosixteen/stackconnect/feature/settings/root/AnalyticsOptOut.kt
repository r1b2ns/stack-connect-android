package one.zerosixteen.stackconnect.feature.settings.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.analytics_never_include_your_name_email
import one.zerosixteen.stackconnect.core.resources.it_doesnt_identify_you
import one.zerosixteen.stackconnect.core.resources.it_helps_us_improve
import one.zerosixteen.stackconnect.core.resources.keep_on
import one.zerosixteen.stackconnect.core.resources.knowing_which_screens_get_used_shows_us
import one.zerosixteen.stackconnect.core.resources.next
import one.zerosixteen.stackconnect.core.resources.no_tracking_no_ads
import one.zerosixteen.stackconnect.core.resources.nothing_follows_you_across_other_apps_or
import one.zerosixteen.stackconnect.core.resources.open_audit
import one.zerosixteen.stackconnect.core.resources.see_it_for_yourself
import one.zerosixteen.stackconnect.core.resources.the_audit_shows_everything_the_app_sends
import one.zerosixteen.stackconnect.core.resources.turn_off
import one.zerosixteen.stackconnect.core.resources.turn_off_usage_analytics
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the analytics hold, before the user turns them off. Only [onTurnOff] does: every other way out keeps them on. */
@Composable
internal fun AnalyticsOptOut(hasAudit: Boolean, onNext: () -> Unit, onTurnOff: () -> Unit, onKeepOn: () -> Unit, onOpenAudit: () -> Unit) {
    val pager = rememberPagerState { optOutPages(hasAudit).size }
    StackBottomSheet(onDismiss = onKeepOn, opensFully = true) {
        AnalyticsOptOutPages(pager, hasAudit, onNext, onTurnOff, onKeepOn, onOpenAudit)
    }
}

@Composable
internal fun ColumnScope.AnalyticsOptOutPages(
    pager: PagerState,
    hasAudit: Boolean,
    onNext: () -> Unit,
    onTurnOff: () -> Unit,
    onKeepOn: () -> Unit,
    onOpenAudit: () -> Unit,
) {
    val pages = optOutPages(hasAudit)
    val scope = rememberCoroutineScope()
    HorizontalPager(pager, verticalAlignment = Alignment.Top) { index ->
        val page = pages[index]
        Column(
            Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            StackIconTile(page.icon, page.color, size = Sizes.iconHero)
            Text(
                stringResource(page.title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(page.message),
                Modifier.widthIn(max = Sizes.maxDialogWidth),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        StackPageDots(pager.currentPage, pages.size, Modifier.padding(bottom = Spacing.s))
        val button = Modifier.widthIn(max = 400.dp).fillMaxWidth()
        if (pager.currentPage < pages.lastIndex) {
            StackButton(
                stringResource(Res.string.next),
                {
                    onNext()
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                button,
                size = ButtonSize.MEDIUM,
            )
        } else {
            if (hasAudit) {
                StackButton(stringResource(Res.string.open_audit), onOpenAudit, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.ListAlt)
            }
            Text(stringResource(Res.string.turn_off_usage_analytics), style = MaterialTheme.typography.titleMedium)
            StackButton(stringResource(Res.string.keep_on), onKeepOn, button, size = ButtonSize.MEDIUM)
            StackButton(
                stringResource(Res.string.turn_off),
                onTurnOff,
                button,
                emphasis = ButtonEmphasis.OUTLINED,
                size = ButtonSize.MEDIUM,
                isDestructive = true,
            )
        }
    }
}

private class OptOutPage(val icon: DrawableResource, val color: Color, val title: StringResource, val message: StringResource)

private fun optOutPages(hasAudit: Boolean) = listOf(
    OptOutPage(
        StackIcons.VisibilityOff,
        TileColors.blue,
        Res.string.it_doesnt_identify_you,
        Res.string.analytics_never_include_your_name_email,
    ),
    OptOutPage(StackIcons.Block, TileColors.orange, Res.string.no_tracking_no_ads, Res.string.nothing_follows_you_across_other_apps_or),
    if (hasAudit) {
        OptOutPage(
            StackIcons.ListAlt,
            TileColors.green,
            Res.string.see_it_for_yourself,
            Res.string.the_audit_shows_everything_the_app_sends,
        )
    } else {
        OptOutPage(
            StackIcons.AutoAwesome,
            TileColors.purple,
            Res.string.it_helps_us_improve,
            Res.string.knowing_which_screens_get_used_shows_us,
        )
    },
)

@StackPreview
@Composable
private fun FirstPagePreview() = PreviewTheme { Column { AnalyticsOptOutPages(rememberPagerState { 3 }, true, {}, {}, {}, {}) } }

@StackPreview
@Composable
private fun LastPagePreview() = PreviewTheme { Column { AnalyticsOptOutPages(rememberPagerState(2) { 3 }, true, {}, {}, {}, {}) } }
