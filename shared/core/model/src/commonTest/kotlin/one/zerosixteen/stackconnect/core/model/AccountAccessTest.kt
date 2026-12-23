package one.zerosixteen.stackconnect.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AccountAccessTest {
    private val now = Instant.parse("2026-01-15T12:00:00Z")
    private val account = AccountModel("1", "Trailhead", ProviderType.APPLE, now)

    @Test
    fun strongerPermissionsIncludeTheWeakerOnes() {
        fun with(permission: AccountPermission) = account.copy(rules = AccountRules(users = listOf(permission)))
        assertTrue(with(AccountPermission.DELETE).canEdit(AccountRuleResource.USERS))
        assertTrue(with(AccountPermission.ADD).canView(AccountRuleResource.USERS))
        assertFalse(with(AccountPermission.EDIT).canDelete(AccountRuleResource.USERS))
        assertFalse(with(AccountPermission.VIEW).canEdit(AccountRuleResource.USERS))
        assertFalse(with(AccountPermission.UNKNOWN).canView(AccountRuleResource.USERS))
    }

    @Test
    fun missingRulesAreFilledOnlyForCreatedAccounts() {
        val partial = account.copy(rules = AccountRules(apps = listOf(AccountPermission.VIEW)))
        val filled = partial.withMissingRules()
        assertEquals(listOf(AccountPermission.VIEW), filled.rules.apps)
        assertTrue(filled.canDelete(AccountRuleResource.PROVISIONING))
        val imported = partial.copy(origin = AccountOrigin.IMPORTED)
        assertEquals(imported, imported.withMissingRules())
        assertEquals(AccountRules.full, account.withMissingRules().rules)
    }

    @Test
    fun anEmptyScopeAllowsEveryApp() {
        assertTrue(account.copy(appsBundles = emptyList()).allowsApp("a"))
        assertFalse(account.copy(appsBundles = listOf("b")).allowsApp("a"))
    }

    @Test
    fun expiry() {
        assertTrue(account.copy(expirationDate = now).isExpired(now))
        assertTrue(account.copy(expirationDate = now + 24.hours).isExpiringSoon(now))
        assertFalse(account.copy(expirationDate = now + 25.hours).isExpiringSoon(now))
    }

    @Test
    fun theCoreKnowsAnIndividualKeyByItsOwnId() {
        assertEquals("KEY", AppleCredentials(" ", "KEY", "p8").coreAccountId)
        assertEquals("ISSUER", AppleCredentials("ISSUER", "KEY", "p8").coreAccountId)
        assertEquals("a@b.c", AppleCredentials("", "", "", AppleWebSessionReference("a@b.c", 1, "Team")).coreAccountId)
    }

    @Test
    fun phasedReleaseDays() {
        val steps = PhasedReleaseSchedule.steps(PhasedReleaseModel("1", PhasedReleaseStatus.PAUSED, currentDayNumber = 3))
        assertEquals(PhasedReleaseSchedule.Progress.DONE, steps[1].progress)
        assertEquals(PhasedReleaseSchedule.Progress.CURRENT, steps[2].progress)
        assertEquals(5, steps[2].percentage)
        assertTrue(PhasedReleaseSchedule.steps(null).all { it.progress == PhasedReleaseSchedule.Progress.UPCOMING })
        assertTrue(
            PhasedReleaseSchedule.steps(PhasedReleaseModel("1", PhasedReleaseStatus.COMPLETE)).all {
                it.progress == PhasedReleaseSchedule.Progress.DONE
            },
        )
    }

    @Test
    fun aDemoPasswordIsNeverPrinted() {
        assertFalse("hidden" in ReviewContactModel("1", demoAccountPassword = "hidden").toString())
    }
}
