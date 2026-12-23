package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackOptionCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSyncStatus
import one.zerosixteen.stackconnect.core.designsystem.component.SyncStatus
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.ServiceCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_bit_of_everything
import one.zerosixteen.stackconnect.core.resources.a_home_you_build_from_widgets
import one.zerosixteen.stackconnect.core.resources.accounts_access_and_releases
import one.zerosixteen.stackconnect.core.resources.actions_pull_requests_releases
import one.zerosixteen.stackconnect.core.resources.add_another_account_6b22
import one.zerosixteen.stackconnect.core.resources.analytics_can_be_turned_off_in_settings
import one.zerosixteen.stackconnect.core.resources.android_list_and
import one.zerosixteen.stackconnect.core.resources.apps_builds_reviews_testflight
import one.zerosixteen.stackconnect.core.resources.choose_a_provider
import one.zerosixteen.stackconnect.core.resources.connect_your_analytics
import one.zerosixteen.stackconnect.core.resources.connect_your_code
import one.zerosixteen.stackconnect.core.resources.connect_your_stores
import one.zerosixteen.stackconnect.core.resources.developers_marketing_managers_support
import one.zerosixteen.stackconnect.core.resources.follow_pipelines_pull_requests_and
import one.zerosixteen.stackconnect.core.resources.made_for_the_whole_app_team
import one.zerosixteen.stackconnect.core.resources.network_audit_shows_every_request_the
import one.zerosixteen.stackconnect.core.resources.of_8786
import one.zerosixteen.stackconnect.core.resources.onboarding_account_sync_failed
import one.zerosixteen.stackconnect.core.resources.onboarding_account_synced
import one.zerosixteen.stackconnect.core.resources.onboarding_account_syncing
import one.zerosixteen.stackconnect.core.resources.onboarding_app_lock_cancelled
import one.zerosixteen.stackconnect.core.resources.onboarding_app_lock_enabled
import one.zerosixteen.stackconnect.core.resources.onboarding_app_lock_failed
import one.zerosixteen.stackconnect.core.resources.onboarding_app_lock_message_passcode
import one.zerosixteen.stackconnect.core.resources.onboarding_app_lock_title_passcode
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_add_another
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_from_backup_message
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_topic_code
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_topic_growth
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_topic_stores
import one.zerosixteen.stackconnect.core.resources.onboarding_from_backup_count
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_admin
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_developer
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_manager
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_marketing
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_other
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_support
import one.zerosixteen.stackconnect.core.resources.open_source_anyone_can_read_the_code
import one.zerosixteen.stackconnect.core.resources.pipelines_builds_and_releases
import one.zerosixteen.stackconnect.core.resources.pipelines_merge_requests_tags
import one.zerosixteen.stackconnect.core.resources.pipelines_pull_requests_approvals
import one.zerosixteen.stackconnect.core.resources.release_status_and_health
import one.zerosixteen.stackconnect.core.resources.releases_tracks_reviews
import one.zerosixteen.stackconnect.core.resources.reviews_and_crashes
import one.zerosixteen.stackconnect.core.resources.security
import one.zerosixteen.stackconnect.core.resources.see_apps_builds_reviews_and_releases
import one.zerosixteen.stackconnect.core.resources.stackconnect_brings_your_stores_and
import one.zerosixteen.stackconnect.core.resources.stackconnect_brings_your_stores_code
import one.zerosixteen.stackconnect.core.resources.stackconnect_talks_straight_to_each
import one.zerosixteen.stackconnect.core.resources.step_of_2263
import one.zerosixteen.stackconnect.core.resources.track_users_realtime_activity_and
import one.zerosixteen.stackconnect.core.resources.users_growth_and_reviews
import one.zerosixteen.stackconnect.core.resources.users_realtime_stability_remote_config
import one.zerosixteen.stackconnect.core.resources.well_suggest_a_home_for_your_role_you
import one.zerosixteen.stackconnect.core.resources.what_do_you_do
import one.zerosixteen.stackconnect.core.resources.what_it_is
import one.zerosixteen.stackconnect.core.resources.who_it_is_for
import one.zerosixteen.stackconnect.core.resources.you_connected_1_account_here_add_more
import one.zerosixteen.stackconnect.core.resources.you_connected_accounts_here_add_more
import one.zerosixteen.stackconnect.core.resources.your_keys_stay_on_your_device
import one.zerosixteen.stackconnect.core.resources.your_security
import one.zerosixteen.stackconnect.core.resources.your_whole_app_stack_in_one_place
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The content of a step that is a text and a few things under it. */
@Composable
internal fun StepColumn(content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenMargin(), vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
        content = content,
    )
}

