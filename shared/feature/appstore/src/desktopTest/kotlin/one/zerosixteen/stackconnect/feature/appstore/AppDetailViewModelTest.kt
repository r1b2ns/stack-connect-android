package one.zerosixteen.stackconnect.feature.appstore

import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreOfferCodeRepository
import one.zerosixteen.stackconnect.feature.appstore.app.AppDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.app.AppEntry
import one.zerosixteen.stackconnect.feature.appstore.app.NewVersionViewModel
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionPrompt
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AppDetailViewModelTest {
    private fun Demo.detail(appId: String) = keep(koin.get<AppDetailViewModel> { parametersOf(STUDIO, appId) })

    @Test
    fun eachPlatformShowsItsTwoNewestVersions() = demoTest {
        val state = detail(LEDGER).state.until { it.platforms.size == 2 }
        assertEquals(listOf(AppPlatform.IOS, AppPlatform.MAC_OS), state.platforms.map { it.platform })
        assertTrue(state.platforms.all { it.versions.size in 1..2 })
        assertEquals(
            listOf(VersionAction.CANCEL_REVIEW),
            state.platforms
                .first()
                .versions
                .first()
                .actions,
        )
    }

    @Test
    fun aRejectedVersionLeadsToTheResolutionCenter() = demoTest {
        assertTrue(detail(MOSAIC).state.until { it.platforms.isNotEmpty() }.hasRejection)
        assertFalse(detail(TRAILHEAD).state.until { it.platforms.isNotEmpty() }.hasRejection)
    }

    @Test
    fun offerCodesShowOnlyForAnAppWithSubscriptions() = demoTest {
        assertTrue(detail(TRAILHEAD).state.until { it.showsOfferCodes }.showsOfferCodes)
        val ledger = detail(LEDGER)
        ledger.state.until { it.platforms.isNotEmpty() && !it.isRefreshing }
        assertFalse(ledger.state.value.showsOfferCodes)
    }

    @Test
    fun theOfferCodesEntryShowsTheLastAnswerBeforeTheCheckReturns() = demoTest {
        remember(LEDGER, isOffered = true)
        val waiting = object : AccountConnections {
            override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> = awaitCancellation()

            override suspend fun play(accountId: String): Outcome<PlayConnection> = awaitCancellation()

            override suspend fun firebase(accountId: String): Outcome<FirebaseConnection> = awaitCancellation()
        }
        val offerCodes = AppStoreOfferCodeRepository(waiting, koin.get())
        val detail = keep(AppDetailViewModel(STUDIO, LEDGER, koin.get(), koin.get(), offerCodes, koin.get(), tracker))

        assertTrue(detail.state.until { !it.isLoading }.showsOfferCodes)
    }

    @Test
    fun anAnswerWithoutSubscriptionsHidesTheEntryThatWasShown() = demoTest {
        remember(LEDGER, isOffered = true)
        val ledger = detail(LEDGER)

        assertFalse(ledger.state.until { !it.isLoading && !it.showsOfferCodes }.showsOfferCodes)
        assertEquals(false, koin.get<AppStoreOfferCodeRepository>().observeOffered(STUDIO, LEDGER).first())
    }

    private suspend fun Demo.remember(appId: String, isOffered: Boolean) {
        val _ = koin.get<CacheStore>().save(
            CacheTypes.offerCodesAvailability,
            CacheIds.offerCodesAvailability(STUDIO, appId),
            isOffered,
            STUDIO,
        )
    }

    @Test
    fun anAppNobodyKnowsIsGone() = demoTest {
        assertTrue(detail("none").state.until { !it.isLoading }.isGone)
    }

    @Test
    fun aReleaseIsAskedForAndSentOnce() = demoTest {
        val detail = detail(MOSAIC)
        val version = version(MOSAIC, AppStoreState.PENDING_DEVELOPER_RELEASE)
        detail.ask(VersionAction.RELEASE, version)
        assertEquals(VersionPrompt.Confirm(VersionAction.RELEASE, version), detail.prompt.value)
        assertEquals(AppStoreState.PENDING_DEVELOPER_RELEASE, version(MOSAIC, AppStoreState.PENDING_DEVELOPER_RELEASE).appStoreState)

        detail.confirm()
        detail.confirm()

        detail.notices.first()
        assertNull(detail.prompt.value)
        assertTrue(versions(MOSAIC).first { it.id == version.id }.appStoreState != AppStoreState.PENDING_DEVELOPER_RELEASE)
        assertEquals(1, tracker.count(AnalyticsAction.RELEASE_VERSION))
    }

    @Test
    fun aRoleThatOnlyLooksHasNoActions() = demoTest {
        setRules { it.copy(version = listOf(AccountPermission.VIEW), apps = listOf(AccountPermission.VIEW)) }
        val detail = detail(LEDGER)
        val state = detail.state.until { it.platforms.isNotEmpty() }
        assertTrue(state.platforms.all { platform -> platform.versions.all { it.actions.isEmpty() } })
        assertFalse(state.canCreateVersion)
        assertFalse(detail.open(AppEntry.SUBMISSIONS))
        assertEquals(UiText.of(Res.string.permission_denied), detail.problem.value?.title)
    }

    @Test
    fun aVersionIsCreatedForEachPlatform() = demoTest {
        val form = keep(koin.get<NewVersionViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        form.create()
        assertTrue(form.state.value.isPlatformMissing)
        val before = versions(TRAILHEAD).size
        form.toggle(AppPlatform.TV_OS, true)
        form.toggle(AppPlatform.VISION_OS, true)
        // The app does both on its main thread. Here the suggestion comes from another one.
        withTimeout(20.seconds) { while (form.version.text.isEmpty()) delay(10.milliseconds) }
        form.version.edit { replace(0, length, "9.0.0") }

        form.create()
        form.create()

        form.state.until { it.isDone || it.error != null }
        assertNull(form.state.value.error)
        form.isWriting.until { !it }
        form.create()
        assertFalse(form.isWriting.value)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_VERSION))
        assertEquals(before + 2, versions(TRAILHEAD).size)
    }
}
