package one.zerosixteen.stackconnect.feature.onboarding.support

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_support_mit_license
import one.zerosixteen.stackconnect.core.resources.android_support_repository
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_primary
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step1_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step1_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step2_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_app_store_rating_step2_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_primary
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_star_pill
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step1_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step1_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step2_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_git_hub_star_step2_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_primary
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step1_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step1_row1
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step1_row2
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step1_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step2_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step2_row1
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step2_row2
import one.zerosixteen.stackconnect.core.resources.support_sheet_open_source_step2_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_monthly
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_primary
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step1_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step1_row1
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step1_row2
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step1_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step2_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_step2_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_push_plan_yearly
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_coffee
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_lunch
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_primary
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_snack
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step1_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step1_title
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step2_body
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_step2_title
import one.zerosixteen.stackconnect.feature.onboarding.common.SheetStep
import one.zerosixteen.stackconnect.feature.onboarding.common.TwoStepSheet
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SupportSheet(
    request: SupportRequest,
    prices: List<String?>,
    onContinue: () -> Unit,
    onPrimary: () -> Unit,
    onNotNow: () -> Unit,
) {
    val style = request.kind.style
    TwoStepSheet(
        style.icon,
        style.color,
        first = style.first.resolve(Res.string.continue_text),
        second = style.second.resolve(style.primary),
        onContinue,
        onPrimary,
        onNotNow,
        onStep = { step -> key(step) { TrackedScreen(AnalyticsScreen.SUPPORT_SHEET, request.viewDetails(step)) { } } },
    ) {
        when (request.kind) {
            SupportKind.OPEN_SOURCE -> Unit
            SupportKind.GITHUB_STAR -> RepositoryCard()
            SupportKind.STORE_RATING -> Stars()
            SupportKind.PUSH_PLAN -> PriceTiles(pushPlans, prices)
            SupportKind.TIP_JAR -> PriceTiles(tips, prices)
        }
    }
}

private class StepTexts(
    val eyebrow: StringResource,
    val title: StringResource,
    val message: StringResource,
    val checks: List<StringResource> = emptyList(),
) {
    @Composable
    fun resolve(primary: StringResource) = SheetStep(
        stringResource(eyebrow),
        stringResource(title),
        stringResource(message),
        checks.map { stringResource(it) },
        stringResource(primary),
    )
}

private class SupportStyle(
    val icon: DrawableResource,
    val color: Color,
    val first: StepTexts,
    val second: StepTexts,
    val primary: StringResource,
)

