package one.zerosixteen.stackconnect.feature.push

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.hooks.CodePush
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.common.GateDecision
import one.zerosixteen.stackconnect.feature.push.common.NotificationPermission
import one.zerosixteen.stackconnect.feature.push.common.PushAccess
import one.zerosixteen.stackconnect.feature.push.flow.FlowAudience
import one.zerosixteen.stackconnect.feature.push.flow.FlowSource
import one.zerosixteen.stackconnect.feature.push.flow.FlowStep
import one.zerosixteen.stackconnect.feature.push.flow.FlowViewModel
import one.zerosixteen.stackconnect.feature.push.hub.HubReader
import one.zerosixteen.stackconnect.feature.push.hub.HubViewModel
import one.zerosixteen.stackconnect.feature.push.hub.ProviderAlerts
import one.zerosixteen.stackconnect.feature.push.project.ProjectProvider
import one.zerosixteen.stackconnect.feature.push.project.ProjectPushViewModel
import one.zerosixteen.stackconnect.feature.push.project.count
import one.zerosixteen.stackconnect.feature.push.removal.RemovalProgress
import one.zerosixteen.stackconnect.feature.push.removal.WebhookRemoval
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccessTest {
    private fun Demo.flow(source: FlowSource = FlowSource.PUSH_SETTINGS) =
        keep(FlowViewModel(source, koin.get(), koin.get(), koin.get()))

    @Test
    fun theGateOpensForWhoSubscribed() {
        demoTest { assertEquals(GateDecision.OPEN, koin.get<PushAccess>().gate()) }
        demoTest(plan = FakePushPlan.NONE) { assertEquals(GateDecision.SELL, koin.get<PushAccess>().gate()) }
        demoTest(plan = FakePushPlan.ON_HOLD) { assertEquals(GateDecision.OPEN, koin.get<PushAccess>().gate()) }
    }

    @Test
    fun theEndOfASubscriptionAsksOnce() = demoTest(plan = FakePushPlan.LAPSED) {
        val _ = koin.get<PushRelay>().ensureRegistered()
        val access = koin.get<PushAccess>()
        val _ = access.refresh()
        val at = assertNotNull(access.lapse.until { it != null })
        assertEquals(GateDecision.OPEN, access.gate())
        access.answerLapse(at)
        assertNull(access.lapse.first())
        assertEquals(GateDecision.SELL, access.gate())
    }

    @Test
    fun theHubCountsWhatSends() = demoTest {
        val model = keep(HubViewModel(isInFlow = false, koin.get(), koin.get()))
        model.onResume()
        val before = model.state.until { it.providers.isNotEmpty() }.providers
        val github = assertIs<ProviderAlerts.On>(before.getValue(ProviderType.GITHUB)).count
        val push = koin.get<CodePush>()
        val fresh = repository(GITHUB, "northwind-labs/trailhead-ios")
        val _ = push.enable(GITHUB, fresh, CIPushScope.MINE)
        model.state.until { it.providers[ProviderType.GITHUB] == ProviderAlerts.On(github + 1) }
        assertIs<PushEntitlement.Active>(
            model.state
                .until { it.subscription?.entitlement is PushEntitlement.Active }
                .subscription
                ?.entitlement,
        )
    }

    @Test
    fun restoringWithoutAPurchaseSaysSo() = demoTest(plan = FakePushPlan.NONE) {
        val model = keep(HubViewModel(isInFlow = false, koin.get(), koin.get()))
        model.state.until { it.subscription != null }
        model.onRestore()
        assertNotNull(model.state.until { it.subscription?.problem != null })
    }

    @Test
    fun aProjectCountsOnlyItsItems() = demoTest {
        val project = koin
            .get<ProjectRepository>()
            .observe()
            .first()
            .first { it.items.size > 2 }
        val model = keep(ProjectPushViewModel(project.id, koin.get(), koin.get(), koin.get()))
        val providers = assertNotNull(model.state.until { it.providers != null }.providers)
        assertTrue(providers.isNotEmpty() && providers.all { it.total in 1..project.items.size && it.onCount <= it.total })
    }

    @Test
    fun theFlowAsksForThePermissionBeforeTheOffer() = demoTest(plan = FakePushPlan.NONE) {
        access.isAllowed.value = false
        val model = flow()
        model.onContinue(needsQuestion = true)
        model.onContinue(needsQuestion = true)
        assertEquals(FlowStep.PRIVACY, model.state.until { it.step == FlowStep.PRIVACY }.step)
        model.onContinue(needsQuestion = true)
        assertFalse(model.state.until { it.step == FlowStep.PERMISSION }.isDenied)
        model.onAsk()
        model.onPermission(isAllowed = false)
        assertTrue(model.state.until { !it.isAsking && it.isDenied }.step == FlowStep.PERMISSION)
        assertEquals("false", properties[AnalyticsUserProperty.NOTIFICATIONS_ENABLED])
        assertTrue(koin.get<PreferenceStore>().get(PreferenceKeys.notificationPermissionAsked))

        // A refusal does not keep anybody from the offer.
        model.onContinue(needsQuestion = false)
        model.state.until { it.step == FlowStep.OFFER }
        model.onBack()
        model.state.until { it.step == FlowStep.PRIVACY }
        assertEquals(1, count(AnalyticsAction.ONBOARDING_PUSH_PERMISSION))
    }

    @Test
    fun aPurchaseLeadsToTheChoices() = demoTest(plan = FakePushPlan.NONE) {
        val model = flow()
        repeat(3) { model.onContinue(needsQuestion = false) }
        model.state.until { it.step == FlowStep.OFFER }
        model.onOffer(PushPaywallResult.SUBSCRIBED)
        model.state.until { it.step == FlowStep.CONFIGURE }
        assertNull(model.state.value.end)
    }

    @Test
    fun theOfferStaysUntilItEndsItself() = demoTest(plan = FakePushPlan.NONE) {
        val model = flow()
        repeat(3) { model.onContinue(needsQuestion = false) }
        assertEquals(false, model.state.until { it.step == FlowStep.OFFER && it.wasSubscribed != null }.wasSubscribed)
        service.plan = FakePushPlan.YEARLY
        val _ = koin.get<PushAccess>().refresh()
        assertEquals(false, model.state.until { it.isSubscribed }.wasSubscribed)
        model.onOffer(PushPaywallResult.SUBSCRIBED)
        model.state.until { it.step == FlowStep.CONFIGURE }
        assertNull(model.state.value.end)
    }

    @Test
    fun whoSubscribedBeforeIsToldSo() = demoTest {
        val model = flow()
        repeat(3) { model.onContinue(needsQuestion = false) }
        assertEquals(true, model.state.until { it.step == FlowStep.OFFER && it.wasSubscribed != null }.wasSubscribed)
    }

    @Test
    fun whoDeclinesLeaves() = demoTest(plan = FakePushPlan.NONE) {
        val model = flow()
        model.onOffer(PushPaywallResult.DECLINED)
        assertEquals(OnboardingPushResult.DECLINED, model.state.until { it.end != null }.end)
    }

    @Test
    fun closingWithASubscriptionCountsAsSubscribed() = demoTest {
        val model = flow()
        model.state.until { it.isSubscribed }
        model.onClose()
        assertEquals(OnboardingPushResult.SUBSCRIBED, model.state.until { it.end != null }.end)
    }

    @Test
    fun theExamplesFollowTheProfileOrTheAccounts() {
        assertEquals(FlowAudience.MANAGER, FlowAudience.of("manager", emptySet()))
        assertEquals(FlowAudience.CODE, FlowAudience.of("other", setOf(ProviderType.GITLAB, ProviderType.FIREBASE)))
        assertEquals(FlowAudience.STORES_AND_CODE, FlowAudience.of("", setOf(ProviderType.GITLAB, ProviderType.APPLE)))
        assertEquals(FlowAudience.STORES, FlowAudience.of("", emptySet()))
    }

    @Test
    fun theUpdatePromptIsForWhoNeverSawThePages() = demoTest(plan = FakePushPlan.NONE) {
        val preferences = koin.get<PreferenceStore>()
        val prompt = koin.getAll<LaunchNotice>().single()
        preferences.set(PreferenceKeys.hasSeenWelcome, false)
        assertFalse(prompt.isDue())
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
        assertTrue(prompt.isDue())
        preferences.set(PreferenceKeys.pushUpdatePromptShown, true)
        assertFalse(prompt.isDue())
    }

    @Test
    fun theUpdatePromptLeavesSubscribersAlone() = demoTest {
        koin.get<PreferenceStore>().set(PreferenceKeys.hasSeenWelcome, true)
        assertFalse(koin.getAll<LaunchNotice>().single().isDue())
    }

    @Test
    fun theRemovalTakesEverythingBackAndKeepsWhatStays() = demoTest {
        val push = koin.get<CodePush>()
        val _ = push.enable(GITHUB, repository(GITHUB, "northwind-labs/trailhead-ios"), CIPushScope.MINE)
        val removal = koin.get<WebhookRemoval>()
        removal.start()
        val result = assertNotNull(removal.progress.until { it?.isRunning == false })
        assertEquals(RemovalProgress.Phase.FINISHED, result.phase)
        assertTrue(result.removed > 0 && result.leftovers.isEmpty(), result.toString())
        assertTrue(
            koin.get<HubReader>().sources.first().run {
                repositories.isEmpty() && appStoreHooks.isEmpty() &&
                    playRevenueHooks.isEmpty()
            },
        )
        removal.close()
        assertNull(removal.progress.first())
    }

    @Test
    fun whatCouldNotBeRemovedIsListedAlsoAfterAnotherTry() = demoTest {
        val _ = koin.get<CodePush>().enable(GITHUB, repository(GITHUB, "northwind-labs/trailhead-ios"), CIPushScope.MINE)
        connectivity.isOnline.value = false
        val removal = koin.get<WebhookRemoval>()
        removal.start()
        val first = assertNotNull(removal.progress.until { it?.isRunning == false })
        assertTrue(first.leftovers.isNotEmpty())
        connectivity.isOnline.value = true
        removal.start()
        val second = assertNotNull(removal.progress.until { it?.isRunning == false && it.accounts.isNotEmpty() })
        assertTrue(second.leftovers.containsAll(first.leftovers))
    }

    @Test
    fun googlePlayLeavesTheHubWithItsFlagUnlessItHasAnAccount() = demoTest {
        val model = keep(HubViewModel(isInFlow = false, koin.get(), koin.get()))
        flags.set(FeatureFlag.GOOGLE_PLAY_ACCOUNTS, false)
        assertTrue(ProviderType.GOOGLE_PLAY in model.state.until { it.providers.isNotEmpty() }.stores)
        koin.get<StackDatabase>().accountDao().delete(PLAY)
        assertEquals(listOf(ProviderType.APPLE), model.state.until { ProviderType.GOOGLE_PLAY !in it.stores }.stores)
        flags.set(FeatureFlag.GOOGLE_PLAY_ACCOUNTS, true)
        model.state.until { ProviderType.GOOGLE_PLAY in it.stores }
    }

    @Test
    fun anAppOfGooglePlayCountsAsOnWithItsAccount() = demoTest {
        val item = StackProjectItem.GooglePlayApp(PLAY, "one.example.not.synced.yet")
        val project = koin
            .get<ProjectRepository>()
            .observe()
            .first()
            .first()
            .copy(items = listOf(item))
        val sources = koin.get<HubReader>().sources.first { PLAY in it.releaseAlertAccountIds }
        assertEquals(listOf(ProjectProvider(ProviderType.GOOGLE_PLAY, 1, 1)), count(project, sources))
        val off = sources.copy(releaseAlertAccountIds = emptySet(), playRevenueHooks = emptyList())
        assertEquals(listOf(ProjectProvider(ProviderType.GOOGLE_PLAY, 0, 1)), count(project, off))
    }

    @Test
    fun theSettingOfTheSystemIsReportedWhenTheAppComesBack() = demoTest {
        val permission = koin.get<NotificationPermission>()
        permission.reportSetting()
        assertEquals("true", properties[AnalyticsUserProperty.NOTIFICATIONS_ENABLED])
        access.isAllowed.value = false
        permission.reportSetting()
        assertEquals("false", properties[AnalyticsUserProperty.NOTIFICATIONS_ENABLED])
    }
}
