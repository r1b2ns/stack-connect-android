package one.zerosixteen.stackconnect.core.flags

import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PoliciesTest {
    private fun snapshot(vararg on: FeatureFlag) =
        FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(it in on, FlagSource.DEFAULT) })

    @Test
    fun existingPlayAccountsStayVisibleWhileTheFlagIsOff() {
        val policies = AccountPolicies(snapshot(), hasGoogleOAuthClient = true)

        assertFalse(policies.canAddAccounts(ProviderType.GOOGLE_PLAY))
        assertFalse(policies.showsProvider(ProviderType.GOOGLE_PLAY, emptyList()))
        assertTrue(policies.showsProvider(ProviderType.GOOGLE_PLAY, listOf(ProviderType.GOOGLE_PLAY)))
        assertTrue(policies.canAddAccounts(ProviderType.GITHUB))
    }

    @Test
    fun googleSignInNeedsTheClientAndBothFlagsForPlay() {
        val both = snapshot(FeatureFlag.GOOGLE_SIGN_IN, FeatureFlag.GOOGLE_PLAY_SIGN_IN)
        val general = snapshot(FeatureFlag.GOOGLE_SIGN_IN)

        assertTrue(AccountPolicies(both, true).offersGoogleSignIn(ProviderType.GOOGLE_PLAY))
        assertFalse(AccountPolicies(both, false).offersGoogleSignIn(ProviderType.GOOGLE_PLAY))
        assertFalse(AccountPolicies(general, true).offersGoogleSignIn(ProviderType.GOOGLE_PLAY))
        assertTrue(AccountPolicies(general, true).offersGoogleSignIn(ProviderType.FIREBASE))
        assertFalse(AccountPolicies(both, true).offersGoogleSignIn(ProviderType.APPLE))
    }

    @Test
    fun sensitiveScopesAreDroppedWhileOff() {
        val wanted = GoogleScopePolicy.sensitiveScopes + "openid"

        assertEquals(setOf("openid"), GoogleScopePolicy.requestable(wanted, snapshot()))
        assertEquals(wanted, GoogleScopePolicy.requestable(wanted, snapshot(FeatureFlag.GOOGLE_SENSITIVE_SCOPES)))
    }

    @Test
    fun releaseWritesNeedFlagScopeAndPermission() {
        val on = snapshot(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES)

        assertTrue(ReleaseWritePolicy.canWrite(on, null, "a.b", canEdit = true))
        assertTrue(ReleaseWritePolicy.canWrite(on, listOf("a.b"), "a.b", canEdit = true))
        assertFalse(ReleaseWritePolicy.canWrite(on, listOf("c.d"), "a.b", canEdit = true))
        assertFalse(ReleaseWritePolicy.canWrite(on, null, "a.b", canEdit = false))
        assertFalse(ReleaseWritePolicy.canWrite(snapshot(), null, "a.b", canEdit = true))
    }
}
