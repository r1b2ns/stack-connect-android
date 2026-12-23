package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.chart.StackMiniBars
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorDot
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackDisclosure
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiTile
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressRing
import one.zerosixteen.stackconnect.core.designsystem.component.StackRowButtons
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunStrip
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeleton
import one.zerosixteen.stackconnect.core.designsystem.component.StackSlider
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepPage
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackMonogramTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors

internal val markSamples = listOf(
    Sample("Marks and tiles", StackIcons.AppsFilled) { MarkSamples() },
    Sample("Rows with badges", StackIcons.ListAlt) { BadgeSamples() },
    Sample("Walkthroughs", StackIcons.PlayCircle) { WalkthroughSamples() },
)

@Composable
private fun MarkSamples() {
    var percent by remember { mutableIntStateOf(20) }
    var isOpen by remember { mutableStateOf(true) }
    Inset {
        Marks { RunState.entries.forEach { StackRunIcon(it, it.name.lowercase()) } }
        StackRunStrip(RunState.entries, "The last runs")
        Marks {
            PlatformGlyph.entries.forEach { StackPlatformIcon(it) }
            StackIconTile(StackIcons.Settings, TileColors.blue)
            StackMonogramTile("NL", TileColors.purple)
            StackColorDot(TileColors.green)
            StackCountLabel(12, "Comments") { StackIcon(StackIcons.Inbox, contentDescription = null, size = 16.dp) }
            StackProgressRing(0.7f, isEnding = false)
            StackProgressRing(0.1f, isEnding = true)
        }
        StackKpiTile("Downloads", "1.3K", Modifier.fillMaxWidth(), footnote = "Last 7 days", tone = StatusTone.SUCCESS)
        StackMiniBars(listOf(3.0, 5.0, 0.0, 8.0, 2.0), "18 users in 5 minutes")
        StackSlider("Users receiving the update", percent, { percent = it }, 1..100, "$percent%")
        StackDisclosure("Advanced", isOpen, { isOpen = !isOpen })
        StackSkeleton(Modifier.fillMaxWidth().height(Spacing.xl))
    }
    StackNothingSelected()
}

/** A word at the end of a row goes below the text when the text is large. */
@Composable
private fun BadgeSamples() = Column {
    StackListRow(
        "northwind-labs/trailhead-ios",
        subtitle = "main",
        badge = { StackStatusLabel("Changes requested", StatusTone.ERROR) },
        onClick = {},
        position = RowPosition(0, 2),
    )
    StackListRow(
        "google-services.json",
        trailing = {
            StackRowButtons {
                StackIconButton(StackIcons.Share, "Share", {})
                StackIconButton(StackIcons.Delete, "Delete", {})
            }
        },
        position = RowPosition(1, 2),
    )
}

@Composable
private fun WalkthroughSamples() {
    var open by remember { mutableStateOf<String?>(null) }
    val close = { open = null }
    Inset { listOf("Notice", "Introduction").forEach { StackButton(it, { open = it }) } }
    when (open) {
        "Notice" -> StackNoticeSheet(close, footer = { StackButton("Not now", close, Modifier.padding(Spacing.l)) }) {
            Text("The key of Northwind Labs expires in three days.", Modifier.padding(Spacing.l))
        }

        "Introduction" -> StackIntroSheet(rememberPagerState { 2 }, "Create project", close, close, close) { index, _ ->
            StackStepPage("Page ${index + 1}", "What belongs to one product, in one place.", icon = StackIcons.Stacks)
        }
    }
}

@Composable
private fun Marks(content: @Composable () -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
    itemVerticalAlignment = Alignment.CenterVertically,
) { content() }
