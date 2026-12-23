package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.NewBetaGroup
import one.zerosixteen.stackconnect.core.sync.data.AppStoreTestFlightRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

/** TestFlight answers slowly and sometimes not at all: what it did is not done a second time. */
class TestFlightWritesTest {
    private val connection = FakeTestFlight()
    private val service = object : AccountConnections by unused() {
        override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> = Outcome.Success(connection)
    }
    private val testFlight = AppStoreTestFlightRepository(service)
    private val account = AccountModel("a", "Northwind", ProviderType.APPLE, Instant.fromEpochSeconds(0))

    private class FakeTestFlight : AppStoreConnection by unused() {
        val groups = mutableListOf<BetaGroupModel>()
        val testers = mutableListOf<BetaTesterModel>()
        var build = BuildModel("b", version = "7")
        var writes = 0
        var error: AppError? = null

        /** The change is made and its answer is lost, or it is refused with [error] before. */
        private suspend fun <T> write(change: () -> T): Outcome<T> {
            yield()
            writes++
            val refusal = error
            if (refusal != null && refusal !is AppError.Network) return Outcome.Failure(refusal)
            val value = change()
            return refusal?.let { Outcome.Failure(it) } ?: Outcome.Success(value)
        }

        override suspend fun betaGroups(appId: String): Outcome<List<BetaGroupModel>> = Outcome.Success(groups.toList())

        override suspend fun testers(groupId: String): Outcome<List<BetaTesterModel>> = Outcome.Success(testers.toList())

        override suspend fun buildDetail(buildId: String) = Outcome.Success(BuildDetailModel(build, emptyList(), emptyList()))

        override suspend fun createBetaGroup(appId: String, group: NewBetaGroup) =
            write { BetaGroupModel("g${groups.size}", group.name).also { groups += it } }

        override suspend fun deleteBetaGroup(id: String) = write { val _ = groups.removeAll { it.id == id } }

        override suspend fun addTester(groupId: String, email: String, firstName: String?, lastName: String?) =
            write { BetaTesterModel("t${testers.size}", firstName, lastName, email).also { testers += it } }

        override suspend fun expireBuild(buildId: String) = write { build = build.copy(isExpired = true) }
    }

    @Test
    fun aGroupWhoseAnswerGotLostIsFound() = runTest {
        testFlight.refreshGroups("a", "app").getOrThrow()
        connection.error = AppError.Network()
        assertEquals("g0", testFlight.createGroup(account, "app", NewBetaGroup("Hikers", isInternal = false)).getOrThrow().id)
        assertEquals(1, connection.groups.size)
        assertEquals(listOf("Hikers"), testFlight.observeGroups("a", "app").first()?.map { it.name })
    }

    @Test
    fun aGroupWithTheSameNameIsNotTakenForTheNewOne() = runTest {
        connection.groups += BetaGroupModel("old", "Hikers")
        testFlight.refreshGroups("a", "app").getOrThrow()
        connection.error = AppError.Network()
        assertEquals("g1", testFlight.createGroup(account, "app", NewBetaGroup("Hikers", isInternal = false)).getOrThrow().id)
    }

    @Test
    fun aRefusalIsAFailure() = runTest {
        connection.error = AppError.Forbidden()
        assertIs<AppError.Forbidden>(testFlight.expire(account, "b").errorOrNull())
        assertIs<AppError.Forbidden>(testFlight.addTester(account, "g", "nora@northwind.example", null, null).errorOrNull())
    }

    @Test
    fun whatIsGoneIsDeleted() = runTest {
        connection.groups += BetaGroupModel("old", "Hikers")
        testFlight.refreshGroups("a", "app").getOrThrow()
        connection.error = AppError.NotFound()
        testFlight.deleteGroup(account, "old").getOrThrow()
        assertEquals(emptyList(), testFlight.observeGroups("a", "app").first())
    }

    @Test
    fun aLostAnswerCountsWhenTheChangeIsThere() = runTest {
        connection.error = AppError.Network()
        testFlight.expire(account, "b").getOrThrow()
        testFlight.addTester(account, "g", "Nora@northwind.example", null, null).getOrThrow()
        assertEquals(2, connection.writes)
        assertTrue(connection.build.isExpired)
    }

    @Test
    fun anAccountThatMayOnlyViewWritesNothing() = runTest {
        val viewer = account.copy(origin = AccountOrigin.IMPORTED, rules = AccountRules(testFlight = listOf(AccountPermission.VIEW)))
        val answers = listOf(
            testFlight.expire(viewer, "b"),
            testFlight.deleteGroup(viewer, "g"),
            testFlight.createGroup(viewer, "app", NewBetaGroup("Hikers", isInternal = false)),
            testFlight.addTester(viewer, "g", "nora@northwind.example", null, null),
        )
        assertTrue(answers.all { (it.errorOrNull() as? AppError.Refused)?.reason == AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT })
        assertEquals(0, connection.writes)
    }
}
