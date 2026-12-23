package one.zerosixteen.stackconnect.core.providers

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.resources.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class AccountFeaturesTest {
    private val now = Instant.parse("2026-01-10T00:00:00Z")
    private val account = AccountModel("1", "Northwind", ProviderType.APPLE, now)
    private val session = account.copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)

    @Test
    fun onlyAppleIdSessionsMissFeatures() {
        assertEquals(
            3,
            AccountFeature.entries
                .mapNotNull { it.denial(session) }
                .distinct()
                .size,
        )
        assertTrue(AccountFeature.entries.all { it.denial(account) == null })
        val google = session.copy(providerType = ProviderType.GOOGLE_PLAY, authMethod = AccountAuthMethod.GOOGLE_SIGN_IN)
        assertTrue(AccountFeature.entries.all { it.denial(google) == null })
    }

    @Test
    fun onlyKeysOfTheOwnerAreExported() {
        assertTrue(account.canBeExported)
        assertTrue(account.copy(providerType = ProviderType.GOOGLE_PLAY).canBeExported)
        assertFalse(session.canBeExported)
        assertFalse(account.copy(origin = AccountOrigin.IMPORTED).canBeExported)
        assertFalse(account.copy(providerType = ProviderType.FIREBASE).canBeExported)
    }

    @Test
    fun theMostSeriousIssueShows() {
        fun issue(
            account: AccountModel,
            session: AccountIssue.Session = AccountIssue.Session.VALID,
        ) = AccountIssue.of(account, session, now).firstOrNull()
        assertNull(issue(account))
        val pending = account.copy(hasPendingAgreements = true)
        assertEquals(AccountIssue.PENDING_AGREEMENTS, issue(pending))
        assertEquals(AccountIssue.SIGN_IN_EXPIRED, issue(pending, AccountIssue.Session.EXPIRED))
        assertEquals(AccountIssue.RECONNECTING, issue(pending, AccountIssue.Session.RECONNECTING))
        assertEquals(AccountIssue.MISSING_CREDENTIALS, issue(account, AccountIssue.Session.MISSING))
        assertEquals(AccountIssue.SHARE_EXPIRES_SOON, issue(account.copy(expirationDate = now + 3.hours)))
        assertEquals(AccountIssue.SHARE_EXPIRED, issue(pending.copy(expirationDate = now)))
    }

    @Test
    fun everyIssueIsToldTheMostSeriousFirst() {
        val shared = account.copy(hasPendingAgreements = true, expirationDate = now + 3.hours)
        assertEquals(
            listOf(AccountIssue.MISSING_CREDENTIALS, AccountIssue.PENDING_AGREEMENTS, AccountIssue.SHARE_EXPIRES_SOON),
            AccountIssue.of(shared, AccountIssue.Session.MISSING, now),
        )
        // What ended does not also end soon.
        assertEquals(
            listOf(AccountIssue.SHARE_EXPIRED, AccountIssue.PENDING_AGREEMENTS),
            AccountIssue.of(shared.copy(expirationDate = now), AccountIssue.Session.VALID, now),
        )
        assertEquals(emptyList(), AccountIssue.of(account, AccountIssue.Session.VALID, now))
    }

    @Test
    fun reconnectingHelpsOnlySomeErrors() {
        assertTrue(AppError.Refused(Reason.GOOGLE_SESSION_EXPIRED).needsReconnection)
        assertFalse(AppError.Refused(Reason.API_DISABLED).needsReconnection)
        assertFalse(AppError.Offline().needsReconnection)
    }

    @Test
    fun servicesHaveTheirCapabilities() {
        assertTrue(ServiceCapability.SIGNING in ProviderType.APPLE.capabilities)
        assertFalse(ServiceCapability.ANALYTICS in ProviderType.GOOGLE_PLAY.capabilities)
        assertEquals(ServiceCategory.CODE, ProviderType.GITLAB.category)
        assertFalse(CodeHostCapability.INBOX_MUTING in CodeHostKind.GITLAB.capabilities)
        assertFalse(CodeHostCapability.STARRING in CodeHostKind.AZURE_DEV_OPS.capabilities)
    }

    @Test
    fun codeHostErrorsNameTheHost() {
        val gitlab = CodeHostErrors(CodeHostKind.GITLAB)
        val wait = assertIs<UiText.Resource>(gitlab.text(AppError.RateLimited(retryAfter = 61.seconds)).title)
        assertEquals(listOf<Any>("GitLab", 2), wait.arguments)
        assertNotEquals(
            gitlab.text(AppError.NotFound(), CodeHostErrors.Operation.CONNECT),
            gitlab.text(AppError.NotFound()),
        )
        assertNotEquals(
            gitlab.text(AppError.Server(422), CodeHostErrors.Operation.CHANGE_RUN),
            gitlab.text(AppError.Server(422)),
        )
        assertNotEquals(gitlab.text(AppError.Forbidden()), CodeHostErrors(CodeHostKind.AZURE_DEV_OPS).text(AppError.Forbidden()))
    }
}
