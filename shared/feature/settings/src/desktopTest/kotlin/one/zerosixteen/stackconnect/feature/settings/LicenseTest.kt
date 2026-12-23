package one.zerosixteen.stackconnect.feature.settings

import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asWeekday
import one.zerosixteen.stackconnect.feature.settings.license.APP_LICENSE
import one.zerosixteen.stackconnect.feature.settings.license.generated.openSourceLibraries
import one.zerosixteen.stackconnect.feature.settings.license.licenseUrl
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LicenseTest {
    @Test
    fun everyLibraryHasALicenseThatOpens() {
        assertTrue(openSourceLibraries.isNotEmpty())
        openSourceLibraries.keys.forEach { assertNotNull(licenseUrl(it), it) }
    }

    @Test
    fun theLicenseIsTheOneOfTheRepository() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
        assertEquals(File(root, "LICENSE").readText().trim(), APP_LICENSE.trim())
    }

    @Test
    fun datesAndSizesReadAsInTheLanguage() {
        val before = Locale.getDefault()
        try {
            val date = LocalDate.of(2026, 7, 14)
            val expected = mapOf("en-US" to "Tuesday, July 14", "pt-BR" to "Terça-feira, 14 de julho", "ja-JP" to "7月14日火曜日")
            val days = expected.keys.associateWith {
                Locale.setDefault(Locale.forLanguageTag(it))
                date.asWeekday()
            }
            assertEquals(expected, days)
            Locale.setDefault(Locale.US)
            assertEquals(listOf("610 B", "1.8 KB", "2 MB"), listOf(610L, 1_800L, 2_000_000L).map { it.asByteCount() })
        } finally {
            Locale.setDefault(before)
        }
    }
}
