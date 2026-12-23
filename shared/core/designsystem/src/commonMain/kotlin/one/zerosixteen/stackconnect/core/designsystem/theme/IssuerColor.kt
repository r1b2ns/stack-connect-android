package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The color of a service in the authenticator, the same as on iOS: the brand of a well-known one, else a color
 * picked from the name that never changes.
 */
fun issuerColor(name: String): Color {
    val normalized = name.trim().lowercase()
    val words = normalized.split(notLetterOrDigit).filter(String::isNotEmpty)
    val joined = words.joinToString("")
    val brand = brands.firstOrNull { (names, _) -> names.any { it in words || it == joined } }
    val rgb = brand?.second ?: palette[(fnv1a(normalized) % palette.size.toUInt()).toInt()]
    return Color(OPAQUE or rgb)
}

private fun fnv1a(text: String): UInt = text.encodeToByteArray().fold(FNV_OFFSET) { hash, byte ->
    (hash xor byte.toUByte().toUInt()) * FNV_PRIME
}

private val notLetterOrDigit = Regex("[^\\p{L}\\p{N}]+")
private const val OPAQUE = 0xFF000000
private const val FNV_OFFSET = 2_166_136_261u
private const val FNV_PRIME = 16_777_619u

private val brands: List<Pair<List<String>, Long>> = listOf(
    listOf("firebase") to 0xE8710A,
    listOf("apple", "icloud") to 0x1C1C1E,
    listOf("google", "gmail", "youtube") to 0x1A73E8,
    listOf("github") to 0x24292F,
    listOf("gitlab") to 0xE24329,
    listOf("expo") to 0x4630EB,
    listOf("aws", "amazon") to 0xB35A00,
    listOf("microsoft", "azure", "outlook", "xbox") to 0x0078D4,
    listOf("atlassian", "jira", "bitbucket", "confluence") to 0x0052CC,
    listOf("slack") to 0x4A154B,
    listOf("heroku") to 0x430098,
    listOf("vercel") to 0x000000,
    listOf("npm") to 0xCB3837,
    listOf("docker") to 0x1D63ED,
    listOf("stripe") to 0x635BFF,
    listOf("discord") to 0x5865F2,
    listOf("dropbox") to 0x0061FF,
    listOf("meta", "facebook", "instagram") to 0x0866FF,
    listOf("cloudflare") to 0xC2410C,
    listOf("digitalocean") to 0x0069FF,
    listOf("sentry") to 0x362D59,
    listOf("linear") to 0x5E6AD2,
    listOf("bitwarden") to 0x175DDC,
    listOf("okta") to 0x00297A,
)

private val palette: List<Long> = listOf(
    0x0B63CE,
    0x00796B,
    0x2E7D32,
    0x3949AB,
    0x7B1FA2,
    0xC2185B,
    0xC62828,
    0xA64B00,
    0x455A64,
    0x6D4C41,
)
