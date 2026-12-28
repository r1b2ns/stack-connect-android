package one.zerosixteen.stackconnect.feature.appstore

import androidx.datastore.preferences.core.edit
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.appstore.info.AccessibilityFeature
import one.zerosixteen.stackconnect.feature.appstore.info.AccessibilityViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AccessibilityTest {
    private fun Demo.accessibility() = keep(koin.get<AccessibilityViewModel> { parametersOf(STUDIO, TRAILHEAD) })

    @Test
    fun aDeviceIsAddedChangedPublishedAndDeleted() = demoTest {
        val model = accessibility()
        val before = model.state.until { !it.isLoading && it.canAdd }
        val family = before.missing.first()
        var added = 0
        model.add(family) { added++ }
        model.add(family) { added++ }
        val form = assertNotNull(model.form.until { it != null })
        assertEquals(family.name, form.saved.deviceFamily)
        assertTrue(AccessibilityFeature.entries.none { it.isOn(form.declaration) })
        model.isWriting.until { !it }
        assertEquals(1, added)

        AccessibilityFeature.entries.forEach { form.declaration = it.set(form.declaration, true) }
        assertTrue(AccessibilityFeature.entries.all { it.isOn(form.declaration) }, "Each feature has its own field")
        model.save()
        val saved = model.state.until { state -> state.declarations.any { it.id == form.saved.id && it.supportsVoiceover } }
        model.isWriting.until { !it }
        assertFalse(family in saved.missing)

        model.edit(saved.declarations.first { it.id == form.saved.id })
        model.publish()
        val published = model.state.until { state -> state.declarations.any { it.id == form.saved.id && it.state == "PUBLISHED" } }
        model.isWriting.until { !it }
        model.delete(published.declarations.first { it.id == form.saved.id })
        model.state.until { family in it.missing }
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_ACCESSIBILITY))
        assertEquals(1, tracker.count(AnalyticsAction.PUBLISH_ACCESSIBILITY))
    }

    @Test
    fun aSecondTapBeforeTheScreenChangesAddsNothing() = demoTest {
        val model = accessibility()
        val family = model.state
            .until { !it.isLoading && it.canAdd }
            .missing
            .first()
        var added = 0
        model.add(family) { added++ }
        val form = model.form.until { it != null }
        model.isWriting.until { !it }
        // The answer is here, and the list still shows the same button.
        model.add(family) { added++ }
        model.isWriting.until { !it }
        assertEquals(1, added)
        assertSame(form, model.form.value)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_ACCESSIBILITY))
    }

    @Test
    fun aRoleThatOnlyLooksChangesNothing() = demoTest {
        setRules { it.copy(apps = listOf(AccountPermission.VIEW)) }
        val state = accessibility().state.until { !it.isLoading }
        assertFalse(state.canAdd || state.canEdit || state.canDelete)
    }
}
