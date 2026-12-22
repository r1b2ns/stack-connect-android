package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class ModelSerializationTest {
    private val items = ListSerializer(StackProjectItem.serializer())

    @Test
    fun projectItemsUseTheFlatShapeOfIos() {
        val json = StackJson.encodeToString(items, listOf(StackProjectItem.Repository("a1", CodeHostKind.AZURE_DEV_OPS, "org/app/repo")))

        assertEquals("""[{"type":"repository","accountId":"a1","host":"azureDevOps","path":"org/app/repo"}]""", json)
    }

    @Test
    fun knownProjectItemsRoundTrip() {
        val all = listOf(
            StackProjectItem.AppStoreApp("a1", "42"),
            StackProjectItem.GooglePlayApp("a2", "com.example.app"),
            StackProjectItem.FirebaseProject("a3", "demo-1"),
            StackProjectItem.Repository("a4", CodeHostKind.GITLAB, "group/app"),
        )

        assertEquals(all, StackJson.decodeFromString(items, StackJson.encodeToString(items, all)))
    }

    @Test
    fun unknownProjectItemIsWrittenBackUnchanged() {
        val source = """[{"type":"board","accountId":"a1","nested":{"n":1}}]"""

        val decoded = StackJson.decodeFromString(items, source)

        assertEquals("a1", assertIs<StackProjectItem.Unknown>(decoded.single()).accountId)
        assertEquals(source, StackJson.encodeToString(items, decoded))
    }

    @Test
    fun repositoryOfAnUnknownHostIsKeptRaw() {
        val source = """[{"type":"repository","accountId":"a1","host":"newHost","path":"x/y"}]"""

        val decoded = StackJson.decodeFromString(items, source)

        assertIs<StackProjectItem.Unknown>(decoded.single())
        assertEquals(source, StackJson.encodeToString(items, decoded))
    }

    @Test
    fun unknownEnumValuesFallBackEvenInsideLists() {
        val rules = StackJson.decodeFromString(AccountRules.serializer(), """{"apps":["view","fly"]}""")

        assertEquals(listOf(AccountPermission.VIEW, AccountPermission.UNKNOWN), rules.apps)
        assertEquals(CodePipelineState.QUEUED, CodePipelineState.fromRaw("exploded"))
    }

    @Test
    fun unknownReleaseStateKeepsItsRawValue() {
        val state = GooglePlayReleaseLifecycleState.fromRaw("RELEASE_LIFECYCLE_STATE_ON_HOLD")

        assertEquals(GooglePlayReleaseLifecycleState.Unknown("RELEASE_LIFECYCLE_STATE_ON_HOLD"), state)
        assertEquals(
            GooglePlayReleaseLifecycleState.InReview,
            GooglePlayReleaseLifecycleState.fromRaw("RELEASE_LIFECYCLE_STATE_IN_REVIEW"),
        )
    }

    @Test
    fun missingAndExtraFieldsAreAccepted() {
        val json = """{"id":"a","name":"Northwind","providerType":"apple","createdAt":"2026-01-02T03:04:05Z","future":true}"""

        val account = StackJson.decodeFromString(AccountModel.serializer(), json)

        assertEquals(AccountAuthMethod.KEY_FILE, account.authMethod)
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), account.createdAt)
    }

    @Test
    fun rawValuesAreUniquePerEnum() {
        val enums: List<List<RawValued>> = listOf(
            ProviderType.entries,
            AppStoreState.entries,
            AppPlatform.entries,
            CodeHostKind.entries,
            NowWidgetKind.entries,
            AccountRole.entries,
            AccountAuthMethod.entries,
            RevenueEventKind.entries,
            CodePipelineJobDisplayState.entries,
        )

        enums.forEach { values -> assertEquals(values.size, values.map { it.raw }.toSet().size) }
    }

    @Test
    fun nowWidgetTargetHasATypeDiscriminator() {
        val json = StackJson.encodeToString(NowWidgetTarget.serializer(), NowWidgetTarget.Project("p1"))

        assertEquals(
            "project",
            StackJson
                .parseToJsonElement(json)
                .jsonObject
                .getValue("type")
                .jsonPrimitive.content,
        )
    }
}
