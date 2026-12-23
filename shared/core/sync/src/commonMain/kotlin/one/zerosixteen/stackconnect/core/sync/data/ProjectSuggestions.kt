package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.StackProjectItem
import java.text.Normalizer
import java.util.Locale

/** Why an item is in a suggestion. */
enum class SuggestionReason {
    SAME_BUNDLE_ID,
    SAME_PACKAGE,

    /** One of the apps of the product is registered in this Firebase project. */
    REGISTERED_APP,
    SIMILAR_NAME,

    /** A staging or test version of the product. The user may want it in a project of its own. */
    VARIANT,
}

data class SuggestedItem(val candidate: ProjectCandidate, val reason: SuggestionReason) {
    val isPreselected: Boolean get() = reason != SuggestionReason.VARIANT
}

/** Items of several accounts that look like one product. */
data class ProjectSuggestion(val name: String, val items: List<SuggestedItem>) {
    /** The same for the same items. */
    val id: String get() = items.map { it.candidate.item.toString() }.sorted().joinToString("|")
}

/**
 * Finds the same product across the accounts: by identifier first, then by name. Endings such as `.hml` and `-staging` do not
 * tell products apart. The same rules as iOS.
 */
object ProjectSuggestions {
    /**
     * @param registeredApps the identifiers of the apps in each Firebase project, see [ProjectInventory.registeredApps]
     * @param used already in a project: left out
     */
    fun find(
        candidates: List<ProjectCandidate>,
        registeredApps: Map<StackProjectItem, List<String>> = emptyMap(),
        used: Set<StackProjectItem> = emptySet(),
    ): List<ProjectSuggestion> {
        val nodes = candidates
            .filter { it.item !in used && it.item !is StackProjectItem.Unknown }
            .distinctBy { it.item }
            .map { Node(it, registeredApps[it.item].orEmpty()) }
        return Groups(nodes)
            .all()
            .filter { it.size > 1 }
            .map(::suggestion)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, ProjectSuggestion::name).thenBy(ProjectSuggestion::id))
    }

    private fun suggestion(nodes: List<Node>): ProjectSuggestion {
        // A group of variants only is the product itself.
        val hasMain = nodes.any { !it.isVariant }
        val items = nodes
            .map { node -> SuggestedItem(node.candidate, if (node.isVariant && hasMain) SuggestionReason.VARIANT else node.reason(nodes)) }
            .sortedWith(
                compareBy<SuggestedItem> { it.candidate.item.provider.sectionOrder }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.candidate.title },
            )
        val named = items.firstOrNull { it.isPreselected } ?: items.first()
        return ProjectSuggestion(named.candidate.title, items)
    }

    /** Joins the items that share a key, directly or through others. */
    private class Groups(private val nodes: List<Node>) {
        private val parents = IntArray(nodes.size) { it }

        fun all(): List<List<Node>> {
            join { it.identifiers }
            join { it.names }
            return nodes.indices
                .groupBy(::root)
                .values
                .map { group -> group.map(nodes::get) }
        }

        private fun join(keys: (Node) -> Set<String>) {
            val owners = mutableMapOf<String, Int>()
            nodes.forEachIndexed { index, node ->
                keys(node).forEach { key -> unite(index, owners.getOrPut(key) { index }) }
            }
        }

        private fun root(index: Int): Int {
            var current = index
            while (parents[current] != current) current = parents[current]
            return current
        }

        private fun unite(one: Int, other: Int) {
            val roots = listOf(root(one), root(other)).sorted()
            parents[roots[1]] = roots[0]
        }
    }

    /** @param registered the identifiers of the apps of a Firebase project */
    private class Node(val candidate: ProjectCandidate, registered: List<String>) {
        private val bases: List<Key>
        val identifiers: Set<String>
        val names: Set<String>
        val isVariant: Boolean

        init {
            val item = candidate.item
            val isApp = item is StackProjectItem.AppStoreApp || item is StackProjectItem.GooglePlayApp
            bases = (if (isApp) listOfNotNull(candidate.detail) else registered).mapNotNull(::identifierBase)
            identifiers = bases.mapTo(mutableSetOf()) { it.text }
            val title = nameKey(candidate.title)
            val more = when {
                // The last word of a bundle id often is the product: com.contoso.checkout.
                isApp -> bases.mapNotNull { nameKey(it.text.substringAfterLast('.')) }

                item is StackProjectItem.FirebaseProject -> listOfNotNull(nameKey(item.projectId))

                else -> emptyList()
            }
            val keys = listOfNotNull(title) + more
            names = keys.mapTo(mutableSetOf()) { it.text }
            isVariant = when {
                isApp -> bases.any { it.isVariant } || keys.firstOrNull()?.isVariant == true
                item is StackProjectItem.FirebaseProject -> (bases.isNotEmpty() && bases.all { it.isVariant }) || keys.any { it.isVariant }
                else -> title?.isVariant == true
            }
        }

        fun reason(group: List<Node>): SuggestionReason {
            fun sharesIdentifier(isRelevant: (StackProjectItem) -> Boolean) = group.any { other ->
                other !== this && isRelevant(other.candidate.item) && other.identifiers.any(identifiers::contains)
            }
            return when (candidate.item) {
                is StackProjectItem.AppStoreApp if sharesIdentifier { true } -> SuggestionReason.SAME_BUNDLE_ID

                is StackProjectItem.GooglePlayApp if sharesIdentifier { true } -> SuggestionReason.SAME_PACKAGE

                is StackProjectItem.FirebaseProject if sharesIdentifier {
                    it is StackProjectItem.AppStoreApp || it is StackProjectItem.GooglePlayApp
                } -> SuggestionReason.REGISTERED_APP

                else -> SuggestionReason.SIMILAR_NAME
            }
        }
    }

    internal data class Key(val text: String, val isVariant: Boolean)

    /** `com.contoso.checkout.hml` is `com.contoso.checkout`, a variant. `.ios` and `.android` at the end go too. */
    internal fun identifierBase(identifier: String): Key? {
        val words = words(identifier).toMutableList()
        var isVariant = false
        while (words.size > 1 && (words.last() in variantWords || words.last() in platformEndings)) {
            if (words.removeAt(words.lastIndex) in variantWords) isVariant = true
        }
        return words.takeIf { it.isNotEmpty() }?.let { Key(it.joinToString("."), isVariant) }
    }

    /** `checkout-hml` is `checkout`, a variant. `null` when nothing is left that tells it apart. */
    internal fun nameKey(name: String): Key? {
        val words = words(name)
        val key = words.filter { it !in variantWords && it !in platformWords }.joinToString("")
        return if (key.length < SHORTEST_NAME) null else Key(key, words.any { it in variantWords })
    }

    private fun words(text: String): List<String> = Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(accents, "")
        .lowercase(Locale.ROOT)
        .split(separators)
        .filter { it.isNotEmpty() }

    private val accents = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    private val variantWords = setOf(
        "hml",
        "homolog",
        "homologacao",
        "homologation",
        "staging",
        "stage",
        "stg",
        "dev",
        "develop",
        "development",
        "debug",
        "beta",
        "alpha",
        "qa",
        "test",
        "testing",
        "uat",
        "sandbox",
        "preview",
        "internal",
    )
    private val platformEndings = setOf("ios", "android", "app", "mobile")
    private val platformWords = platformEndings +
        setOf("apps", "api", "web", "client", "server", "backend", "frontend", "prod", "production", "firebase", "project")

    /** Shorter ones are the same in unrelated products. */
    private const val SHORTEST_NAME = 3
}
