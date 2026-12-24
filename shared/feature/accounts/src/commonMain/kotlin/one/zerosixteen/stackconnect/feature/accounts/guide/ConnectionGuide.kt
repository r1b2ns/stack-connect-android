package one.zerosixteen.stackconnect.feature.accounts.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPagedSteps
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepPage
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_source_code
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.do_your_everyday_work_right_from_this
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.edit_remote_config
import one.zerosixteen.stackconnect.core.resources.follow_releases_on_every_track
import one.zerosixteen.stackconnect.core.resources.how_it_works
import one.zerosixteen.stackconnect.core.resources.manage_testflight_and_your_team
import one.zerosixteen.stackconnect.core.resources.manage_users_and_their_permissions
import one.zerosixteen.stackconnect.core.resources.manage_your_apps_from_anywhere
import one.zerosixteen.stackconnect.core.resources.never_in_logs_analytics_or_crash_reports
import one.zerosixteen.stackconnect.core.resources.never_sent_to_the_developer
import one.zerosixteen.stackconnect.core.resources.no_stackconnect_server_in_between
import one.zerosixteen.stackconnect.core.resources.privacy_policy
import one.zerosixteen.stackconnect.core.resources.send_cloud_messaging_notifications
import one.zerosixteen.stackconnect.core.resources.skip
import one.zerosixteen.stackconnect.core.resources.stackconnect_sends_anonymous_usage
import one.zerosixteen.stackconnect.core.resources.stackconnect_sends_anonymous_usage_8fbf
import one.zerosixteen.stackconnect.core.resources.stored_in_the_ios_keychain_on_this
import one.zerosixteen.stackconnect.core.resources.submit_versions_and_reply_to_reviews
import one.zerosixteen.stackconnect.core.resources.the_p8_private_key_only_signs_short
import one.zerosixteen.stackconnect.core.resources.the_service_accounts_private_key_only
import one.zerosixteen.stackconnect.core.resources.the_service_accounts_private_key_only_ef63
import one.zerosixteen.stackconnect.core.resources.what_you_use_to_connect_to_is_kept_on
import one.zerosixteen.stackconnect.core.resources.you_type_your_google_password_on_googles
import one.zerosixteen.stackconnect.core.resources.your_credentials_stay_on_this_device
import one.zerosixteen.stackconnect.core.resources.your_password_is_sent_only_to_apple_to
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal const val SOURCE_CODE_URL = "https://github.com/r1b2ns/stack-connect-android"
internal const val PRIVACY_POLICY_URL = "https://stackconnect.016.one/privacy/"

/** What the guide is about: only the service being connected, and only the ways it offers. */
internal data class GuideSubject(val provider: ProviderType, val methods: List<WizardMethod>)

@Immutable
internal data class GuidePage(
    val icon: DrawableResource,
    val title: UiText,
    val message: UiText,
    val facts: List<UiText> = emptyList(),
    val notes: List<UiText> = emptyList(),
    val hasLinks: Boolean = false,
    val footnote: UiText? = null,
)

internal fun guidePages(subject: GuideSubject, showsAudit: Boolean): List<GuidePage> {
    val name = subject.provider.style.name
    return listOf(
        GuidePage(
            StackIcons.Smartphone,
            UiText.of(Res.string.manage_your_apps_from_anywhere),
            UiText.of(Res.string.do_your_everyday_work_right_from_this, name),
            facts = everydayWork(subject.provider).map { UiText.of(it) } + UiText.of(Res.string.no_stackconnect_server_in_between),
        ),
        GuidePage(
            StackIcons.ShieldLockFilled,
            UiText.of(Res.string.your_credentials_stay_on_this_device),
            UiText.of(Res.string.what_you_use_to_connect_to_is_kept_on, name),
            facts = listOf(
                Res.string.stored_in_the_ios_keychain_on_this,
                Res.string.never_sent_to_the_developer,
                Res.string.never_in_logs_analytics_or_crash_reports,
            ).map { UiText.of(it) },
            notes = subject.methods.map { UiText.of(note(it, subject.provider)) }.distinct(),
            hasLinks = true,
            footnote = UiText.of(
                if (showsAudit) Res.string.stackconnect_sends_anonymous_usage else Res.string.stackconnect_sends_anonymous_usage_8fbf,
            ),
        ),
    )
}

