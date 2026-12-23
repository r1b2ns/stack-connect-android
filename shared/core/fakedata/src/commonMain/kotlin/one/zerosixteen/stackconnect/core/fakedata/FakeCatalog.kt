package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider

/**
 * The whole demo, account by account. The seeder writes it to the database; the fake providers of each feature
 * answer from it, so what a refresh brings agrees with what was seeded.
 */
class FakeCatalog(private val mode: FakeDataMode, internal val clock: FakeClock) {
    private val northwind = AscCatalog(
        northwindTeam(includesWhiteLabel = CodeHostKind.AZURE_DEV_OPS in mode.codeHosts),
        FakeAccountIds.APP_STORE,
        clock,
    )
    private val personal = AscCatalog(ascPersonal, FakeAccountIds.PERSONAL_APP_STORE, clock)
    internal val teams = mapOf(NORTHWIND_ISSUER_ID to northwind, PERSONAL_ISSUER_ID to personal)
    internal val play = PlayCatalog(FakeAccountIds.GOOGLE_PLAY, clock)
    internal val codeHosts = mode.codeHosts.associateWith { CodeHostCatalog(it, FakeAccountIds.codeHost(it), clock) }

    internal val accounts = demoAccounts(mode, clock)
    internal val projects = demoProjects(mode, clock)

    internal val signingAssets = listOf(northwind, personal).map { it.signingAssets() }
    internal val revenue = listOf(
        RevenueCatalog(RevenueEventProvider.APP_STORE, FakeAccountIds.APP_STORE, "6479201101", clock),
        RevenueCatalog(RevenueEventProvider.GOOGLE_PLAY, FakeAccountIds.GOOGLE_PLAY, "com.northwind.trailhead", clock),
    )

    fun appStoreApps(accountId: String): List<FakeAppStoreApp> = when (accountId) {
        FakeAccountIds.APP_STORE -> northwind.apps
        FakeAccountIds.PERSONAL_APP_STORE -> personal.apps
        else -> emptyList()
    }

    fun playApps(accountId: String): List<FakePlayApp> = if (accountId == FakeAccountIds.GOOGLE_PLAY) play.apps else emptyList()

    fun firebaseProjects(accountId: String): List<FakeFirebaseProject> =
        if (accountId == FakeAccountIds.FIREBASE) FirebaseCatalog.projects else emptyList()

    fun repositories(accountId: String): List<FakeRepository> =
        codeHosts.entries
            .firstOrNull { (host, _) -> FakeAccountIds.codeHost(host) == accountId }
            ?.value
            ?.repositories
            .orEmpty()
}
