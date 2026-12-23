package one.zerosixteen.stackconnect.core.providers.codehosts

import io.github.r1b2ns.stackcore.CodeInstanceAddress
import io.github.r1b2ns.stackcore.codeInstanceAddress
import io.github.r1b2ns.stackcore.codeOrganizationName

/** What the user types or pastes to connect a code host, as it is stored. The core reads it: nothing is asked of a server. */
object CodeHostInput {
    const val GITLAB = "https://gitlab.com"

    /** A pasted token often carries a space or a line break. */
    fun token(raw: String): String = raw.trim()

    /**
     * Blank is gitlab.com, and an address without a scheme gets `https://`. `null` when it cannot be used: the token goes
     * with every request, so never in clear text.
     */
    fun instanceUrl(raw: String): String? = (codeInstanceAddress(raw) as? CodeInstanceAddress.Valid)?.url

    /** To tell the user why the address is refused. */
    fun isInsecure(raw: String): Boolean = codeInstanceAddress(raw) is CodeInstanceAddress.Insecure

    /** The name of the organization in lower case, also from a pasted address. `null` when nothing usable is left. */
    fun organization(raw: String): String? = codeOrganizationName(raw)

    /**
     * One spelling for one organization, so adding it again never makes a second identity: as the service writes it when
     * it told ([reported]), since the paths of the repositories start with it.
     */
    fun canonicalOrganization(typed: String, reported: String?): String =
        reported?.takeIf { it.equals(typed, ignoreCase = true) } ?: typed.lowercase()
}