/** @param page from 1 */
@Composable
internal fun WelcomeStep(page: Int, state: OnboardingUiState, onSwipe: (Int) -> Unit) {
    val pager = rememberPagerState(page - 1) { OnboardingStep.WELCOME_PAGES }
    val shown by rememberUpdatedState(page)
    LaunchedEffect(page) { if (pager.targetPage != page - 1) pager.animateScrollToPage(page - 1) }
    LaunchedEffect(pager) {
        // Only what a finger moved: the buttons change the step first.
        snapshotFlow { pager.settledPage }.drop(1).collect { settled -> if (settled + 1 != shown) onSwipe(settled + 1) }
    }
    HorizontalPager(pager, Modifier.fillMaxSize()) { WelcomePage(it + 1, state) }
}

@Composable
private fun WelcomePage(page: Int, state: OnboardingUiState) = StepColumn {
    val (icon, color) = when (page) {
        1 -> StackIcons.StacksFilled to TileColors.blue
        2 -> StackIcons.ShieldFilled to TileColors.green
        else -> StackIcons.Group to TileColors.purple
    }
    val topic = when (page) {
        1 -> Res.string.what_it_is
        2 -> Res.string.your_security
        else -> Res.string.who_it_is_for
    }
    val title = when (page) {
        1 -> Res.string.your_whole_app_stack_in_one_place
        2 -> Res.string.your_keys_stay_on_your_device
        else -> Res.string.made_for_the_whole_app_team
    }
    val hasCode = !state.providers[ServiceCategory.CODE].isNullOrEmpty()
    val message = when (page) {
        1 -> if (hasCode) Res.string.stackconnect_brings_your_stores_code else Res.string.stackconnect_brings_your_stores_and
        2 -> Res.string.stackconnect_talks_straight_to_each
        else -> Res.string.developers_marketing_managers_support
    }
    StackIconTile(icon, color, Modifier.padding(top = Spacing.l), size = HERO)
    StackStepHeader(
        stringResource(title),
        eyebrow = stringResource(Res.string.of_8786, page, OnboardingStep.WELCOME_PAGES, stringResource(topic)),
        message = stringResource(message),
    )
    val bullets = when (page) {
        1 -> listOf(
            names(state.providers[ServiceCategory.STORES].orEmpty() + state.providers[ServiceCategory.GROWTH].orEmpty()),
            names(state.providers[ServiceCategory.CODE].orEmpty()),
            stringResource(Res.string.a_home_you_build_from_widgets),
        ).filter { it.isNotEmpty() }

        2 -> listOf(
            stringResource(Res.string.network_audit_shows_every_request_the),
            stringResource(Res.string.open_source_anyone_can_read_the_code),
            stringResource(Res.string.analytics_can_be_turned_off_in_settings),
        )

        else -> emptyList()
    }
    Column { bullets.forEach { StackBulletRow(it) } }
}

/** Product names, as a list of the language: "GitHub, GitLab and Azure DevOps". */
@Composable
private fun names(providers: List<ProviderType>): String {
    val names = providers.map { it.style.name }
    if (names.size < 2) return names.firstOrNull().orEmpty()
    return stringResource(Res.string.android_list_and, names.dropLast(1).joinToString(", "), names.last())
}

