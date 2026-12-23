package one.zerosixteen.stackconnect.feature.push.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNotificationPreview
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTrustCard
import one.zerosixteen.stackconnect.core.designsystem.component.TrustFact
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_already_text
import one.zerosixteen.stackconnect.core.resources.android_push_not_for_sale
import one.zerosixteen.stackconnect.core.resources.approve
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.push_isnt_configured_in_this_build_of
import one.zerosixteen.stackconnect.core.resources.push_onb_alerts_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_alerts_message
import one.zerosixteen.stackconnect.core.resources.push_onb_alerts_title
import one.zerosixteen.stackconnect.core.resources.push_onb_now
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_eyebrow
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_plan
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_renews_on
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_title
import one.zerosixteen.stackconnect.core.resources.push_onb_permission_allow_title
import one.zerosixteen.stackconnect.core.resources.push_onb_permission_denied_before_plans
import one.zerosixteen.stackconnect.core.resources.push_onb_permission_message
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_monthly
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_yearly
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_account
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_account_body
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_events
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_events_body
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_keys
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_keys_body
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_message
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_remove
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_remove_body
import one.zerosixteen.stackconnect.core.resources.push_onb_privacy_title
import one.zerosixteen.stackconnect.core.resources.push_onb_progress
import one.zerosixteen.stackconnect.core.resources.reject
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "StackConnect Push, step 1 of 4": the text of the page and what TalkBack says of the bar above it. */
@Composable
internal fun stepLabel(step: FlowStep): String =
    stringResource(Res.string.push_onb_progress, step.progress ?: FlowStep.PROGRESS_STEPS, FlowStep.PROGRESS_STEPS)

/** A page scrolls when the text is large. */
@Composable
internal fun FlowPage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = screenMargin(), vertical = Spacing.xl),
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
    content = content,
)

@Composable
internal fun AlertsPage(audience: FlowAudience) = FlowPage {
    StackStepHeader(
        stringResource(Res.string.push_onb_alerts_title),
        eyebrow = stepLabel(FlowStep.ALERTS),
        message = stringResource(Res.string.push_onb_alerts_message),
    )
    audience.examples.forEach { ExampleNotification(it) }
    Footnote(Res.string.push_onb_alerts_foot)
}

@Composable
internal fun ExampleNotification(example: FlowExample, modifier: Modifier = Modifier) = StackNotificationPreview(
    stringResource(example.title),
    stringResource(example.text),
    stringResource(Res.string.push_onb_now),
    modifier,
    actions = if (example ==
        FlowExample.APPROVAL
    ) {
        listOf(stringResource(Res.string.approve), stringResource(Res.string.reject))
    } else {
        emptyList()
    },
)

@Composable
internal fun Footnote(text: StringResource) =
    Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

@Composable
internal fun PrivacyPage() = FlowPage {
    StackStepHeader(
        stringResource(Res.string.push_onb_privacy_title),
        eyebrow = stepLabel(FlowStep.PRIVACY),
        message = stringResource(Res.string.push_onb_privacy_message),
    )
    val facts = listOf(
        Triple(StackIcons.Key, Res.string.push_onb_privacy_keys, Res.string.push_onb_privacy_keys_body),
        Triple(StackIcons.FilterList, Res.string.push_onb_privacy_events, Res.string.push_onb_privacy_events_body),
        Triple(StackIcons.PersonFilled, Res.string.push_onb_privacy_account, Res.string.push_onb_privacy_account_body),
        Triple(StackIcons.Delete, Res.string.push_onb_privacy_remove, Res.string.push_onb_privacy_remove_body),
    )
    StackTrustCard(facts.map { (icon, title, text) -> TrustFact(icon, stringResource(text), stringResource(title)) })
    Footnote(Res.string.push_onb_privacy_foot)
}

@Composable
internal fun PermissionPage(isDenied: Boolean, onOpenSettings: () -> Unit) = FlowPage {
    StackIcon(
        if (isDenied) StackIcons.NotificationsOff else StackIcons.NotificationsFilled,
        contentDescription = null,
        size = Sizes.iconHero,
        tint = MaterialTheme.colorScheme.primary,
    )
    StackStepHeader(
        stringResource(Res.string.push_onb_permission_allow_title),
        message = stringResource(Res.string.push_onb_permission_message),
    )
    if (isDenied) {
        StackMessageCard(
            stringResource(Res.string.push_onb_permission_denied_before_plans),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            tone = StatusTone.WARNING,
            icon = StackIcons.NotificationsOff,
            actions = { StackButton(stringResource(Res.string.open_settings), onOpenSettings, emphasis = ButtonEmphasis.TEXT) },
        )
    }
}

/** Instead of the offer: there is nothing to buy. */
@Composable
internal fun OwnedPage(entitlement: PushEntitlement.Active) = FlowPage {
    StackIcon(StackIcons.CheckCircleFilled, contentDescription = null, size = Sizes.iconHero, tint = StatusTone.SUCCESS.colors.color)
    StackStepHeader(
        stringResource(Res.string.push_onb_owned_title),
        eyebrow = stringResource(Res.string.push_onb_owned_eyebrow),
        message = stringResource(Res.string.android_push_already_text),
    )
    val plan = when (entitlement.plan) {
        PushPlan.YEARLY -> stringResource(Res.string.push_onb_plan_yearly)
        PushPlan.MONTHLY -> stringResource(Res.string.push_onb_plan_monthly)
        null -> null
    }
    val renewal = (entitlement.end as? PushEntitlement.End.Renews)?.date?.asDate()
    val rows = listOfNotNull(
        plan?.let { stringResource(Res.string.push_onb_owned_plan) to it },
        renewal?.let { stringResource(Res.string.push_onb_owned_renews_on) to it },
    )
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        Column {
            rows.forEachIndexed {
                index,
                (label, value),
                ->
                StackListRow(label, value = value, position = RowPosition(index, rows.size))
            }
        }
    }
}

/** Nothing sells the subscription: a build without the push service, or without Google Play. */
@Composable
internal fun NotForSalePage(isConfigured: Boolean) = FlowPage {
    StackIcon(
        StackIcons.NotificationsOff,
        contentDescription = null,
        size = Sizes.iconHero,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    StackStepHeader(
        PUSH_NAME,
        message = stringResource(
            if (isConfigured) Res.string.android_push_not_for_sale else Res.string.push_isnt_configured_in_this_build_of,
        ),
    )
}

/** The name of the product, the same in every language. */
internal const val PUSH_NAME = "StackConnect Push"
