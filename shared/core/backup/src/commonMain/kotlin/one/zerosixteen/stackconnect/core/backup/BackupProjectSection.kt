package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import java.util.Base64
import kotlin.time.Instant

@Serializable
data class BackupProjects(
    val groups: List<BackupProjectGroup>,
    val projects: List<BackupProject>,
    /** By the project's id in upper case. */
    val icons: Map<String, BackupPhoto>,
)

@Serializable
data class BackupProjectGroup(
    val id: String,
    val name: String,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
    val sortIndex: Int,
)

@Serializable
data class BackupProject(
    val id: String,
    val name: String,
    val items: List<StackProjectItem>,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
    val sortIndex: Int,
    val favoriteItems: List<StackProjectItem>,
    val color: String? = null,
    val description: String? = null,
    val groupId: String? = null,
    val icon: BackupProjectIcon? = null,
)

/** Not the shape of the database: a symbol has its name in [symbol], and a photo has no file name. */
@Serializable
data class BackupProjectIcon(val type: String, val symbol: String? = null, val item: StackProjectItem? = null) {
    /** The icon to store, or `null` for a photo, whose name is only known once it is written, and for what is not known. */
    fun toModel(): StackProjectIcon? = when (type) {
        INITIALS -> StackProjectIcon.Initials
        SYMBOL -> symbol?.let(StackProjectIcon::Symbol)
        APP -> item?.takeIf { it is StackProjectItem.AppStoreApp || it is StackProjectItem.GooglePlayApp }?.let(StackProjectIcon::App)
        else -> null
    }

    companion object {
        const val INITIALS = "initials"
        const val SYMBOL = "symbol"
        const val PHOTO = "photo"
        const val APP = "app"
    }
}

/** @param data the bytes of the image, in Base64 */
@Serializable
data class BackupPhoto(val type: String, val data: String) {
    /** `null` when it is not Base64. */
    fun bytes(): ByteArray? = try {
        Base64.getDecoder().decode(data)
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

        fun of(bytes: ByteArray): BackupPhoto {
            val isPng = bytes.take(pngSignature.size) == pngSignature.toList()
            return BackupPhoto(if (isPng) "png" else "jpeg", Base64.getEncoder().encodeToString(bytes))
        }
    }
}