@Composable
internal fun ProfileStep(selected: OnboardingProfile?, onSelect: (OnboardingProfile) -> Unit) = StepColumn {
    StackStepHeader(
        stringResource(Res.string.what_do_you_do),
        message = stringResource(Res.string.well_suggest_a_home_for_your_role_you),
    )
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OnboardingProfile.entries.forEach { profile ->
            val style = profile.style
            StackOptionCard(
                stringResource(style.title),
                onClick = { onSelect(profile) },
                message = stringResource(style.message),
                isSelected = profile == selected,
                leading = { StackIconTile(style.icon, style.color) },
            )
        }
    }
}

private class ProfileStyle(val icon: DrawableResource, val color: Color, val title: StringResource, val message: StringResource)

private val OnboardingProfile.style: ProfileStyle
    get() = when (this) {
        OnboardingProfile.DEVELOPER -> ProfileStyle(
            StackIcons.BuildFilled,
            TileColors.blue,
            Res.string.onboarding_profile_developer,
            Res.string.pipelines_builds_and_releases,
        )

        OnboardingProfile.MARKETING -> ProfileStyle(
            StackIcons.TrendingUp,
            TileColors.pink,
            Res.string.onboarding_profile_marketing,
            Res.string.users_growth_and_reviews,
        )

        OnboardingProfile.MANAGER -> ProfileStyle(
            StackIcons.BarChartFilled,
            TileColors.purple,
            Res.string.onboarding_profile_manager,
            Res.string.release_status_and_health,
        )

        OnboardingProfile.SUPPORT -> ProfileStyle(
            StackIcons.ForumFilled,
            TileColors.green,
            Res.string.onboarding_profile_support,
            Res.string.reviews_and_crashes,
        )

        OnboardingProfile.ADMIN -> ProfileStyle(
            StackIcons.AdminPanelSettings,
            TileColors.orange,
            Res.string.onboarding_profile_admin,
            Res.string.accounts_access_and_releases,
        )

        OnboardingProfile.OTHER -> ProfileStyle(
            StackIcons.AppsFilled,
            TileColors.gray,
            Res.string.onboarding_profile_other,
            Res.string.a_bit_of_everything,
        )
    }

@Composable
internal fun ConnectStep(step: OnboardingStep.Connect, state: OnboardingUiState, actions: OnboardingActions) = StepColumn {
    val accounts = state.accountsOf(step.category)
    val (restored, connected) = accounts.partition { it.isFromBackup }
    ConnectHeader(step, state, connected.size, hasRestored = restored.isNotEmpty())
    if (restored.isNotEmpty()) {
        Column {
            StackSectionHeader(stringResource(Res.string.onboarding_from_backup_count, restored.size))
            AccountRows(restored, state.isBusy, actions.onRetry)
        }
    }
    if (connected.isNotEmpty()) AccountRows(connected, state.isBusy, actions.onRetry)
    Column {
        StackSectionHeader(
            stringResource(if (accounts.isEmpty()) Res.string.choose_a_provider else Res.string.onboarding_connect_add_another),
        )
        val providers = state.providers[step.category].orEmpty()
        providers.forEachIndexed { index, provider ->
            StackListRow(
                provider.style.name,
                subtitle = provider.hint?.let { stringResource(it) },
                leading = { StackProviderTile(provider) },
                onClick = { actions.onConnect(provider) },
                enabled = !state.isBusy,
                position = RowPosition(index, providers.size),
            )
        }
    }
}

@Composable
private fun ConnectHeader(step: OnboardingStep.Connect, state: OnboardingUiState, connectedCount: Int, hasRestored: Boolean) {
    val (topic, title, message) = when (step.category) {
        ServiceCategory.CODE -> Triple(
            Res.string.onboarding_connect_topic_code,
            Res.string.connect_your_code,
            Res.string.follow_pipelines_pull_requests_and,
        )

        ServiceCategory.STORES -> Triple(
            Res.string.onboarding_connect_topic_stores,
            Res.string.connect_your_stores,
            Res.string.see_apps_builds_reviews_and_releases,
        )

        ServiceCategory.GROWTH -> Triple(
            Res.string.onboarding_connect_topic_growth,
            Res.string.connect_your_analytics,
            Res.string.track_users_realtime_activity_and,
        )
    }
    StackStepHeader(
        stringResource(if (connectedCount > 0) Res.string.add_another_account_6b22 else title),
        eyebrow = stepLabel(state, stringResource(topic)),
        message = when {
            connectedCount == 1 -> stringResource(Res.string.you_connected_1_account_here_add_more)
            connectedCount > 1 -> stringResource(Res.string.you_connected_accounts_here_add_more, connectedCount)
            hasRestored -> stringResource(Res.string.onboarding_connect_from_backup_message)
            else -> stringResource(message)
        },
    )
}

