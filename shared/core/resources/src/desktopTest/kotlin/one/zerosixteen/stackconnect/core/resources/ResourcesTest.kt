package one.zerosixteen.stackconnect.core.resources

import kotlinx.coroutines.test.runTest
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the generated files read as at run time, in the cases where the conversion could go wrong. */
class ResourcesTest {
    private val original = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(original)

    private fun inLanguage(tag: String, block: suspend () -> Unit) {
        Locale.setDefault(Locale.forLanguageTag(tag))
        runTest { block() }
    }

    @Test
    fun argumentsAndPercentSigns() = inLanguage("en-US") {
        assertEquals("80%", UiText.of(Res.string.text_f3e8, 80).resolve())
        assertEquals("a · b", UiText.of(Res.string.text_ce12, "a", "b").resolve())
    }

    @Test
    fun pluralsPickTheFormOfTheLanguage() {
        inLanguage("en-US") {
            assertEquals("1 build", UiText.of(Res.plurals.builds, 1).resolve())
            assertEquals("5 builds", UiText.of(Res.plurals.builds, 5).resolve())
        }
        inLanguage("ru-RU") {
            assertEquals(3, listOf(1, 3, 5).map { UiText.of(Res.plurals.projects, it).resolve().filterNot(Char::isDigit) }.toSet().size)
        }
    }

    @Test
    fun nestedPluralInAText() = inLanguage("en-US") {
        val total = UiText.of(Res.plurals.backup_import_result_summary_total, 12)

        assertEquals("10 of 12 items imported", UiText.of(Res.string.backup_import_result_summary, 10, total).resolve())
    }

    @Test
    fun regionsReachTheRightTranslation() {
        val cancel = mapOf(
            "pt-BR" to "Cancelar",
            "pt-AO" to "Cancelar",
            "es-AR" to "Cancelar",
            "de-AT" to "Abbrechen",
            "zh-HK" to "取消",
            "zh-TW" to "取消",
            "pl-PL" to "Cancel",
        )
        cancel.forEach { (tag, text) -> inLanguage(tag) { assertEquals(text, UiText.of(Res.string.cancel).resolve(), tag) } }
    }

    @Test
    fun onlyEnglishTitlesAreInSentenceCase() {
        inLanguage("en-US") { assertEquals("Add account", UiText.of(Res.string.add_account).resolve()) }
        inLanguage("es-MX") { assertEquals("Agregar cuenta", UiText.of(Res.string.add_account).resolve()) }
    }

    @Test
    fun androidWordingReplacesTheIosOne() {
        inLanguage("en-US") { assertEquals("Biometrics", UiText.of(Res.string.face_id).resolve()) }
        inLanguage("pt-BR") { assertEquals("Biometria", UiText.of(Res.string.face_id).resolve()) }
        inLanguage("de-DE") { assertEquals("Biometrie", UiText.of(Res.string.face_id).resolve()) }
    }

    @Test
    fun aLanguageTheAppDoesNotHaveShowsEnglish() = inLanguage("pl-PL") {
        assertEquals("Couldn’t do it", UiText.of(Res.string.code_actions_error_title).resolve())
    }

    @Test
    fun argumentsFollowTheOrderOfTheLanguage() {
        val text = UiText.of(Res.string.reducing_to_days_deletes_events_recorded, 30, 1200, "2026-01-01")

        inLanguage("ja-JP") {
            assertEquals(
                "30 日に短縮すると、2026-01-01 より前に記録された 1200 件のイベントが今すぐ削除されます。この操作は取り消せません。",
                text.resolve(),
            )
        }
    }
}
