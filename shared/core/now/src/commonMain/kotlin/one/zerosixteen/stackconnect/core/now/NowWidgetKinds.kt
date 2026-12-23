package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType

/** The groups of the gallery with their kinds, in order. */
enum class NowWidgetGroup(val kinds: List<NowWidgetKind>) {
    ESSENTIALS(NowSection.entries.map { it.kind }),
    STORES(listOf(NowWidgetKind.RELEASE_RADAR, NowWidgetKind.RATINGS, NowWidgetKind.BETA_FEEDBACK, NowWidgetKind.EXPIRATIONS)),
    CODE(listOf(NowWidgetKind.PIPELINES_HEALTH, NowWidgetKind.PULL_REQUESTS)),
    GROWTH(listOf(NowWidgetKind.REALTIME, NowWidgetKind.STABILITY, NowWidgetKind.REMOTE_CONFIG)),
    PROJECTS(listOf(NowWidgetKind.PROJECT_SPOTLIGHT)),
}

val NowWidgetKind.section: NowSection? get() = NowSection.entries.firstOrNull { it.kind == this }

/** One of these has to be connected; empty when any account will do. */
val NowWidgetKind.providers: Set<ProviderType>
    get() = when (this) {
        NowWidgetKind.RELEASE_RADAR, NowWidgetKind.RATINGS -> setOf(ProviderType.APPLE, ProviderType.GOOGLE_PLAY)
        NowWidgetKind.BETA_FEEDBACK, NowWidgetKind.EXPIRATIONS -> setOf(ProviderType.APPLE)
        NowWidgetKind.PIPELINES_HEALTH, NowWidgetKind.PULL_REQUESTS -> codeHosts
        NowWidgetKind.REALTIME, NowWidgetKind.STABILITY, NowWidgetKind.REMOTE_CONFIG -> setOf(ProviderType.FIREBASE)
        else -> emptySet()
    }

private val codeHosts = setOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS)

/** Follows one project, so it can be on the board once for each. */
val NowWidgetKind.pinsTarget: Boolean get() = this in setOf(
    NowWidgetKind.REALTIME,
    NowWidgetKind.STABILITY,
    NowWidgetKind.REMOTE_CONFIG,
    NowWidgetKind.PROJECT_SPOTLIGHT,
)

/** Has a screen with all of its items. That of the reviews is their own. */
val NowWidgetKind.isList: Boolean get() = !pinsTarget && this !in setOf(NowWidgetKind.NUMBERS, NowWidgetKind.RATINGS, NowWidgetKind.UNKNOWN)

val NowWidgetKind.analyticsValue: String get() = name.lowercase()

/** The `total` parameter: never the exact number. */
fun totalBucket(total: Int): String = when {
    total <= LIST_LIMIT -> "1-4"
    total <= 20 -> "5-20"
    else -> "21+"
}

internal val NowWidgetKind.targetClass
    get() = if (this == NowWidgetKind.PROJECT_SPOTLIGHT) NowWidgetTarget.Project::class else NowWidgetTarget.FirebaseProject::class
