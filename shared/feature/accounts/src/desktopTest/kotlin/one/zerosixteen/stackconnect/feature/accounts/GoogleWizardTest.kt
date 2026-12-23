package one.zerosixteen.stackconnect.feature.accounts

import androidx.lifecycle.ViewModelStore
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.fakedata.FAKE_GOOGLE_EMAIL
import one.zerosixteen.stackconnect.core.fakedata.FAKE_GOOGLE_LOGIN_ID
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogin
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.google_didnt_grant_the_access
import one.zerosixteen.stackconnect.core.resources.google_play_releases_reviews_and_users
import one.zerosixteen.stackconnect.core.resources.no_connection_to_google_check_your
import one.zerosixteen.stackconnect.core.resources.select_at_least_one_app
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_open_this
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_see_any
import one.zerosixteen.stackconnect.core.resources.this_google_account_is_already_added_as
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.accounts.wizard.GoogleConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardStep
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Google Play and Firebase accounts through a Google login. */
internal class GoogleWizardTest {
    private val jordan = GoogleLogin(FAKE_GOOGLE_LOGIN_ID, FAKE_GOOGLE_EMAIL, isNew = true)
    private val releases = UiText.of(Res.string.google_play_releases_reviews_and_users)
    private val WizardViewModel.now get() = state.value
    private val WizardViewModel.google get() = connector as GoogleConnector

    private fun AccountsFixture.allow(login: GoogleLogin) {
        google.result = GoogleSignInResult.SignedIn(login)
    }

    private fun AccountsFixture.google(provider: ProviderType, login: GoogleLogin = jordan): WizardViewModel {
        flags[FeatureFlag.GOOGLE_SIGN_IN] = true
        flags[FeatureFlag.GOOGLE_PLAY_SIGN_IN] = true
        google.isConfigured = true
        allow(login)
        return wizard(ConnectAccountRoute.provider(provider, ConnectSource.HOME)).also { it.choose(WizardMethod.GOOGLE) }
    }

    private suspend fun AccountsFixture.addProject(id: String, login: String, project: String? = null): AccountModel {
        secrets.writeObject(SecretKeys.credentials(id), FirebaseCredentials("", login))
        return add(id, ProviderType.FIREBASE) {
            it.copy(authMethod = AccountAuthMethod.GOOGLE_SIGN_IN, appsBundles = project?.let(::listOf))
        }
    }

    /** As the screen does when it goes. */
    private fun WizardViewModel.leave() = ViewModelStore().run {
        put("wizard", this@leave)
        clear()
    }

