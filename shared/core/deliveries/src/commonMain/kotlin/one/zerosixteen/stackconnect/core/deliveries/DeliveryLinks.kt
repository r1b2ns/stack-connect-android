package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.CodeRepository
import java.text.Normalizer
import java.util.Locale

/** An app that a repository may deliver to. [identifier] is its bundle id or package name. */
data class DeliveryCatalogApp(val app: DeliveryApp, val identifier: String)

/** Finds the apps of a repository: it is named like the app, or like the end of its identifier. */
object DeliveryLinks {
    fun appsOf(repository: CodeRepository, catalog: List<DeliveryCatalogApp>): List<DeliveryApp> =
        catalog.filter { isNamedLike(repository, it) }.map { it.app }

    internal fun isNamedLike(repository: CodeRepository, entry: DeliveryCatalogApp): Boolean {
        val names = listOf(repository.name, repository.fullPath.substringAfterLast('/')).map(::compact)
        val appName = compact(entry.app.name)
        if (appName.isNotEmpty() && appName in names) return true
        val key = compact(baseIdentifier(entry.identifier).substringAfterLast('.'))
        if (key.length < SHORTEST_KEY) return false
        return names.any { it == key || (it.startsWith(key) && it.removePrefix(key) in platformWords(entry.app.store)) }
    }

    /** `com.acme.app.hml` is `com.acme.app`. Two words always stay. */
    internal fun baseIdentifier(identifier: String): String {
        val words = identifier
            .trim()
            .lowercase(Locale.ROOT)
            .split('.')
            .toMutableList()
        while (words.size > 2 && words.last() in variants) words.removeAt(words.lastIndex)
        return words.joinToString(".")
    }

    /** Without accents, spaces and signs: "Stack-Connect" and "stackconnect" are one name. */
    private fun compact(name: String): String = Normalizer
        .normalize(name, Normalizer.Form.NFD)
        .replace(accents, "")
        .lowercase(Locale.ROOT)
        .filter(Char::isLetterOrDigit)

    private fun platformWords(store: DeliveryStore): Set<String> = when (store) {
        DeliveryStore.TEST_FLIGHT -> setOf("ios", "app", "mobile", "swift", "apple")
        DeliveryStore.GOOGLE_PLAY -> setOf("android", "app", "mobile", "kotlin")
        DeliveryStore.APP_DISTRIBUTION -> emptySet()
    }

    private val accents = Regex("\\p{Mn}+")
    private val variants = setOf("hml", "homolog", "staging", "stg", "dev", "debug", "beta", "qa", "test", "sandbox")

    /** A shorter one is part of too many names. */
    private const val SHORTEST_KEY = 4
}