private val SupportKind.style: SupportStyle
    get() = when (this) {
        SupportKind.OPEN_SOURCE -> SupportStyle(
            StackIcons.Code,
            TileColors.indigo,
            StepTexts(
                Res.string.support_sheet_open_source_step1_eyebrow,
                Res.string.support_sheet_open_source_step1_title,
                Res.string.support_sheet_open_source_step1_body,
                listOf(Res.string.support_sheet_open_source_step1_row1, Res.string.support_sheet_open_source_step1_row2),
            ),
            StepTexts(
                Res.string.support_sheet_open_source_step2_eyebrow,
                Res.string.support_sheet_open_source_step2_title,
                Res.string.support_sheet_open_source_step2_body,
                listOf(Res.string.support_sheet_open_source_step2_row1, Res.string.support_sheet_open_source_step2_row2),
            ),
            Res.string.support_sheet_open_source_primary,
        )

        SupportKind.GITHUB_STAR -> SupportStyle(
            StackIcons.StarFilled,
            TileColors.orange,
            StepTexts(
                Res.string.support_sheet_git_hub_star_step1_eyebrow,
                Res.string.support_sheet_git_hub_star_step1_title,
                Res.string.support_sheet_git_hub_star_step1_body,
            ),
            StepTexts(
                Res.string.support_sheet_git_hub_star_step2_eyebrow,
                Res.string.support_sheet_git_hub_star_step2_title,
                Res.string.support_sheet_git_hub_star_step2_body,
            ),
            Res.string.support_sheet_git_hub_star_primary,
        )

        SupportKind.STORE_RATING -> SupportStyle(
            StackIcons.FavoriteFilled,
            TileColors.pink,
            StepTexts(
                Res.string.support_sheet_app_store_rating_step1_eyebrow,
                Res.string.support_sheet_app_store_rating_step1_title,
                Res.string.support_sheet_app_store_rating_step1_body,
            ),
            StepTexts(
                Res.string.support_sheet_app_store_rating_step2_eyebrow,
                Res.string.support_sheet_app_store_rating_step2_title,
                Res.string.support_sheet_app_store_rating_step2_body,
            ),
            Res.string.support_sheet_app_store_rating_primary,
        )

        SupportKind.PUSH_PLAN -> SupportStyle(
            StackIcons.NotificationsFilled,
            TileColors.blue,
            StepTexts(
                Res.string.support_sheet_push_plan_step1_eyebrow,
                Res.string.support_sheet_push_plan_step1_title,
                Res.string.support_sheet_push_plan_step1_body,
                listOf(Res.string.support_sheet_push_plan_step1_row1, Res.string.support_sheet_push_plan_step1_row2),
            ),
            StepTexts(
                Res.string.support_sheet_push_plan_step2_eyebrow,
                Res.string.support_sheet_push_plan_step2_title,
                Res.string.support_sheet_push_plan_step2_body,
            ),
            Res.string.support_sheet_push_plan_primary,
        )

        SupportKind.TIP_JAR -> SupportStyle(
            StackIcons.LocalCafeFilled,
            TileColors.yellow,
            StepTexts(
                Res.string.support_sheet_tip_jar_step1_eyebrow,
                Res.string.support_sheet_tip_jar_step1_title,
                Res.string.support_sheet_tip_jar_step1_body,
            ),
            StepTexts(
                Res.string.support_sheet_tip_jar_step2_eyebrow,
                Res.string.support_sheet_tip_jar_step2_title,
                Res.string.support_sheet_tip_jar_step2_body,
            ),
            Res.string.support_sheet_tip_jar_primary,
        )
    }

/** What the button leads to. Only a picture of it: the button below opens it. */
@Composable
private fun RepositoryCard() {
    val label = stringResource(Res.string.android_support_repository)
    StackCard(Modifier.clearAndSetSemantics { contentDescription = label }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            StackIcon(StackIcons.MenuBookFilled, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text("stack-connect", style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.android_support_mit_license),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StackTag(stringResource(Res.string.support_sheet_git_hub_star_star_pill), icon = StackIcons.Star)
        }
    }
}

@Composable
private fun Stars() = Row(
    Modifier.fillMaxWidth().clearAndSetSemantics { },
    horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
) {
    repeat(STARS) { StackIcon(StackIcons.StarFilled, contentDescription = null, size = Sizes.minTarget, tint = TileColors.yellow) }
}

private val pushPlans = listOf(Res.string.support_sheet_push_plan_monthly, Res.string.support_sheet_push_plan_yearly).map { null to it }

private val tips = listOf(
    "☕" to Res.string.support_sheet_tip_jar_coffee,
    "🥪" to Res.string.support_sheet_tip_jar_snack,
    "🍝" to Res.string.support_sheet_tip_jar_lunch,
)

/** What is on sale. Without a price from the store only the name shows. The button opens the place to buy. */
@Composable
private fun PriceTiles(items: List<Pair<String?, StringResource>>, prices: List<String?>) = FlowRow(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    items.forEachIndexed { index, (emoji, name) ->
        Surface(
            Modifier.weight(1f).semantics(mergeDescendants = true) { },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Column(Modifier.padding(Spacing.m), horizontalAlignment = Alignment.CenterHorizontally) {
                if (emoji != null) Text(emoji, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(name), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                prices.getOrNull(index)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
            }
        }
    }
}

private const val STARS = 5

@StackPreview
@Composable
private fun SupportSheetPreview() = PreviewTheme {
    SupportSheet(SupportRequest(SupportKind.GITHUB_STAR, 1, 1, 5), emptyList(), onContinue = {}, onPrimary = {}, onNotNow = {})
}
