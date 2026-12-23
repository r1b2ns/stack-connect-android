package one.zerosixteen.stackconnect.feature.settings.license

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.feature.settings.resources.Res

/** The license files of one library. tools/licenses/generate.py writes them. */
@Serializable
internal data class LibraryLicense(val texts: List<LicenseFile> = emptyList(), val source: String? = null)

/** @param parts whose text it is, when it is not only the one of the library itself. */
@Serializable
internal data class LicenseFile(val file: String, val parts: List<String> = emptyList())

internal data class LicensePage(val texts: List<LicenseText>, val links: LicenseLinks)

/** Reads the license files that travel in the app. */
internal object LibraryLicenses {
    suspend fun index(): Map<String, LibraryLicense> = Json.decodeFromString(read("index.json"))

    suspend fun text(file: LicenseFile): String = read("${file.file}.txt")

    suspend fun page(name: String, license: String): LicensePage {
        val library = index()[name] ?: LibraryLicense()
        val texts = library.texts.map { file ->
            LicenseText(file.parts.joinToString().ifEmpty { null }, paragraphsOf(text(file)))
        }
        return LicensePage(texts, LicenseLinks(termsUrl(license)?.let { license to it }, library.source))
    }

    private suspend fun read(name: String): String = Res.readBytes("files/licenses/$name").decodeToString()
}
