package one.zerosixteen.stackconnect.feature.settings

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asWeekday
import one.zerosixteen.stackconnect.feature.settings.license.APP_LICENSE
import one.zerosixteen.stackconnect.feature.settings.license.LibraryLicenses
import one.zerosixteen.stackconnect.feature.settings.license.LicenseLinks
import one.zerosixteen.stackconnect.feature.settings.license.generated.openSourceLibraries
import one.zerosixteen.stackconnect.feature.settings.license.paragraphsOf
import one.zerosixteen.stackconnect.feature.settings.license.termsUrl
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LicenseTest {
    private val licenses = openSourceLibraries.flatMap { (license, names) -> names.map { it to license } }.toMap()

    @Test
    fun everyLibraryHasATextOrALink() = runTest {
        assertTrue(licenses.isNotEmpty())
        val index = LibraryLicenses.index()
        assertEquals(emptySet(), index.keys - licenses.keys)
        val files = index.values
            .flatMap { it.texts }
            .distinctBy { it.file }
            .associate { it.file to LibraryLicenses.text(it) }
        assertEquals(emptySet(), files.filterValues { it.isBlank() }.keys)
        licenses.forEach { (name, license) ->
            val hasOwnText = index[name]?.texts.orEmpty().any { it.parts.isEmpty() || name in it.parts }
            assertTrue(hasOwnText || termsUrl(license) != null, name)
        }
    }

    /** These licenses ask for the copyright notice in every copy. */
    @Test
    fun theCopyrightNoticesAreInTheApp() = runTest {
        val index = LibraryLicenses.index()
        val withNotice = Regex("MIT|BSD|ISC|zlib")
        val without = licenses.filterValues { withNotice.containsMatchIn(it) }.keys.filter { name ->
            val own = index.getValue(name).texts.filter { it.parts.isEmpty() || name in it.parts }
            own.none { copyrightLine.containsMatchIn(LibraryLicenses.text(it)) }
        }
        // Their authors wrote no copyright line, in the crate or in the repository: tools/licenses/upstream.py.
        assertEquals(setOf("cargo_metadata", "winnow", "zmij"), without.toSet())
    }

    @Test
    fun aPageHasTheTextsOfItsLibrary() = runTest {
        val tokio = LibraryLicenses.page("tokio", licenses.getValue("tokio"))
        assertContains(tokio.texts.single().paragraphs, "Copyright (c) Tokio Contributors")
        assertEquals(LicenseLinks(), tokio.links)
        val jna = LibraryLicenses.page("net.java.dev.jna:jna", "Apache License 2.0")
        assertContains(jna.texts.map { it.title }, "libffi")
        val uniffi = LibraryLicenses.page("uniffi", "Mozilla Public License 2.0")
        assertEquals("https://github.com/mozilla/uniffi-rs", uniffi.links.source)
        val billing = LibraryLicenses.page("com.android.billingclient:billing", "Android Software Development Kit License")
        assertNotNull(billing.links.terms)
        assertTrue(billing.texts.isNotEmpty())
    }

    @Test
    fun linesJoinButListsStay() {
        val text = "Copyright (c) 2020 A\nCopyright 2021 B\n\nThe above\ncopyright notice counts:\n  * one\n    line\n  * two\n"
        val expected = listOf("Copyright (c) 2020 A\nCopyright 2021 B", "The above copyright notice counts:\n* one line\n* two")
        assertEquals(expected, paragraphsOf(text))
        assertEquals(listOf("One text.", "Another."), paragraphsOf("// One\n// text.\n//\n// Another.\n"))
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

    private companion object {
        /** A line that names a year or the holders, not the "copyright notice" of the conditions. */
        val copyrightLine = Regex(
            """^\W*copyright (\(c\)|©|\d{4}|.*(authors|contributors|developers))|(\(c\)|©) *\d{4}""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
        )
    }
}
