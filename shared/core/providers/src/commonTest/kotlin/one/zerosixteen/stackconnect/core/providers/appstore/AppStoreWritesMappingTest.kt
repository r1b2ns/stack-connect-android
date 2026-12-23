package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AppInfoLocalizationInfo
import io.github.r1b2ns.stackcore.AppInfoLocalizationPrivacyUpdate
import io.github.r1b2ns.stackcore.AppMetadata
import io.github.r1b2ns.stackcore.AppReviewDetailInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationUpdate
import io.github.r1b2ns.stackcore.AppStoreVersionInfo
import io.github.r1b2ns.stackcore.AppStoreVersions
import io.github.r1b2ns.stackcore.AttributeChange
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.ScriptedConnector
import one.zerosixteen.stackconnect.core.providers.ScriptedProvider
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

/** What the changes of a version and of its texts look like for the core. */
class AppStoreWritesMappingTest {
    private val updates = mutableListOf<Any>()
    private var refusal: StackException? = null

    private val versions = object : AppStoreVersions(NoHandle) {
        override fun close() = Unit

        override suspend fun fetchVersions(appId: String, limit: UInt) = listOf("2026-02-01T07:00:00-08:00", "not a date", null).map {
            AppStoreVersionInfo("v", appId, "IOS", null, null, "1.0", null, "SCHEDULED", null, earliestReleaseDate = it)
        }

        override suspend fun changeLocalization(id: String, update: AppStoreLocalizationUpdate) {
            updates += update
        }

        override suspend fun createAppReviewDetail(
            versionId: String,
            contactFirstName: String?,
            contactLastName: String?,
            contactEmail: String?,
            contactPhone: String?,
            notes: String?,
            demoAccountName: String?,
            demoAccountPassword: String?,
            isDemoAccountRequired: Boolean?,
        ): AppReviewDetailInfo {
            refusal?.let { throw it }
            return AppReviewDetailInfo(
                "detail of $versionId",
                contactFirstName,
                contactLastName,
                contactEmail,
                contactPhone,
                notes = notes,
                demoAccountName = demoAccountName,
                demoAccountPassword = demoAccountPassword,
                isDemoAccountRequired = isDemoAccountRequired,
            )
        }
    }

    private val metadata = object : AppMetadata(NoHandle) {
        override fun close() = Unit

        override suspend fun changeAppInfoLocalizationPrivacy(
            id: String,
            update: AppInfoLocalizationPrivacyUpdate,
        ): AppInfoLocalizationInfo {
            updates += update
            return AppInfoLocalizationInfo(id, "en-US", "Skylight", null, null, "https://example.com/choices", null)
        }
    }

    private val noGoogle = object : GoogleAccessTokens {
        override suspend fun accessToken(loginId: String): String = error("Not used")

        override suspend fun invalidate(loginId: String) = Unit
    }

    private fun TestScope.connection(): AppStoreConnection {
        val provider = ScriptedProvider().also {
            it.versions = versions
            it.metadata = metadata
        }
        val dependencies = CoreConnectionDependencies(
            ScriptedConnector(provider),
            FakeConnectivity(),
            AppleSessionStore(FakeSecretStore()),
            AppleSessionStatus(FakePreferenceStore()),
            noGoogle,
            StandardTestDispatcher(testScheduler),
        )
        return CoreConnectionFactory(dependencies).appStore(AppleCredentials("issuer", "KEY1234567", "PEM"))
    }

    @Test
    fun theDateOfAScheduledReleaseIsReadWithItsOffset() = runTest {
        val dates = connection().versions("app", 10).getOrThrow().map { it.earliestReleaseDate }
        assertEquals(listOf(Instant.parse("2026-02-01T15:00:00Z"), null, null), dates)
    }

    @Test
    fun anEmptyAddressIsClearedAndAnEmptyTextIsSent() = runTest {
        val change = AppStoreLocalizationModel("en", keywords = "", supportUrl = " ", marketingUrl = "https://example.com")
        connection().updateLocalization(change).getOrThrow()
        val expected = AppStoreLocalizationUpdate(
            keywords = AttributeChange.Set(""),
            supportUrl = AttributeChange.Clear,
            marketingUrl = AttributeChange.Set("https://example.com"),
        )
        assertEquals(listOf<Any>(expected), updates)
    }

    @Test
    fun onlyTheChangedPrivacyValuesAreSentInOneRequest() = runTest {
        val saved = connection().updatePrivacy("en", policyUrl = "", choicesUrl = null, policyText = "We keep nothing.").getOrThrow()
        val expected = AppInfoLocalizationPrivacyUpdate(
            privacyPolicyUrl = AttributeChange.Clear,
            privacyPolicyText = AttributeChange.Set("We keep nothing."),
        )
        assertEquals(listOf<Any>(expected), updates)
        assertEquals(null to "https://example.com/choices", saved.privacyPolicyUrl to saved.privacyChoicesUrl)
    }

    @Test
    fun newReviewDetailsOnlyHaveWhatWasFilledIn() = runTest {
        val contact = ReviewContactModel("", "Dana", "", "dana@example.com", phone = " ", isDemoAccountRequired = false, notes = "")
        val saved = connection().createReviewContact("v1", contact).getOrThrow()
        assertEquals(ReviewContactModel("detail of v1", "Dana", email = "dana@example.com", isDemoAccountRequired = false), saved)
        assertNull(saved.demoAccountPassword)

        refusal = StackException.Http(409u, "A review detail exists")
        assertEquals(409, assertIs<AppError.Server>(connection().createReviewContact("v1", contact).errorOrNull()).status)
    }
}