    @Test
    fun oneAccountServesTheAppsThatAreChosen() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY)
        wizard.next()
        assertEquals(WizardStep.ITEMS, wizard.now.step)
        assertTrue(wizard.now.isEverythingSelected)
        val left = wizard.now.items.first()
        wizard.toggle(left)
        wizard.next()
        assertEquals(FAKE_GOOGLE_EMAIL, wizard.name.text.toString())
        wizard.next()
        assertEquals(WizardStep.DONE, wizard.now.step)

        val account = fixture.accounts.all().single()
        assertEquals(AccountAuthMethod.GOOGLE_SIGN_IN, account.authMethod)
        assertFalse(left.id in account.appsBundles.orEmpty())
        val stored = assertIs<SecretRead.Found<GooglePlayCredentials>>(fixture.accounts.credentials<GooglePlayCredentials>(account.id))
        assertEquals(GooglePlayCredentials("", FAKE_GOOGLE_LOGIN_ID), stored.value)
        wizard.leave()
        assertEquals(emptyList(), fixture.google.signedOut)
    }

    @Test
    fun everyProjectIsAnAccountOfTheSameLogin() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.FIREBASE)
        wizard.next()
        val projects = wizard.now.items
        assertTrue(projects.size > 1)
        wizard.next()
        wizard.next()
        val accounts = fixture.accounts.all()
        assertEquals(projects.map { listOf(it.id) }.toSet(), accounts.map { it.appsBundles }.toSet())
        accounts.forEach {
            val stored = assertIs<SecretRead.Found<FirebaseCredentials>>(fixture.accounts.credentials<FirebaseCredentials>(it.id))
            assertEquals(FAKE_GOOGLE_LOGIN_ID, stored.value.googleLoginId)
        }
    }

    @Test
    fun whatIsAlreadyHereCannotBeAddedAgain() = accountsTest { fixture ->
        val first = fixture.google(ProviderType.FIREBASE)
        first.next()
        first.toggleAll()
        val chosen = first.now.items.first()
        first.toggle(chosen)
        repeat(2) { first.next() }

        val second = fixture.google(ProviderType.FIREBASE, jordan.copy(isNew = false))
        second.googleSignIn(choosesAccount = false)
        assertTrue(second.google.state.value.revivesAccounts)
        assertEquals(
            listOf(chosen.id),
            second.now.items
                .filter { it.isAlreadyAdded }
                .map { it.id },
        )
        assertFalse(chosen.id in second.now.selected)

        fixture.google(ProviderType.GOOGLE_PLAY).run { repeat(3) { next() } }
        val play = fixture.google(ProviderType.GOOGLE_PLAY, jordan.copy(isNew = false))
        play.next()
        assertEquals(UiText.of(Res.string.this_google_account_is_already_added_as, FAKE_GOOGLE_EMAIL), play.now.problem?.text)
        assertEquals(AnalyticsErrorCategory.DUPLICATE, play.now.problem?.category)
    }

    @Test
    fun anOptionalPermissionLeftOutIsSaidOnceBeforeGoingOn() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY, jordan.copy(missingFeatures = listOf(releases)))
        assertFalse(wizard.now.isGoogleReady)
        wizard.next()
        assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
        assertNull(wizard.now.problem)
        assertTrue(wizard.now.isGoogleReady)
        assertEquals(listOf(releases), wizard.google.state.value.missingFeatures)
        // Without the page of Google this time.
        fixture.google.result = GoogleSignInResult.Cancelled
        wizard.next()
        assertEquals(WizardStep.ITEMS, wizard.now.step)
    }

    @Test
    fun aPermissionGivenLaterGoesOnAtOnce() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY, jordan.copy(missingFeatures = listOf(releases)))
        wizard.next()
        fixture.allow(jordan)
        wizard.grantGoogleAccess()
        assertEquals(WizardStep.ITEMS, wizard.now.step)
        assertEquals(emptyList(), wizard.google.state.value.missingFeatures)
    }

    @Test
    fun withoutTheListThereIsNoWayOn() = accountsTest { fixture ->
        val wizard = fixture.google(
            ProviderType.GOOGLE_PLAY,
            jordan.copy(missingFeatures = listOf(releases), isMissingRequiredAccess = true),
        )
        repeat(2) {
            wizard.next()
            assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
            assertEquals(AnalyticsErrorCategory.SCOPE_DENIED, wizard.now.problem?.category)
            assertFalse(wizard.now.isGoogleReady)
        }
        assertEquals(UiText.of(Res.string.google_didnt_grant_the_access, "Google Play"), wizard.now.problem?.text)
    }

    @Test
    fun whatGoogleRefusesIsSaid() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.FIREBASE)
        val text = UiText.of(Res.string.no_connection_to_google_check_your)
        fixture.google.result = GoogleSignInResult.Failed(text, AppError.Network())
        wizard.next()
        assertEquals(text to AnalyticsErrorCategory.NETWORK, wizard.now.problem?.text to wizard.now.problem?.category)
    }

    @Test
    fun anotherAccountIsAskedWhenThisOneSeesNothing() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.FIREBASE, GoogleLogin("casey", "casey.morgan@mail.example", isNew = true))
        wizard.next()
        assertEquals(UiText.of(Res.string.this_google_account_cant_see_any), wizard.now.problem?.text)
        fixture.allow(jordan)
        wizard.googleSignIn(choosesAccount = true)
        assertTrue(fixture.google.choosesAccount)
        assertEquals(WizardStep.ITEMS, wizard.now.step)
        repeat(2) { wizard.next() }
        // Casey signed in for nothing.
        wizard.leave()
        assertEquals(listOf("casey"), fixture.google.signedOut)
    }

    @Test
    fun nothingChosenIsAskedFor() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY)
        wizard.next()
        wizard.toggleAll()
        wizard.next()
        assertEquals(UiText.of(Res.string.select_at_least_one_app), wizard.now.problem?.text)
    }

    @Test
    fun aLoginThatWasMadeForNothingEnds() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY)
        wizard.next()
        wizard.leave()
        assertEquals(listOf(FAKE_GOOGLE_LOGIN_ID), fixture.google.signedOut)
    }

    @Test
    fun aLoginThatOtherAccountsUseStays() = accountsTest { fixture ->
        fixture.addProject("a", FAKE_GOOGLE_LOGIN_ID)
        // Its grant was gone, so for the sign-in it is new.
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY)
        wizard.next()
        wizard.leave()
        assertEquals(emptyList(), fixture.google.signedOut)
    }

    @Test
    fun anAccountThatNeedsItSignsInAgain() = accountsTest { fixture ->
        fixture.google.isConfigured = true
        fixture.allow(jordan.copy(isNew = false))
        val project = fixture.google(ProviderType.FIREBASE).run {
            next()
            now.items.first().id
        }
        fixture.addProject("a", FAKE_GOOGLE_LOGIN_ID, project)
        val wizard = fixture.wizard(ConnectAccountRoute.reconnect("a", ConnectSource.OTHER))
        wizard.next()
        assertEquals(FAKE_GOOGLE_LOGIN_ID, fixture.google.expectedLogin)
        assertEquals(WizardStep.DONE, wizard.now.step)
        assertEquals(1, fixture.accounts.all().size)
    }

    @Test
    fun anAccountWithoutItsLoginTakesOneThatReachesIt() = accountsTest { fixture ->
        // As after an import: the file has no login.
        fixture.google(ProviderType.FIREBASE, GoogleLogin("casey", "casey.morgan@mail.example", isNew = true))
        val account = fixture.addProject("a", "", "another-project")
        fixture.secrets.delete(SecretKeys.credentials("a"))
        val wizard = fixture.wizard(ConnectAccountRoute.reconnect("a", ConnectSource.OTHER))
        wizard.next()
        assertNull(fixture.google.expectedLogin)
        assertEquals(UiText.of(Res.string.this_google_account_cant_open_this), wizard.now.problem?.text)
        assertFalse(wizard.now.isGoogleReady)

        fixture.allow(jordan)
        fixture.accounts.update(account.copy(appsBundles = null))
        val again = fixture.wizard(ConnectAccountRoute.reconnect("a", ConnectSource.OTHER))
        again.next()
        assertEquals(WizardStep.DONE, again.now.step)
        val stored = assertIs<SecretRead.Found<FirebaseCredentials>>(fixture.accounts.credentials<FirebaseCredentials>("a"))
        assertEquals(FAKE_GOOGLE_LOGIN_ID, stored.value.googleLoginId)
    }

    @Test
    fun whoSignedInIsNeverInAnEvent() = accountsTest { fixture ->
        val wizard = fixture.google(ProviderType.GOOGLE_PLAY)
        repeat(3) { wizard.next() }
        assertEquals(WizardStep.DONE, wizard.now.step)
        val sent = fixture.analytics.events.joinToString()
        listOf(FAKE_GOOGLE_EMAIL, FAKE_GOOGLE_LOGIN_ID).forEach { assertFalse(it in sent, it) }
    }
}
