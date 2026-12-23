package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestions
import one.zerosixteen.stackconnect.core.sync.data.SuggestionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ProjectSuggestionsTest {
    private fun account(provider: ProviderType) = AccountModel(provider.raw, provider.raw, provider, Instant.fromEpochSeconds(0))

    private fun appStore(name: String, bundleId: String) =
        ProjectCandidate(StackProjectItem.AppStoreApp("apple", bundleId), account(ProviderType.APPLE), name, bundleId)

    private fun play(name: String, packageName: String) =
        ProjectCandidate(StackProjectItem.GooglePlayApp("play", packageName), account(ProviderType.GOOGLE_PLAY), name, packageName)

    private fun firebase(name: String, projectId: String) =
        ProjectCandidate(StackProjectItem.FirebaseProject("firebase", projectId), account(ProviderType.FIREBASE), name, projectId)

    private fun repository(path: String) = ProjectCandidate(
        StackProjectItem.Repository("github", CodeHostKind.GITHUB, path),
        account(ProviderType.GITHUB),
        path.substringAfterLast('/'),
        path,
    )

    @Test
    fun oneProductIsFoundByItsIdentifierAndByItsName() {
        val project = firebase("Backend", "contoso-1234")
        val found = ProjectSuggestions.find(
            listOf(
                repository("contoso/checkout-ios"),
                project,
                play("Checkout for Android", "com.contoso.checkout"),
                appStore("Checkout", "com.contoso.checkout"),
                repository("contoso/unrelated"),
            ),
            registeredApps = mapOf(project.item to listOf("com.contoso.checkout")),
        )
        val suggestion = found.single()
        assertEquals("Checkout", suggestion.name)
        val reasons = listOf(
            SuggestionReason.SAME_BUNDLE_ID,
            SuggestionReason.SAME_PACKAGE,
            SuggestionReason.REGISTERED_APP,
            SuggestionReason.SIMILAR_NAME,
        )
        assertEquals(reasons, suggestion.items.map { it.reason })
    }

    @Test
    fun aStagingVersionIsFoundAndLeftUnchecked() {
        val found = ProjectSuggestions.find(
            listOf(appStore("Checkout Beta", "com.contoso.checkout.hml"), appStore("Checkout", "com.contoso.checkout")),
        )
        val items = found.single().items
        assertEquals("Checkout", found.single().name)
        assertEquals(listOf("Checkout" to true, "Checkout Beta" to false), items.map { it.candidate.title to it.isPreselected })
    }

    @Test
    fun aGroupOfVariantsIsTheProductItself() {
        val found = ProjectSuggestions.find(listOf(repository("a/checkout-staging"), repository("b/checkout-dev")))
        assertTrue(found.single().items.all { it.isPreselected })
    }

    @Test
    fun whatIsInAProjectOrAloneIsNotSuggested() {
        val app = appStore("Checkout", "com.contoso.checkout")
        val code = repository("contoso/checkout")
        assertEquals(1, ProjectSuggestions.find(listOf(app, code)).size)
        assertEquals(emptyList(), ProjectSuggestions.find(listOf(app, code), used = setOf(code.item)))
    }

    @Test
    fun theKeysIgnoreAccentsPlatformsAndShortNames() {
        assertEquals(
            ProjectSuggestions.Key("com.acme.cafe", isVariant = true),
            ProjectSuggestions.identifierBase("com.acme.Café.ios.staging"),
        )
        assertEquals(ProjectSuggestions.Key("checkout", isVariant = false), ProjectSuggestions.nameKey("Checkout iOS"))
        assertNull(ProjectSuggestions.nameKey("My iOS app"))
    }
}
