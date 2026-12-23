package one.zerosixteen.stackconnect.feature.firebase

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionForm
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterForm
import one.zerosixteen.stackconnect.feature.firebase.config.ValueField
import one.zerosixteen.stackconnect.feature.firebase.messaging.CampaignForm
import one.zerosixteen.stackconnect.feature.firebase.messaging.DataField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What comes back in a form after Android ended the process. */
class FormTextsTest {
    private fun <F : Any> FormTexts<F>.move(from: F, to: F): F {
        write(to, checkNotNull(read(from)))
        return to
    }

    private fun text(value: String) = RemoteConfigValueInfo(RemoteConfigValueContent.Text(value))

    @Test
    fun aFormNobodyTouchedKeepsNothing() {
        assertNull(ParameterForm.texts.read(ParameterForm(null)))
        assertNull(ConditionForm.texts.read(ConditionForm(null)))
        assertNull(CampaignForm.texts.read(CampaignForm()))
    }

    @Test
    fun aParameterComesBackWithItsValues() {
        val values = mapOf("Beta" to text("b"), "Old" to text("o"))
        val original = RemoteConfigParameterInfo("alpha", null, text("1"), values, null, RemoteConfigValueType.Text)
        val typed = ParameterForm(original)
        typed.description.setTextAndPlaceCursorAtEnd("What it does")
        typed.type = RemoteConfigValueType.Number
        typed.default.text.setTextAndPlaceCursorAtEnd("2")
        typed.values.removeAll { it.condition == "Old" }
        typed.values.first().usesAppDefault = true
        typed.values += ValueField("New", null).also { it.text.setTextAndPlaceCursorAtEnd("n") }

        assertEquals(typed.build(), ParameterForm.texts.move(typed, ParameterForm(original)).build())
    }

    @Test
    fun aConditionComesBackAsRulesOrAsText() {
        val typed = ConditionForm(null)
        typed.name.setTextAndPlaceCursorAtEnd("Testers")
        typed.editManually(isOn = true)
        typed.manual.setTextAndPlaceCursorAtEnd("percent <= 10")
        val asText = ConditionForm.texts.move(typed, ConditionForm(null))
        assertTrue(asText.isManual)
        assertEquals(typed.build(), asText.build())

        typed.editManually(isOn = false)
        val asRules = ConditionForm.texts.move(typed, ConditionForm(null))
        assertFalse(asRules.isManual)
        assertEquals(typed.build(), asRules.build())
    }

    @Test
    fun aConditionTheAppCannotShowStaysText() {
        val original = RemoteConfigConditionInfo("Odd", "something(else) == 1", null, null)
        val typed = ConditionForm(original)
        typed.manual.setTextAndPlaceCursorAtEnd("something(else) == 2")
        val back = ConditionForm.texts.move(typed, ConditionForm(original))
        assertTrue(back.isManual)
        assertEquals("something(else) == 2", back.expression)
    }

    @Test
    fun aPushComesBackWithItsData() {
        val typed = CampaignForm()
        typed.title.setTextAndPlaceCursorAtEnd("Hello")
        typed.body.setTextAndPlaceCursorAtEnd("Two\nlines")
        typed.target = CampaignTarget.CONDITION
        typed.condition.setTextAndPlaceCursorAtEnd("'news' in topics")
        typed.data += DataField().also {
            it.key.setTextAndPlaceCursorAtEnd("screen")
            it.value.setTextAndPlaceCursorAtEnd("offers")
        }
        val back = CampaignForm.texts.move(typed, CampaignForm())
        assertEquals(typed.push, back.push)
        assertEquals(typed.audience(emptyList()), back.audience(emptyList()))
    }
}
