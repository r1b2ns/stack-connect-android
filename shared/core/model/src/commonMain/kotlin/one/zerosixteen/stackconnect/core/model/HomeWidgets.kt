package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable

/** One widget of Home. The list is stored as JSON under `home.widget.configurations`, in the shape iOS uses. */
@Serializable
data class HomeWidgetConfiguration(
    val id: String,
    val kind: HomeWidgetKind,
    val size: HomeWidgetSize = HomeWidgetSize.COMPACT,
    /** Only for the kinds that read one Firebase project. */
    val firebaseProject: HomeWidgetFirebaseTarget? = null,
)

@Serializable
data class HomeWidgetFirebaseTarget(
    val accountId: String,
    val projectId: String,
    val displayName: String,
    val accountName: String? = null,
)

@Serializable(with = HomeWidgetKind.Serializer::class)
enum class HomeWidgetKind(override val raw: String) : RawValued {
    IN_REVIEW("inReview"),
    AWAITING_RELEASE("awaitingRelease"),
    RECENT_REVIEWS("recentReviews"),
    FIREBASE_REALTIME("firebaseRealtime"),
    FIREBASE_ACTIVE_USERS("firebaseActiveUsers"),
    FIREBASE_STABILITY("firebaseStability"),
    RUNNING_PIPELINES("runningPipelines"),

    /** Of a newer version: not drawn. */
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<HomeWidgetKind>("HomeWidgetKind", entries, UNKNOWN)
}

@Serializable(with = HomeWidgetSize.Serializer::class)
enum class HomeWidgetSize(override val raw: String) : RawValued {
    COMPACT("compact"),
    EXPANDED("expanded"),
    ;

    internal object Serializer : RawEnumSerializer<HomeWidgetSize>("HomeWidgetSize", entries, COMPACT)
}
