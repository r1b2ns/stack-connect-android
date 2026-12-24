package one.zerosixteen.stackconnect.core.sync.play

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUserInvite
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.appstore.unused
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A change reaches Google Play once, and a lost answer is neither a failure nor a reason to send it again. */
class PlayWritesTest {
    /** Google Play in memory: one app with a rollout on production, and the people of its developer account. */
    private class Google : PlayConnection by unused() {
        val writes = mutableListOf<String>()
        var track = GooglePlayTrackModel(
            "production",
            listOf(GooglePlayReleaseModel("2.0 (20)", GooglePlayReleaseStatus.IN_PROGRESS, listOf("20"), userFraction = 0.2)),
        )
        val users = mutableListOf(user("dana@example.com"), user(OWN, listOf(GOOGLE_PLAY_ADMIN_PERMISSION)))

        /** What answers instead of the result, although the change was made. */
        var lost: AppError? = null

        /** The change does not arrive at all. */
        var isDeaf = false
        var canRead = true

        private suspend fun <T> write(name: String, change: () -> T): Outcome<T> {
            yield()
            writes += name
            if (isDeaf) return Outcome.Failure(AppError.Network())
            val value = change()
            return lost?.let { Outcome.Failure(it) } ?: Outcome.Success(value)
        }

        override suspend fun applyReleaseChange(
            packageName: String,
            track: String,
            change: GooglePlayReleaseChange,
            options: GooglePlayCommitOptions,
        ) = write(change::class.simpleName.orEmpty()) {
            this.track
                .copy(
                    releases = this.track.releases.map { it.copy(status = GooglePlayReleaseStatus.HALTED) },
                ).also { this.track = it }
        }

        override suspend fun tracks(packageName: String) =
            if (canRead) Outcome.Success(listOf(track)) else Outcome.Failure(AppError.Network())

        override suspend fun releaseSummaries(packageName: String, track: String): Outcome<List<GooglePlayReleaseSummaryModel>> =
            Outcome.Failure(AppError.Network())

        override suspend fun users(developerId: String) =
            if (canRead) Outcome.Success(users.toList()) else Outcome.Failure(AppError.Network())

        override suspend fun inviteUser(developerId: String, invite: PlayUserInvite) = write("invite") {
            user(invite.email, invite.accountPermissions, "INVITED").copy(grants = invite.grants).also { users += it }
        }

        override suspend fun deleteUser(developerId: String, email: String) = write("delete") {
            val _ = users.removeAll { it.email == email }
        }

        override suspend fun setGrant(developerId: String, email: String, grant: GooglePlayGrantModel) = write("grant") {
            users.replaceAll { if (it.email == email) it.copy(grants = listOf(grant)) else it }
            grant
        }
    }

