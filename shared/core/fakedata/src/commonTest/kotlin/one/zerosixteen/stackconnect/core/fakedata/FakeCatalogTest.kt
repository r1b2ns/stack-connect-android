package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.id
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class FakeCatalogTest {
    private val clock = FakeClock(Instant.parse("2026-12-22T09:00:00Z"))
    private val mode = FakeDataMode(isEnabled = true)
    private val catalog = FakeCatalog(mode, clock)

    private fun FakeCatalog.everything() = listOf(
        accounts,
        projects,
        signingAssets,
        accounts.map { appStoreApps(it.id) },
        accounts.map { playApps(it.id) },
        accounts.map { repositories(it.id) },
        revenue.map { it.events() },
        play.users(),
    )

    @Test
    fun theSameInstantGivesTheSameDemo() {
        assertEquals(catalog.everything(), FakeCatalog(mode, clock).everything())
    }

    @Test
    fun hashesMatchTheOnesOfIos() {
        // FNV-1a of "a" is af63dc4c8601ec8c; iOS drops the lowest bit.
        assertEquals("af63dc4c8601ec8c".toULong(16).shr(1).toLong(), stableHash("a"))
        assertEquals("ledger-pocket", slug("Ledger Pocket"))
    }

    @Test
    fun idsAreUnique() {
        val apps = catalog.accounts.flatMap { catalog.appStoreApps(it.id) }
        val ids = listOf(
            catalog.accounts.map { it.id },
            apps.map { it.app.id },
            apps.flatMap { app -> app.versions.map { it.version.id } },
            apps.flatMap { app -> app.builds.map { it.id } },
            apps.flatMap { app -> app.reviews.map { it.id } },
            catalog.playApps(FakeAccountIds.GOOGLE_PLAY).flatMap { app -> app.reviews.map { it.id } },
            catalog.accounts.flatMap { account -> catalog.repositories(account.id).map { it.repository.id } },
            catalog.revenue.flatMap { it.events() }.map { it.id },
        )

        ids.forEach { assertEquals(it.size, it.toSet().size) }
        assertEquals(9, apps.size)
    }

    @Test
    fun anAppSummarizesItsVersions() {
        val ledger = catalog.appStoreApps(FakeAccountIds.APP_STORE).first { it.app.name == "Ledger Pocket" }.app

        assertEquals(AppStoreState.IN_REVIEW, ledger.appStoreState)
        assertEquals("2.7.0", ledger.versionString)
        assertEquals(listOf("IOS", "MAC_OS"), ledger.platformVersions?.map { it.platform })
        assertEquals(2, ledger.awaitingVersions?.size)
        assertTrue(ledger.hasReviewPending)
    }

    @Test
    fun playReleasesHaveTheirReviewState() {
        val trailhead = catalog.playApps(FakeAccountIds.GOOGLE_PLAY).first()
        val states = trailhead.summaries.summaries.associate { it.versionCodes.first() to it.lifecycleState }

        assertEquals(GooglePlayReleaseLifecycleState.InReview, states["4302"])
        assertEquals(GooglePlayReleaseLifecycleState.Draft, states["4305"])
        assertEquals(GooglePlayReleaseLifecycleState.Published, states["4210"])
    }

    @Test
    fun projectsOnlyLinkWhatExists() {
        val linked = catalog.projects.flatMap { it.items }.map { it.accountId }

        assertTrue(catalog.accounts.map { it.id }.containsAll(linked))
        val onlyGitLab = FakeCatalog(mode.copy(codeHosts = setOf(CodeHostKind.GITLAB)), clock)
        val path = onlyGitLab.projects
            .single()
            .items
            .last()
            .externalRef
        assertTrue(onlyGitLab.repositories(FakeAccountIds.codeHost(CodeHostKind.GITLAB)).any { it.repository.fullPath == path })
    }

    @Test
    fun noAddressReachesARealHost() {
        val urls = Regex("https?://([^/\\s\"),]+)").findAll(catalog.everything().toString()).map { it.groupValues[1] }.toSet()

        assertNotEquals(emptySet(), urls)
        assertEquals(emptyList(), urls.filterNot { it.endsWith(".example") || it.endsWith(".invalid") })
    }

    @Test
    fun switchesAreReadLikeOnIos() {
        assertEquals(FakeDataMode(), FakeDataMode.parse(mapOf("StackFakeDataReset" to "YES")))
        val parsed = FakeDataMode.parse(
            mapOf("StackFakeData" to "YES", "StackFakeCodeHosts" to "github, nothing", "StackFakeExtraAccounts" to "3", "StackFakeDataEmpty" to "no"),
        )

        assertEquals(FakeDataMode(isEnabled = true, codeHosts = setOf(CodeHostKind.GITHUB), extraAccounts = 3), parsed)
    }
}
