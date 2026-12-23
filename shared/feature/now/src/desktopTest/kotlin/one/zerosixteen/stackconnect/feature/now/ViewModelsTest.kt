package one.zerosixteen.stackconnect.feature.now

import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.accountHomeRoute
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowLayouts
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowReadStates
import one.zerosixteen.stackconnect.core.now.isList
import one.zerosixteen.stackconnect.core.now.needsSignIn
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInOutcome
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.now.board.NowState
import one.zerosixteen.stackconnect.feature.now.board.NowViewModel
import one.zerosixteen.stackconnect.feature.now.common.DismissMethod
import one.zerosixteen.stackconnect.feature.now.edit.EditNowViewModel
import one.zerosixteen.stackconnect.feature.now.gallery.GalleryEntry
import one.zerosixteen.stackconnect.feature.now.gallery.GalleryState
import one.zerosixteen.stackconnect.feature.now.gallery.GalleryViewModel
import one.zerosixteen.stackconnect.feature.now.home.CustomizeViewModel
import one.zerosixteen.stackconnect.feature.now.home.HomeViewModel
import one.zerosixteen.stackconnect.feature.now.list.ListSubject
import one.zerosixteen.stackconnect.feature.now.list.WidgetListViewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ViewModelsTest {
    private fun Demo.now() = keep(koin.get<NowViewModel>())

    private suspend fun NowViewModel.loaded() = state.until { !it.isLoading && it.widgets.isNotEmpty() }

    private fun NowState.cards(kind: NowWidgetKind): List<NowCard> =
        (widgets.first { it.kind == kind }.body as NowWidgetBody.Cards).cards

    @Test
    fun theBoardShowsWhatTheDemoHas() = demoTest {
        val state = now().loaded()
        assertEquals(NowLayouts.default.widgets.map { it.kind }, state.widgets.map { it.kind })
        assertTrue(state.counts.live > 0 && state.counts.attention > 0)
        assertEquals(null, state.offlineFor)
    }

    @Test
    fun withoutAnAccountThereIsOnlyTheInvitation() = demoTest(FakeDataMode(isEnabled = true, startsEmpty = true)) {
        val state = now().state.until { !it.isLoading }
        assertFalse(state.hasAccounts)
    }

    @Test
    fun offlineItSaysHowOldEverythingIs() = demoTest {
        val model = now()
        model.loaded()
        model.refresh()
        model.isRefreshing.until { !it }
        connectivity.isOnline.value = false
        assertTrue(model.state.until { it.offlineFor != null }.hasWidgets)
    }

    @Test
    fun aTappedCardOpensItsItemAndIsSeen() = demoTest {
        val model = now()
        val state = model.loaded()
        val card = state.cards(NowWidgetKind.ATTENTION).first { it.destination.accountId != null }
        model.openItem(state.widgets.first { it.kind == NowWidgetKind.ATTENTION }, card.destination, card)
        assertEquals(card.destination.route(), model.routes.first())
        koin.get<NowReadStates>().state.until { card.id in it.seenCardIds }
        val event = tracker.of(AnalyticsAction.TODAY_CARD_OPENED).single()
        assertEquals("attention".analytics, event[AnalyticsParameterKey.SECTION])
    }

    @Test
    fun anItemOfAnAccountThatIsGoneSaysSo() = demoTest {
        val model = now()
        val widget = model.loaded().widgets.first()
        model.openItem(widget, NowDestination.App(ProviderType.APPLE, "gone", "1"), null)
        model.isAccountMissing.until { it }
        model.closeMissingAccount()
        assertFalse(model.isAccountMissing.value)
    }

    @Test
    fun aDismissedCardComesBackWithUndo() = demoTest {
        val model = now()
        val card = model.loaded().cards(NowWidgetKind.LIVE).first()
        model.dismiss(card, DismissMethod.MENU)
        model.state.until { state -> state.cards(NowWidgetKind.LIVE).none { it.id == card.id } }
        model.notices.first().onAction()
        model.state.until { state -> state.cards(NowWidgetKind.LIVE).any { it.id == card.id } }
    }

    @Test
    fun aSignedOutAccountHasABannerAndThenARow() = demoTest(FakeDataMode(isEnabled = true, seedsAppleIdSession = true)) {
        val account = koin
            .get<AccountRepository>()
            .accounts
            .first()
            .first { it.needsSignIn(AccountIssue.SIGN_IN_EXPIRED) }
        issues.value = mapOf(account.id to AccountIssue.SIGN_IN_EXPIRED)
        val model = now()
        val shown = model.state.until { it.banners.signIns.isNotEmpty() }
        assertEquals(listOf(account.id), shown.banners.signIns.map { it.id })
        assertEquals(emptyList(), shown.signIns)
        model.closeSignIns()
        val closed = model.state.until { it.banners.signIns.isEmpty() }
        assertEquals(listOf(account.id), closed.signIns.map { it.id })
        model.signIn(account)
        assertEquals(ConnectAccountRoute.reconnect(account.id, ConnectSource.NOW), model.routes.first())
    }

    @Test
    fun agreementsAreAskedForUntilClosed() = demoTest {
        val account = koin
            .get<AccountRepository>()
            .accounts
            .first()
            .first { it.providerType == ProviderType.APPLE }
        issues.value = mapOf(account.id to AccountIssue.PENDING_AGREEMENTS)
        val model = now()
        model.state.until { it.banners.agreements.isNotEmpty() }
        model.closeAgreements(account)
        model.state.until { !it.isLoading && it.banners.agreements.isEmpty() }
    }

    @Test
    fun theOrderIsStoredWhenAWidgetIsDropped() = demoTest {
        val model = keep(koin.get<EditNowViewModel> { parametersOf("menu") })
        val ids = model.state
            .until { it.widgets.isNotEmpty() }
            .widgets
            .map { it.id }
        model.drag(ids[0], ids[1])
        model.drag(ids[0], ids[2])
        val expected = listOf(ids[1], ids[2], ids[0]) + ids.drop(3)
        assertEquals(
            expected,
            model.state
                .until { it.widgets.first().id == ids[1] && it.widgets[2].id == ids[0] }
                .widgets
                .map { it.id },
        )
        val layouts = koin.get<NowLayoutStore>()
        assertEquals(
            ids,
            layouts.layout
                .first()
                .widgets
                .map { it.id },
            "Nothing is stored under the finger",
        )
        model.drop()
        assertEquals(
            expected,
            layouts.layout
                .until { it.widgets.first().id != ids[0] }
                .widgets
                .map { it.id },
        )
        val event = withTimeout(20.seconds) {
            while (tracker.of(AnalyticsAction.NOW_WIDGET_MOVED).isEmpty()) delay(5)
            tracker.of(AnalyticsAction.NOW_WIDGET_MOVED).single()
        }
        assertEquals(0.analytics to 2.analytics, event[AnalyticsParameterKey.FROM_INDEX] to event[AnalyticsParameterKey.TO_INDEX])
    }

    @Test
    fun aWidgetMovesOneStepAndLeaves() = demoTest {
        val model = keep(koin.get<EditNowViewModel> { parametersOf("menu") })
        val widgets = model.state.until { it.widgets.isNotEmpty() }.widgets
        model.move(widgets[1], -1)
        model.state.until { it.widgets.first().id == widgets[1].id }
        model.move(widgets[1], -1)
        model.remove(widgets[1])
        assertEquals(
            widgets.size - 1,
            model.state
                .until { state -> state.widgets.none { it.id == widgets[1].id } }
                .widgets.size,
        )
    }

    @Test
    fun theGalleryAddsAWidgetForEachProject() = demoTest {
        val model = keep(koin.get<GalleryViewModel> { parametersOf("toolbar") })

        fun GalleryState.entry(kind: NowWidgetKind) = groups.flatMap { it.second }.first { it.kind == kind }
        val first = model.state.until { !it.isLoading }
        assertEquals(GalleryEntry.Status.ON_NOW, first.entry(NowWidgetKind.LIVE).status)
        assertEquals(GalleryEntry.Status.CAN_ADD, first.entry(NowWidgetKind.RELEASE_RADAR).status)
        val targets = first.entry(NowWidgetKind.REALTIME).targets
        assertTrue(targets.size > 1)
        targets.forEach { model.add(NowWidgetKind.REALTIME, it.option.target) }
        val full = model.state.until { it.entry(NowWidgetKind.REALTIME).status == GalleryEntry.Status.ON_NOW }.entry(NowWidgetKind.REALTIME)
        model.remove(
            NowWidgetKind.REALTIME,
            full.targets
                .first()
                .widgetId
                .orEmpty(),
        )
        model.state.until { it.entry(NowWidgetKind.REALTIME).status == GalleryEntry.Status.CAN_ADD }
    }

    @Test
    fun everyListHasItsItems() = demoTest {
        NowWidgetKind.entries
            .filter { it.isList && it != NowWidgetKind.REVIEWS }
            .map(
                ListSubject::Widget,
            ).plus(ListSubject.RecentRuns)
            .forEach { subject ->
                val model = keep(koin.get<WidgetListViewModel> { parametersOf(subject) })
                assertFalse(model.state.until { !it.isLoading }.isEmpty, "$subject")
            }
    }

    @Test
    fun allAppsStartsWithoutWidgetsAndKeepsTheOnesAdded() = demoTest {
        val home = keep(koin.get<HomeViewModel>())
        val state = home.state.until { !it.isLoading && it.accounts.isNotEmpty() }
        assertEquals(emptyList(), state.widgets)
        val customize = keep(koin.get<CustomizeViewModel>())
        customize.state.until { !it.isLoading }
        customize.add(HomeWidgetKind.IN_REVIEW)
        customize.add(HomeWidgetKind.RUNNING_PIPELINES)
        customize.add(HomeWidgetKind.IN_REVIEW)
        val active = customize.state.until { it.active.size == 2 }.active
        home.state.until { it.widgets.size == 2 }
        customize.drag(active[1].id, active[0].id)
        customize.drop()
        home.state.until {
            it.widgets
                .first()
                .configuration.kind == HomeWidgetKind.RUNNING_PIPELINES
        }
        home.openAccount(state.accounts.first().account)
        assertEquals(
            state.accounts
                .first()
                .account
                .let { accountHomeRoute(it.id, it.providerType) },
            home.routes.first(),
        )
    }

    @Test
    fun aWidgetOfAProjectThatIsGoneCanStillBeRemoved() = demoTest {
        koin.get<NowLayoutStore>().update { layout ->
            with(NowLayouts) { layout.add(NowWidgetKind.PROJECT_SPOTLIGHT, NowWidgetTarget.Project("gone")) }
        }
        val model = keep(koin.get<GalleryViewModel> { parametersOf("toolbar") })
        val entry = model.state
            .until { !it.isLoading }
            .groups
            .flatMap { it.second }
            .first { it.kind == NowWidgetKind.PROJECT_SPOTLIGHT }
        assertTrue(entry.isOnNow)
        assertEquals(listOf("gone"), entry.targets.filter { it.isGone }.map { it.option.name })
        assertEquals(GalleryEntry.Status.CAN_ADD, entry.status)
    }

    @Test
    fun aRefreshIsCountedWithItsResult() = demoTest {
        val model = now()
        model.loaded()
        model.refresh()
        val event = withTimeout(20.seconds) {
            while (tracker.of(AnalyticsAction.REFRESH).isEmpty()) delay(5)
            tracker.of(AnalyticsAction.REFRESH).single()
        }
        assertEquals("success".analytics, event[AnalyticsParameterKey.RESULT])
    }

    @Test
    fun aClosedSignInBannerComesBackWhenItExpiresAgain() = demoTest(FakeDataMode(isEnabled = true, seedsAppleIdSession = true)) {
        val account = koin
            .get<AccountRepository>()
            .accounts
            .first()
            .first { it.needsSignIn(AccountIssue.SIGN_IN_EXPIRED) }
        val expired = mapOf(account.id to AccountIssue.SIGN_IN_EXPIRED)
        issues.value = expired
        val model = now()
        model.state.until { it.banners.signIns.isNotEmpty() }
        model.closeSignIns()
        model.state.until { it.banners.signIns.isEmpty() && it.signIns.isNotEmpty() }
        issues.value = emptyMap()
        model.state.until { it.signIns.isEmpty() }
        issues.value = expired
        model.state.until { it.banners.signIns.isNotEmpty() }
    }

    @Test
    fun itTellsWhenItSignedInAgainByItself() = demoTest {
        // Apple asks for no code on a device it knows.
        val withoutCode = object : AppleIdSignInInterface by FakeAppleSignIn() {
            override suspend fun start(email: String, password: String) = AppleSignInStep.Done(emptyList())
        }
        koin.loadModules(listOf(module { single<AppleSignInFactory> { AppleSignInFactory { withoutCode } } }))
        val model = now()
        model.loaded()
        koin.get<ApplePasswordStore>().save("dana@example.com", "secret")
        koin.get<AppleSessionStatus>().markExpired("dana@example.com")
        assertEquals(AppleAutoSignInOutcome.DONE, koin.get<AppleAutoSignIn>().onExpired("dana@example.com"))
        assertEquals("Apple account reconnected", withTimeout(20.seconds) { model.notices.first() }.text.resolve())
    }
}
