package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeKind
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.StackActivityCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackBrandTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackChangeLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountBadge
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountTile
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountdownRing
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLiveRun
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNewBadge
import one.zerosixteen.stackconnect.core.designsystem.component.StackNotificationPreview
import one.zerosixteen.stackconnect.core.designsystem.component.StackOneTimeCode
import one.zerosixteen.stackconnect.core.designsystem.component.StackOptionCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackPriceCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRepositoryName
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStageStrip
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackSuggestionCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackSyncStatus
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTrustCard
import one.zerosixteen.stackconnect.core.designsystem.component.Stage
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.component.SyncStatus
import one.zerosixteen.stackconnect.core.designsystem.component.TrustFact
import one.zerosixteen.stackconnect.core.designsystem.icon.ProjectTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIssuerTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProjectTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.WorkItemColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.with

internal val contentSamples = listOf(
    Sample("Colors", StackIcons.Settings) { ColorSamples() },
    Sample("Type", StackIcons.Edit) { TypeSamples() },
    Sample("Status", StackIcons.CheckCircle) { StatusSamples() },
    Sample("Cards", StackIcons.Stacks) { CardSamples() },
    Sample("Icons and tiles", StackIcons.AppsFilled) { TileSamples() },
    Sample("Pipelines", StackIcons.PlayArrowFilled) { PipelineSamples() },
    Sample("One-time codes", StackIcons.Key) { CodeSamples() },
)

