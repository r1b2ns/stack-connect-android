package one.zerosixteen.stackconnect.core.providers.codehosts

import java.net.URI
import java.net.URISyntaxException

/** What the user types or pastes to connect a code host, as it is stored. */
object CodeHostInput {
    const val GITLAB = "https://gitlab.com"
    private const val AZURE = "dev.azure.com/"
    private const val VISUAL_STUDIO = ".visualstudio.com"
    private const val API_PATH = "/api/v4"

    /** A pasted token often carries a space or a line break. */
    fun token(raw: String): String = raw.trim()

    /**
     * Blank is gitlab.com, and an address without a scheme gets `https://`. `null` when it cannot be used: the token goes
     * with every request, so never in clear text.
     */
    fun instanceUrl(raw: String): String? {
        val typed = raw.trim()
        if (typed.isEmpty()) return GITLAB
        val address = if ("://" in typed) typed else "https://$typed"
        val base = address.trimEnd('/').let { if (it.endsWith(API_PATH, ignoreCase = true)) it.dropLast(API_PATH.length) else it }
        return try {
            val url = URI(base)
            val isUsable = url.scheme.equals("https", ignoreCase = true) && !url.host.isNullOrEmpty()
            base.takeIf { isUsable && url.rawQuery == null && url.rawFragment == null }
        } catch (_: URISyntaxException) {
            null
        }
    }

    /** To tell the user why the address is refused. */
    fun isInsecure(raw: String): Boolean = raw.trim().startsWith("http://", ignoreCase = true)

    /** The name of the organization, also from a pasted address. `null` when nothing usable is left. */
    fun organization(raw: String): String? {
        val typed = raw.trim()
        val azure = typed.indexOf(AZURE, ignoreCase = true)
        val visualStudio = typed.indexOf(VISUAL_STUDIO, ignoreCase = true)
        val name = when {
            azure >= 0 -> typed.substring(azure + AZURE.length).substringBefore('/')
            visualStudio >= 0 -> typed.substring(0, visualStudio).substringAfter("//")
            else -> typed
        }.trim('/', ' ')
        return name.takeIf { it.isNotEmpty() && it.all { char -> char.isLetterOrDigit() || char in "-_." } }
    }

    /**
     * One spelling for one organization, so adding it again never makes a second identity: as the service writes it when
     * it told ([reported]), else in lower case.
     */
    fun canonicalOrganization(typed: String, reported: String?): String =
        reported?.takeIf { it.equals(typed, ignoreCase = true) } ?: typed.lowercase()
}