@Composable
private fun AccountRows(accounts: List<OnboardingAccount>, isBusy: Boolean, onRetry: (String) -> Unit) = Column {
    accounts.forEachIndexed { index, (account, status) ->
        StackListRow(
            account.name,
            subtitle = account.providerType.style.name,
            leading = { StackProviderTile(account.providerType) },
            trailing = {
                val (mark, text) = when (status) {
                    AccountSyncStatus.SYNCING -> SyncStatus.SYNCING to Res.string.onboarding_account_syncing
                    AccountSyncStatus.SYNCED -> SyncStatus.SYNCED to Res.string.onboarding_account_synced
                    AccountSyncStatus.FAILED -> SyncStatus.FAILED to Res.string.onboarding_account_sync_failed
                }
                val retry = { onRetry(account.id) }.takeIf { status == AccountSyncStatus.FAILED && !isBusy }
                StackSyncStatus(mark, stringResource(text), onRetry = retry)
            },
            position = RowPosition(index, accounts.size),
        )
    }
}

private val ProviderType.hint: StringResource?
    get() = when (this) {
        ProviderType.APPLE -> Res.string.apps_builds_reviews_testflight
        ProviderType.GOOGLE_PLAY -> Res.string.releases_tracks_reviews
        ProviderType.FIREBASE -> Res.string.users_realtime_stability_remote_config
        ProviderType.GITHUB -> Res.string.actions_pull_requests_releases
        ProviderType.GITLAB -> Res.string.pipelines_merge_requests_tags
        ProviderType.AZURE_DEV_OPS -> Res.string.pipelines_pull_requests_approvals
        ProviderType.UNKNOWN -> null
    }

/** `Step 2 of 6 · Code`. */
@Composable
internal fun stepLabel(state: OnboardingUiState, topic: String): String =
    stringResource(Res.string.step_of_2263, (state.progress ?: 0) + 1, state.progressSteps.size, topic)

@Composable
internal fun AppLockStep(state: OnboardingUiState) = StepColumn {
    StackIconTile(StackIcons.Fingerprint, TileColors.green, Modifier.padding(top = Spacing.l), size = HERO)
    StackStepHeader(
        stringResource(Res.string.onboarding_app_lock_title_passcode),
        eyebrow = stepLabel(state, stringResource(Res.string.security)),
        message = stringResource(Res.string.onboarding_app_lock_message_passcode),
    )
    val (text, tone) = when (state.appLockTry) {
        AppLockTry.SUCCEEDED -> Res.string.onboarding_app_lock_enabled to StatusTone.SUCCESS
        AppLockTry.CANCELLED -> Res.string.onboarding_app_lock_cancelled to StatusTone.WARNING
        AppLockTry.FAILED -> Res.string.onboarding_app_lock_failed to StatusTone.WARNING
        null -> return@StepColumn
    }
    StackMessageCard(stringResource(text), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, tone = tone)
}

internal val HERO = 88.dp

@StackScreenPreview
@Composable
private fun WelcomePreview() = PreviewTheme {
    val providers = mapOf(ServiceCategory.STORES to listOf(ProviderType.APPLE, ProviderType.GOOGLE_PLAY))
    OnboardingScreen(
        OnboardingUiState(isLoaded = true, offersRestore = true, providers = providers),
        OnboardingFields(),
        OnboardingActions(),
    )
}

@StackScreenPreview
@Composable
private fun ProfilePreview() = PreviewTheme {
    val state = OnboardingUiState(OnboardingStep.Profile, isLoaded = true, profile = OnboardingProfile.MANAGER)
    OnboardingScreen(state, OnboardingFields(), OnboardingActions())
}
