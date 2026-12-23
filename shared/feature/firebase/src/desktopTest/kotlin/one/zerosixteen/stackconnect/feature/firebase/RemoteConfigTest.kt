package one.zerosixteen.stackconnect.feature.firebase

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_condition_with_this_name_already
import one.zerosixteen.stackconnect.core.resources.a_parameter_with_this_name_already
import one.zerosixteen.stackconnect.core.resources.android_rc_condition_not_saved
import one.zerosixteen.stackconnect.core.resources.android_rc_warning_json
import one.zerosixteen.stackconnect.core.resources.android_rc_warning_number
import one.zerosixteen.stackconnect.core.resources.android_template_name_missing
import one.zerosixteen.stackconnect.core.resources.config_published
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionEditorViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionForm
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionListViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterItem
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterListViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.PublishIssue
import one.zerosixteen.stackconnect.feature.firebase.config.RemoteConfigEdit
import one.zerosixteen.stackconnect.feature.firebase.config.RemoteConfigRepository
import one.zerosixteen.stackconnect.feature.firebase.config.RuleForm
import one.zerosixteen.stackconnect.feature.firebase.config.StoredDraft
import one.zerosixteen.stackconnect.feature.firebase.config.matching
import one.zerosixteen.stackconnect.feature.firebase.config.withoutParameter
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemoteConfigTest {
    private fun Demo.list(project: String = TRAILHEAD) = keep(koin.get<ParameterListViewModel> { parametersOf(NORTHWIND, project) })

    private fun Demo.parameter(name: String?) = keep(koin.get<ParameterViewModel> { parametersOf(NORTHWIND, TRAILHEAD, name) })

    private fun Demo.conditions() = keep(koin.get<ConditionListViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    private fun Demo.editor(name: String?) = keep(koin.get<ConditionEditorViewModel> { parametersOf(NORTHWIND, TRAILHEAD, name) })

    private suspend fun ParameterListViewModel.loaded() = state.until { it.parameters != null && !it.load.isSyncing }

    private suspend fun Demo.google(): RemoteConfigRevision =
        koin
            .get<AccountConnections>()
            .firebase(NORTHWIND)
            .getOrThrow()
            .template(TRAILHEAD)
            .getOrThrow()

    private suspend fun Demo.edit(name: String, value: String) {
        val editor = parameter(name)
        val form = editor.state.until { it.form != null }.form
        form?.default?.text?.setTextAndPlaceCursorAtEnd(value)
        editor.save()
    }

    private fun RemoteConfigTemplateInfo.valueOf(name: String) =
        (parameters.first { it.name == name }.defaultValue?.content as? RemoteConfigValueContent.Text)?.value

    /** @param isMade the change reaches Google and only its answer gets lost. */
    private class LostAnswers(private val real: FirebaseConnection, private val isMade: Boolean) : FirebaseConnection by real {
        var calls = 0

        override suspend fun publish(projectId: String, template: RemoteConfigTemplateInfo, etag: String?): Outcome<RemoteConfigRevision> {
            calls++
            if (isMade) real.publish(projectId, template, etag)
            return lost()
        }

        override suspend fun addCondition(projectId: String, condition: RemoteConfigConditionInfo): Outcome<RemoteConfigRevision> {
            calls++
            if (isMade) real.addCondition(projectId, condition)
            return lost()
        }
    }

    private class WithoutEtag(private val real: FirebaseConnection) : FirebaseConnection by real {
        override suspend fun template(projectId: String) = real.template(projectId).map { it.copy(etag = null) }
    }

    @Test
    fun aParameterIsFoundByItsValueToo() {
        fun item(name: String, value: String, description: String? = null) =
            ParameterItem(name, null, UiText.Plain(value), 0, description, isEdited = false)
        val items = listOf(item("map_style", "Topographic"), item("limit", "12", "How many maps"), item("theme", "auto"))
        assertEquals(listOf("map_style"), items.matching(" topo ").map { it.name })
        assertEquals(listOf("map_style", "limit"), items.matching("map").map { it.name })
    }

    @Test
    fun theTemplateShowsWithWhoPublishedIt() = demoTest {
        val state = list().loaded()
        assertEquals(9, state.parameters?.size)
        assertEquals(4, state.conditionCount)
        assertEquals(0, state.pendingCount)
        assertEquals("47", state.lastPublished?.number)
        assertEquals("mateus.rocha@northwind.example", state.lastPublished?.author)
    }

    @Test
    fun anEditWaitsUntilItIsPublishedOnce() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        val edited = list.state.until { it.pendingCount == 1 }
        assertEquals(
            listOf("welcome_message"),
            edited.parameters
                .orEmpty()
                .filter { it.isEdited }
                .map { it.name },
        )
        assertEquals("Find your next trail", google().template.valueOf("welcome_message"))
        list.publish()
        list.publish()
        list.state.until { it.pendingCount == 0 }
        assertEquals(UiText.of(Res.string.config_published), list.notices.first().text)
        assertEquals("Hello", google().template.valueOf("welcome_message"))
        assertEquals("48", google().template.version?.number)
        assertEquals(1, tracker.count(AnalyticsAction.PUBLISH_REMOTE_CONFIG))
    }

    @Test
    fun anEditPutBackIsNoChange() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        list.state.until { it.pendingCount == 1 }
        edit("welcome_message", "Find your next trail")
        list.state.until { it.pendingCount == 0 }
    }

    @Test
    fun aConflictKeepsTheEditsOnTopOfTheLatestVersion() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        val other = google()
        val theirs = other.template.parameters.map { if (it.name == "paywall_variant") it.copy(description = "Theirs") else it }
        koin
            .get<AccountConnections>()
            .firebase(NORTHWIND)
            .getOrThrow()
            .publish(TRAILHEAD, other.template.copy(parameters = theirs), other.etag)
            .getOrThrow()
        list.publish()
        assertEquals(PublishIssue.CHANGED, list.state.until { it.issue != null }.issue)
        assertEquals(1, list.state.value.pendingCount)
        list.loadLatest()
        val state = list.state.until { it.issue == null && it.lastPublished?.number == "48" && !it.load.isSyncing }
        assertEquals(1, state.pendingCount)
        list.publish()
        list.state.until { it.pendingCount == 0 }
        val published = google().template
        assertEquals("Hello", published.valueOf("welcome_message"))
        assertEquals("Theirs", published.parameters.first { it.name == "paywall_variant" }.description)
    }

    @Test
    fun aPublishWhoseAnswerGotLostIsFoundMade() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        answer { LostAnswers(it, isMade = true) }
        list.publish()
        list.state.until { it.pendingCount == 0 }
        assertNull(list.state.value.issue)
    }

    @Test
    fun anUncertainPublishIsNotSentAgainBeforeReading() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        var google: LostAnswers? = null
        answer { real -> google ?: LostAnswers(real, isMade = false).also { google = it } }
        list.publish()
        assertEquals(PublishIssue.UNKNOWN, list.state.until { it.issue != null }.issue)
        list.publish()
        assertEquals(1, google?.calls)
        assertEquals(1, list.state.value.pendingCount)
        assertNull(list.problem.value)
    }

    @Test
    fun nothingIsPublishedWithoutTheMarkOfTheVersion() = demoTest {
        answer(::WithoutEtag)
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        list.publish()
        assertEquals(PublishIssue.UNVERIFIED, list.state.until { it.issue != null }.issue)
        assertEquals(0, tracker.count(AnalyticsAction.PUBLISH_REMOTE_CONFIG))
    }

    @Test
    fun theDraftSurvivesTheApp() = demoTest {
        val first = RemoteConfigRepository(koin.get(), koin.get(), CoroutineScope(Dispatchers.Unconfined))
        first.open(NORTHWIND, TRAILHEAD).getOrThrow()
        first.edit(NORTHWIND, TRAILHEAD) { it.withoutParameter("welcome_message").deleteCondition("Brazil") }
        val before = first.observe(NORTHWIND, TRAILHEAD).value
        val cache = koin.get<CacheStore>()
        val second = RemoteConfigRepository(koin.get(), cache, CoroutineScope(Dispatchers.Unconfined))
        cache.observe(RemoteConfigRepository.draftCache, RemoteConfigRepository.draftId(NORTHWIND, TRAILHEAD)).until { it != null }
        answer { throw AppError.Offline() }
        second.open(NORTHWIND, TRAILHEAD).getOrThrow()
        val after = second.observe(NORTHWIND, TRAILHEAD).value
        assertEquals(before?.draft, after?.draft)
        assertEquals(before?.pending, after?.pending)
        assertEquals(before?.published?.etag, after?.published?.etag)
    }

    @Test
    fun whatTheAppDoesNotEditIsStoredAsItIs() = demoTest {
        val template = koin.get<AccountConnections>().firebase(NORTHWIND).getOrThrow().run {
            val versions = versions(TRAILHEAD).getOrThrow().versions
            snapshot(TRAILHEAD, versions.first { it.number == "45" }).getOrThrow().template
        }
        val edit = RemoteConfigEdit(RemoteConfigRevision(template.copy(version = null, extraJson = """{"future":1}"""), "etag"))
        val stored = StackJson.encodeToString(StoredDraft.serializer(), StoredDraft(edit))
        assertEquals(edit, StackJson.decodeFromString(StoredDraft.serializer(), stored).toEdit())
    }

    @Test
    fun aDeletedParameterComesBackWithUndo() = demoTest {
        val list = list()
        list.loaded()
        list.delete("welcome_message")
        list.state.until { it.pendingCount == 1 }
        list.notices.first().onAction()
        val state = list.state.until { it.pendingCount == 0 }
        assertTrue(state.parameters.orEmpty().any { it.name == "welcome_message" })
    }

    @Test
    fun discardingGoesBackToWhatIsPublished() = demoTest {
        val list = list()
        list.loaded()
        list.delete("welcome_message")
        list.state.until { it.pendingCount == 1 }
        list.discard()
        list.state.until { it.pendingCount == 0 && it.parameters?.size == 9 }
    }

    @Test
    fun aNewParameterNeedsANameNobodyHas() = demoTest {
        val list = list()
        list.loaded()
        val new = parameter(null)
        val form = checkNotNull(new.state.until { it.form != null }.form)
        new.save()
        assertEquals(UiText.of(Res.string.android_template_name_missing), form.nameError)
        form.name.setTextAndPlaceCursorAtEnd("welcome_message")
        new.save()
        assertEquals(UiText.of(Res.string.a_parameter_with_this_name_already), form.nameError)
        form.name.setTextAndPlaceCursorAtEnd(" night_mode ")
        form.type = RemoteConfigValueType.Boolean
        new.save()
        assertTrue(new.state.until { it.isDone }.isDone)
        val added = list.state
            .until { it.pendingCount == 1 }
            .parameters
            .orEmpty()
            .first { it.name == "night_mode" }
        assertEquals(RemoteConfigValueType.Boolean, added.type)
    }

    @Test
    fun aRenamedParameterIsOneChange() = demoTest {
        val list = list()
        list.loaded()
        val editor = parameter("welcome_message")
        editor.state
            .until { it.form != null }
            .form
            ?.name
            ?.setTextAndPlaceCursorAtEnd("greeting")
        editor.save()
        assertEquals(1, list.state.until { it.pendingCount > 0 }.pendingCount)
        editor.stay()
        assertEquals(
            "greeting",
            editor.state
                .until { !it.isDone }
                .form
                ?.trimmedName,
        )
    }

    @Test
    fun wrongNumbersAndJsonAreOnlyWarnings() = demoTest {
        val editor = parameter("gps_interval_seconds")
        val form = checkNotNull(editor.state.until { it.form != null }.form)
        assertNull(form.default.warning(form.type))
        form.default.text.setTextAndPlaceCursorAtEnd("five")
        assertEquals(UiText.of(Res.string.android_rc_warning_number), form.default.warning(form.type))
        form.type = RemoteConfigValueType.Json
        assertEquals(UiText.of(Res.string.android_rc_warning_json), form.default.warning(form.type))
        editor.save()
        assertTrue(editor.state.until { it.isDone }.isDone)
    }

    @Test
    fun conditionsMoveCopyAndComeBack() = demoTest {
        val list = list()
        list.loaded()
        val conditions = conditions()
        val names = conditions.state
            .until { it.conditions != null }
            .conditions
            .orEmpty()
            .map { it.name }
        conditions.move(names[0], names[1])
        assertEquals(1, list.state.until { it.pendingCount > 0 }.pendingCount)
        conditions.move(names[0], names[1])
        list.state.until { it.pendingCount == 0 }
        conditions.duplicate("Brazil")
        conditions.duplicate("Brazil")
        val copied = conditions.state
            .until { it.conditions?.size == names.size + 2 }
            .conditions
            .orEmpty()
            .map { it.name }
        assertTrue("Brazil_copy" in copied && "Brazil_copy2" in copied)
        list.discard()
        list.state.until { it.pendingCount == 0 }
        conditions.delete("Beta testers")
        // The condition and the parameters that lost a value.
        assertTrue(list.state.until { it.pendingCount > 0 }.pendingCount > 0)
        conditions.notices.first().onAction()
        list.state.until { it.pendingCount == 0 }
    }

    @Test
    fun aNewConditionIsPublishedWithoutTheDraft() = demoTest {
        val list = list()
        list.loaded()
        edit("welcome_message", "Hello")
        val editor = editor(null)
        val form = checkNotNull(editor.state.until { it.form != null }.form)
        editor.save()
        assertEquals(UiText.of(Res.string.android_template_name_missing), form.nameError)
        assertTrue(form.hasExpressionError)
        form.name.setTextAndPlaceCursorAtEnd("Tablets")
        form.rules.first().pick(RemoteConfigRuleType.APP_VERSION)
        form.rules.first().picked = form.rules
            .first()
            .picked
            .copy(values = listOf("4.2"))
        editor.save()
        editor.save()
        editor.state.until { it.isDone }
        val published = google().template
        assertEquals("Tablets", published.conditions.last().name)
        assertEquals("app.version.contains(['4.2'])", published.conditions.last().expression)
        assertEquals("Find your next trail", published.valueOf("welcome_message"))
        assertEquals(1, list.state.until { it.conditionCount == 5 }.pendingCount)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_REMOTE_CONFIG_CONDITION))
    }

    @Test
    fun aRenamedConditionKeepsItsValues() = demoTest {
        val editor = editor("Brazil")
        val form = checkNotNull(editor.state.until { it.form != null }.form)
        form.name.setTextAndPlaceCursorAtEnd("Brasil")
        editor.save()
        editor.state.until { it.isDone }
        val published = google().template
        assertTrue("Brasil" in published.parameters.first { it.name == "welcome_message" }.conditionalValues)
        assertEquals(0, list().loaded().pendingCount)
    }

    @Test
    fun aTakenConditionNameIsSaid() = demoTest {
        val editor = editor(null)
        val form = checkNotNull(editor.state.until { it.form != null }.form)
        form.name.setTextAndPlaceCursorAtEnd("Brazil")
        form.editManually(isOn = true)
        form.manual.setTextAndPlaceCursorAtEnd("true")
        editor.save()
        assertEquals(UiText.of(Res.string.a_condition_with_this_name_already), form.nameError)
    }

    @Test
    fun anUncertainConditionIsCheckedBeforeItIsSentAgain() = demoTest {
        var google: LostAnswers? = null
        answer { real -> google ?: LostAnswers(real, isMade = false).also { google = it } }
        val editor = editor(null)
        val form = checkNotNull(editor.state.until { it.form != null }.form)
        form.name.setTextAndPlaceCursorAtEnd("Tablets")
        form.editManually(isOn = true)
        form.manual.setTextAndPlaceCursorAtEnd("device.os == 'android'")
        editor.save()
        editor.state.until { it.isUnknown }
        editor.closeUnknown()
        editor.save()
        editor.state.until { it.isUnknown }
        assertEquals(1, google?.calls)
        editor.checkAgain()
        assertEquals(UiText.of(Res.string.android_rc_condition_not_saved), editor.notices.first().text)
        answer { it }
        editor.save()
        editor.state.until { it.isDone }
    }

    @Test
    fun anExpressionTheRulesCannotSayOpensAsText() {
        val form = ConditionForm(RemoteConfigConditionInfo("Phones", "device.os == 'ios' || true", RemoteConfigTagColor.Teal, null))
        assertTrue(form.isManual && form.isUnsupported)
        assertFalse(form.hasChanges)
        form.editManually(isOn = false)
        assertFalse(form.isManual)
        assertEquals(1, form.rules.size)
        assertNull(form.expression)
    }

    @Test
    fun aRuleIsOnlyCompleteWithARealPercentage() {
        val rule = RuleForm()
        rule.pick(RemoteConfigRuleType.RANDOM_PERCENTILE)
        assertEquals("percent <= 10", rule.rule.expression)
        rule.percent.setTextAndPlaceCursorAtEnd("2,5")
        assertEquals("percent <= 2.5", rule.rule.expression)
        rule.percent.setTextAndPlaceCursorAtEnd("many")
        assertNull(rule.rule.expression)
    }
}