private fun everydayWork(provider: ProviderType): List<StringResource> = when (provider) {
    ProviderType.FIREBASE -> listOf(Res.string.edit_remote_config, Res.string.send_cloud_messaging_notifications)
    ProviderType.GOOGLE_PLAY -> listOf(Res.string.follow_releases_on_every_track, Res.string.manage_users_and_their_permissions)
    else -> listOf(Res.string.submit_versions_and_reply_to_reviews, Res.string.manage_testflight_and_your_team)
}

private fun note(method: WizardMethod, provider: ProviderType): StringResource = when (method) {
    WizardMethod.APPLE_ID -> {
        Res.string.your_password_is_sent_only_to_apple_to
    }

    WizardMethod.GOOGLE -> {
        Res.string.you_type_your_google_password_on_googles
    }

    WizardMethod.SERVICE_ACCOUNT -> {
        if (provider ==
            ProviderType.FIREBASE
        ) {
            Res.string.the_service_accounts_private_key_only
        } else {
            Res.string.the_service_accounts_private_key_only_ef63
        }
    }

    else -> {
        Res.string.the_p8_private_key_only_signs_short
    }
}

/**
 * What happens with the credentials, before they are typed.
 *
 * @param isFirst it opened by itself: the user can also leave the wizard from here
 */
@Composable
internal fun ConnectionGuide(subject: GuideSubject, isFirst: Boolean, onClose: () -> Unit, onCancel: () -> Unit) {
    val flags by koinInject<FeatureFlags>().changes.collectAsStateWithLifecycle()
    val tracker = LocalAnalyticsTracker.current
    ConnectionGuideContent(
        guidePages(subject, flags.isEnabled(FeatureFlag.NETWORK_AUDIT)),
        isFirst,
        onTap = { tracker?.track(AnalyticsEvent.buttonTap(it, AnalyticsScreen.CONNECTION_GUIDE)) },
        onClose,
        onCancel,
    )
}

@Composable
internal fun ConnectionGuideContent(
    pages: List<GuidePage>,
    isFirst: Boolean,
    onTap: (AnalyticsButton) -> Unit,
    onClose: () -> Unit,
    onCancel: () -> Unit,
) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val leave = {
        onTap(if (isFirst) AnalyticsButton.CANCEL else AnalyticsButton.DONE)
        if (isFirst) onCancel() else onClose()
    }
    val back: () -> Unit = {
        if (pager.currentPage > 0) {
            onTap(AnalyticsButton.BACK)
            scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
        } else {
            leave()
        }
    }
    StackCover(onBack = back) {
        TrackedScreen(AnalyticsScreen.CONNECTION_GUIDE) {
            StackScaffold(
                topBar = { StackTopAppBar(stringResource(Res.string.how_it_works), onBack = back, scrollBehavior = it) },
            ) { padding ->
                StackPagedSteps(
                    pager,
                    finishText = stringResource(if (isFirst) Res.string.continue_text else Res.string.done),
                    onFinish = {
                        onTap(if (isFirst) AnalyticsButton.CONTINUE else AnalyticsButton.DONE)
                        onClose()
                    },
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    skipText = stringResource(Res.string.skip).takeIf { isFirst },
                    onSkip = {
                        onTap(AnalyticsButton.SKIP)
                        onClose()
                    },
                    onNext = { onTap(AnalyticsButton.NEXT) },
                ) { index, _ -> Page(pages[index], onTap) }
            }
        }
    }
}

@Composable
private fun Page(page: GuidePage, onTap: (AnalyticsButton) -> Unit) {
    val system = rememberSystemActions()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        StackStepPage(page.title.asString(), page.message.asString(), Modifier.widthIn(max = Sizes.maxContentWidth), page.icon) {
            StackCard { page.facts.forEach { StackBulletRow(it.asString()) } }
            page.notes.forEach { StackNoticeRow(it.asString()) }
            if (page.hasLinks) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StackExternalLink(
                        stringResource(Res.string.android_source_code),
                        onOpen = {
                            onTap(AnalyticsButton.SOURCE_CODE)
                            system.openLink(SOURCE_CODE_URL)
                        },
                    )
                    StackExternalLink(
                        stringResource(Res.string.privacy_policy),
                        onOpen = {
                            onTap(AnalyticsButton.PRIVACY_POLICY)
                            system.openLink(PRIVACY_POLICY_URL)
                        },
                    )
                }
            }
            page.footnote?.let { StackSectionFooter(it.asString()) }
        }
    }
}

@StackScreenPreview
@Composable
private fun GuidePreview() = PreviewTheme {
    Page(guidePages(GuideSubject(ProviderType.APPLE, listOf(WizardMethod.TEAM_KEY)), showsAudit = true)[1], {})
}