@Composable
private fun ColorSamples() {
    val scheme = MaterialTheme.colorScheme
    val pairs = listOf(
        Triple("primary", scheme.primary, scheme.onPrimary),
        Triple("primaryContainer", scheme.primaryContainer, scheme.onPrimaryContainer),
        Triple("secondaryContainer", scheme.secondaryContainer, scheme.onSecondaryContainer),
        Triple("tertiaryContainer", scheme.tertiaryContainer, scheme.onTertiaryContainer),
        Triple("errorContainer", scheme.errorContainer, scheme.onErrorContainer),
        Triple("surface", scheme.surface, scheme.onSurface),
        Triple("surfaceContainerLow", scheme.surfaceContainerLow, scheme.onSurface),
        Triple("surfaceContainerHighest", scheme.surfaceContainerHighest, scheme.onSurfaceVariant),
        Triple("inverseSurface", scheme.inverseSurface, scheme.inverseOnSurface),
    )
    val meanings = StatusTone.entries.map { Triple(it.name, it.colors.container, it.colors.onContainer) }
    Column {
        (pairs + meanings).forEach { (name, background, text) ->
            Text(
                name,
                Modifier.fillMaxWidth().background(background).padding(Spacing.l),
                color = text,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun TypeSamples() {
    val styles = with(MaterialTheme.typography) {
        listOf(
            "headlineMedium" to headlineMedium,
            "headlineSmall" to headlineSmall,
            "titleLarge" to titleLarge,
            "titleMedium" to titleMedium,
            "titleSmall" to titleSmall,
            "bodyLarge" to bodyLarge,
            "bodyMedium" to bodyMedium,
            "bodySmall" to bodySmall,
            "labelLarge" to labelLarge,
            "labelMedium" to labelMedium,
            "labelSmall" to labelSmall,
        )
    }
    Inset { styles.forEach { (name, style) -> Text(name, style = style) } }
}

@Composable
private fun StatusSamples() {
    val texts = listOf(
        Triple("Live", StatusTone.SUCCESS, StackIcons.CheckCircle),
        Triple("In review", StatusTone.INFO, StackIcons.Schedule),
        Triple("Expiring", StatusTone.WARNING, StackIcons.Warning),
        Triple("Rejected", StatusTone.ERROR, StackIcons.Cancel),
        Triple("Merged", StatusTone.MERGED, StackIcons.Merge),
        Triple("Skipped", StatusTone.NEUTRAL, StackIcons.Block),
    )
    Inset {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            texts.forEach { (text, tone, icon) -> StackStatusLabel(text, tone, icon = icon) }
            StackTag("feature/login", icon = StackIcons.GitBranch, isMonospaced = true)
            StackBrandTag("Bug", WorkItemColors.bug)
            StackNewBadge()
            StackCountBadge(7)
            StackCountBadge(1_200)
        }
        texts.forEach { (text, tone) -> StackStatusLine(text, tone, detail = "3.0.0") }
        PlatformGlyph.entries.forEach { StackPlatformLabel(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) { ChangeKind.entries.forEach { StackChangeLabel(it) } }
        StackRepositoryName("northwind/harbor", isPrivate = true)
        SyncStatus.entries.forEach { StackSyncStatus(it, it.name.lowercase(), onRetry = {}) }
    }
}

@Composable
private fun CardSamples() {
    Inset {
        StackCard(title = "Crash-free users", subtitle = "Last 7 days", icon = StackIcons.TrendingUp, onClick = {}) {
            Text("99.7%", style = MaterialTheme.typography.headlineSmall)
        }
        StackKpiRow(listOf(Kpi("Downloads", "1,204", "+8%"), Kpi("Crashes", "3", "+2", StatusTone.ERROR), Kpi("Reviews", "4.6")))
        StatusTone.entries.forEach { StackMessageCard("Two builds expire this week.", title = it.name.lowercase(), tone = it) }
        StackMessageCard("You can close this.", tone = StatusTone.INFO, onDismiss = {}, actions = {
            StackButton("Show builds", {}, emphasis = ButtonEmphasis.OUTLINED)
        })
        StackActivityCard("Reading 3 of 12 apps")
        StackOptionCard("API key", {}, message = "A key file of your team", fact = "Recommended", isSelected = true)
        StackOptionCard("Sign in", {}, message = "With your own account", isSelected = false)
        StackSuggestionCard("Three apps without a project", "Group them to follow them together.", "Create project", {})
        StackTrustCard(
            listOf(TrustFact(StackIcons.Lock, "Keys stay on this device"), TrustFact(StackIcons.WifiOff, "No server reads your data")),
            title = "Private",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StackCountTile("In review", 3, true, {}, Modifier.weight(1f), tone = StatusTone.INFO)
            StackCountTile("Rejected", 1, false, {}, Modifier.weight(1f), tone = StatusTone.ERROR)
        }
        StackPriceCard("Yearly", "$9.99", true, {}, note = "Two months free")
        StackNotificationPreview("Build failed", "ios-release #42 failed in Test", "now", actions = listOf("Open", "Restart"))
    }
    StackCardSection(title = "Details", footer = "Read from the store.") { Text("A card with a title of its own") }
}

@Composable
private fun TileSamples() {
    Inset {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            ProviderType.entries.forEach { StackProviderTile(it, size = 40.dp) }
            listOf("GitHub", "Example Bank", "Contoso", "Fabrikam").forEach { StackIssuerTile(it) }
            StackAvatar("AM")
            StackAppIcon(null)
            StackProjectTile(ProjectTile.Initials("NW", TileColors.indigo))
            StackProjectTile(ProjectTile.Symbol("gamecontroller.fill", TileColors.pink))
        }
    }
}

@Composable
private fun PipelineSamples() {
    Inset {
        StackCard {
            StackLiveRun(
                title = "release #412",
                state = RunState.RUNNING,
                stateText = "Running",
                stages = listOf(Stage("Build", RunState.PASSED), Stage("Test", RunState.RUNNING), Stage("Deploy", RunState.QUEUED)),
                progressLabel = "Test, stage 2 of 3",
                current = "Test · Run UI tests",
                elapsed = "10:55",
                origin = "push by Alex Morgan on release/3.0",
            )
        }
        RunState.entries.forEach { StackRunLabel(it, it.name.lowercase().replace('_', ' ')) }
        StackStageStrip(List(12) { Stage("Stage $it", RunState.entries[it % 9]) }, "Stage 4 of 12")
        StepState.entries.forEach { StackProgressStepRow("Removing webhooks", it, it.name.lowercase(), detail = "3 of 4") }
    }
}

@Composable
private fun CodeSamples() {
    Inset {
        listOf(false, true).forEach { isEnding ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                StackOneTimeCode("123456", isEnding = isEnding)
                StackCountdownRing(if (isEnding) 0.1f else 0.7f, if (isEnding) 3 else 21, isEnding)
            }
        }
        StackOneTimeCode("123456", isHidden = true)
        StackOneTimeCode("12345678")
    }
}