    private class Bench(fixture: SyncFixture, val account: AccountModel, google: Google, isFlagOn: Boolean) {
        private val connections = object : AccountConnections by unused() {
            override suspend fun play(accountId: String): Outcome<PlayConnection> = Outcome.Success(google)
        }
        private val flags = object : FeatureFlags {
            override val changes =
                MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(isFlagOn, FlagSource.OVERRIDE) }))
        }
        val secrets = FakeSecretStore()
        val repository = PlayUserRepository(fixture.caches, connections, fixture.clock)
        val releases = PlayReleaseWriter(connections, fixture.caches, flags, fixture.clock)
        private val accounts = AccountRepository(fixture.database.accountDao(), secrets)
        val users =
            PlayUserWriter(connections, repository, PlayAccountCaller(accounts, secrets, FakePreferenceStore(), fixture.clock))

        suspend fun stored() = repository
            .observe(account.id)
            .first()
            ?.users
            .orEmpty()
            .map { it.email }
    }

    private val google = Google()
    private val halt = GooglePlayReleaseChange.Halt(listOf("20"))

    private fun test(isFlagOn: Boolean = true, change: (AccountModel) -> AccountModel = { it }, block: suspend Bench.() -> Unit) = runTest {
        SyncFixture(coroutineContext).use { fixture ->
            val account = fixture.account("p", ProviderType.GOOGLE_PLAY) {
                change(it.copy(googlePlayDeveloperId = "42", rules = AccountRules.full))
            }
            val bench = Bench(fixture, account, google, isFlagOn)
            val file = """{"type":"service_account","client_email":"$OWN"}"""
            val credentials = StackJson.encodeToString(GooglePlayCredentials.serializer(), GooglePlayCredentials(file))
            bench.secrets.write(SecretKeys.credentials("p"), credentials)
            bench.repository.refresh(account).getOrThrow()
            bench.block()
        }
    }

    @Test
    fun aDoubleTapHaltsOnce() = test {
        val answers = coroutineScope { List(2) { async { releases.apply(account, APP, "production", halt) } }.awaitAll() }
        assertTrue(answers.all { it is Outcome.Success })
        assertEquals(listOf("Halt"), google.writes)
    }

    @Test
    fun aLostAnswerIsLookedUp() = test {
        google.lost = AppError.Server(503, null)
        val track = releases.apply(account, APP, "production", halt).getOrThrow()
        assertEquals(GooglePlayReleaseStatus.HALTED, track.releases.single().status)
    }

    @Test
    fun nobodyKnowsWhatAnUnreadableAnswerDid() = test {
        google.lost = AppError.InvalidResponse()
        google.canRead = false
        assertEquals(Reason.RESULT_UNKNOWN, reason(releases.apply(account, APP, "production", halt)))
        google.canRead = true
        google.isDeaf = true
        val rollout = GooglePlayReleaseChange.SetRollout(listOf("20"), 0.5)
        assertEquals(Reason.RESULT_UNKNOWN, reason(releases.apply(account, APP, "production", rollout)))
        assertEquals(2, google.writes.size, "Never sent again")
    }

    @Test
    fun aRefusalIsARefusal() = test {
        google.lost = AppError.Server(400, "no")
        assertIs<AppError.Server>(releases.apply(account, APP, "production", halt).errorOrNull())
    }

    @Test
    fun nothingIsSentWhileTheFlagIsOff() = test(isFlagOn = false) {
        assertEquals(Reason.NOT_ALLOWED_BY_ACCOUNT, reason(releases.apply(account, APP, "production", halt)))
        assertTrue(google.writes.isEmpty())
    }

    @Test
    fun aPersonIsInvitedOnceAlsoWhenTheAnswerGetsLost() = test {
        google.lost = AppError.Network()
        users.invite(account, PlayUserInvite("kai@example.com", listOf("CAN_REPLY_TO_REVIEWS_GLOBAL"), emptyList())).getOrThrow()
        assertEquals(listOf("invite"), google.writes)
        assertTrue("kai@example.com" in stored())
    }

    @Test
    fun theOwnLoginIsNeverRemoved() = test {
        assertEquals(Reason.NOT_ALLOWED_BY_ACCOUNT, reason(users.remove(account, user(OWN))))
        val owner = google.users.first { it.email == OWN }
        assertEquals(Reason.NOT_ALLOWED_BY_ACCOUNT, reason(users.update(account, owner, emptyList(), null)))
        assertTrue(google.writes.isEmpty())
    }

    @Test
    fun anExpiredInvitationIsRemovedAndMadeAgain() = test {
        val expired = user("kai@example.com", listOf("CAN_REPLY_TO_REVIEWS_GLOBAL"), "INVITATION_EXPIRED")
        google.users += expired
        repository.refresh(account).getOrThrow()
        assertNull(users.resend(account, expired).getOrThrow().inviteError)
        assertEquals(listOf("delete", "invite"), google.writes)
        assertEquals(1, stored().count { it == expired.email })
    }

    @Test
    fun aSecondTapOnARowThatIsLeavingSendsNothing() = test {
        val dana = google.users.first()
        repeat(2) { users.remove(account, dana).getOrThrow() }
        assertEquals(listOf("delete"), google.writes)

        val expired = user("kai@example.com", state = "INVITATION_EXPIRED")
        google.users += expired
        repository.refresh(account).getOrThrow()
        google.writes.clear()
        repeat(2) { assertNull(users.resend(account, expired).getOrThrow().inviteError) }
        assertEquals(listOf("delete", "invite"), google.writes)
    }

    @Test
    fun anAccountOfSomeAppsStaysInThem() = test(change = { it.copy(appsBundles = listOf(APP)) }) {
        val dana = google.users.first()
        assertEquals(Reason.NOT_ALLOWED_BY_ACCOUNT, reason(users.setGrant(account, dana, GooglePlayGrantModel("com.other", listOf("X")))))
        assertEquals(Reason.NOT_ALLOWED_BY_ACCOUNT, reason(users.invite(account, PlayUserInvite("a@b.example", listOf("X"), emptyList()))))
        users.setGrant(account, dana, GooglePlayGrantModel(APP, listOf("CAN_ACCESS_APP"))).getOrThrow()
        assertEquals(listOf("grant"), google.writes)
    }

    private fun reason(outcome: Outcome<*>): Reason = assertIs<AppError.Refused>(outcome.errorOrNull()).reason

    private companion object {
        const val APP = "com.example.app"
        const val OWN = "publisher@example.iam.example"

        fun user(email: String, permissions: List<String> = emptyList(), state: String = "ACCESS_GRANTED") =
            GooglePlayUserModel(email, "developers/42/users/$email", state, null, permissions, emptyList())
    }
}
