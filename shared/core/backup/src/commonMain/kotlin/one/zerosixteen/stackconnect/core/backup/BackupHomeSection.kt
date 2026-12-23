package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget

/** Replaces the layout of the device it is restored on. */
@Serializable
data class BackupHome(
    /** `null` for the default board. */
    @Serializable(with = NowLayoutOrNull::class) val nowLayout: BackupNowLayout? = null,
    /** `null` for the default widgets. */
    @Serializable(with = LossyListSerializer::class) val widgetConfigurations: List<HomeWidgetConfiguration>? = null,
    val collapsedAccountGroupIds: List<String> = emptyList(),
)

@Serializable
data class BackupNowLayout(
    val version: Int = 1,
    @Serializable(with = LossyListSerializer::class) val widgets: List<BackupNowWidget> = emptyList(),
) {
    /** One widget for each kind, or for each target of a kind that has one. */
    fun toModel() = NowWidgetLayout(version, widgets.map(BackupNowWidget::toModel).distinctBy { it.kind to it.target })
}

@Serializable
data class BackupNowWidget(val id: String, val kind: NowWidgetKind, val target: BackupNowTarget? = null) {
    init {
        require(kind != NowWidgetKind.UNKNOWN)
    }

    constructor(widget: NowWidgetConfiguration) : this(fileUuid(widget.id), widget.kind, widget.target?.let(::BackupNowTarget))

    fun toModel() = NowWidgetConfiguration(id, kind, target?.toModel())
}

/** One of the two, the shape Swift gives to an enum. */
@Serializable
data class BackupNowTarget(val firebaseProject: FirebaseProject? = null, val project: Project? = null) {
    @Serializable
    data class FirebaseProject(val accountId: String, val projectId: String)

    @Serializable
    data class Project(val id: String)

    constructor(target: NowWidgetTarget) : this(
        firebaseProject = (target as? NowWidgetTarget.FirebaseProject)?.let { FirebaseProject(it.accountId, it.projectId) },
        project = (target as? NowWidgetTarget.Project)?.let { Project(fileUuid(it.id)) },
    )

    fun toModel(): NowWidgetTarget? = firebaseProject?.let { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) }
        ?: project?.let { NowWidgetTarget.Project(it.id) }
}

/** A board that cannot be read is the default board, not a broken file. */
internal object NowLayoutOrNull : KSerializer<BackupNowLayout?> {
    private val nullable = BackupNowLayout.serializer().nullable
    override val descriptor = nullable.descriptor

    override fun serialize(encoder: Encoder, value: BackupNowLayout?) = nullable.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): BackupNowLayout? {
        val json = decoder as JsonDecoder
        return try {
            json.json.decodeFromJsonElement(nullable, json.decodeJsonElement())
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
