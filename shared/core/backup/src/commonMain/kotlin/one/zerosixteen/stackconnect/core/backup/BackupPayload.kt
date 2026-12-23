package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.time.Instant

/**
 * What is inside a `.scbackup`. It is the file format, shared with iOS: within a [schemaVersion] fields are only added,
 * with a default. A section that is `null` was not exported. Holds every credential: never log it.
 */
@Serializable
data class BackupPayload(
    val kind: String = KIND,
    val schemaVersion: Int = SCHEMA_VERSION,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
    val appVersion: String,
    val passwordProtected: Boolean,
    val sections: BackupSections,
    /** The onboarding profile. It always travels when there is one. */
    val profile: String? = null,
) {
    /** A value this version does not know is ignored. Files of earlier versions had it in the preferences. */
    val knownProfile: String? get() = (profile ?: sections.preferences?.onboardingProfile)?.takeIf { it in profiles }

    override fun toString(): String = "BackupPayload(schemaVersion=$schemaVersion, createdAt=$createdAt)"

    fun encode(): ByteArray = BackupJson.encodeToString(this).encodeToByteArray()

    /** The fields that tell what the file is, read before the rest. */
    @Serializable
    private class Header(val kind: String? = null, val schemaVersion: Int? = null, val providerType: String? = null)

    sealed interface Decoded {
        class Backup(val payload: BackupPayload) : Decoded

        /** The file of one account. */
        data object AccountExport : Decoded

        /** Of a newer version of the app. */
        class NewerSchema(val version: Int) : Decoded

        data object Unreadable : Decoded
    }

    companion object {
        const val KIND = "stackconnect.backup"
        const val SCHEMA_VERSION = 1
        val profiles: Set<String> = setOf("developer", "marketing", "manager", "support", "admin", "other")

        fun decode(content: ByteArray): Decoded {
            val json = content.decodeToString()
            // The error is not logged: it can quote the content.
            return try {
                val header = BackupJson.decodeFromString<Header>(json)
                val version = header.schemaVersion
                when {
                    header.kind != KIND -> if (header.providerType != null) Decoded.AccountExport else Decoded.Unreadable
                    version == null -> Decoded.Unreadable
                    version > SCHEMA_VERSION -> Decoded.NewerSchema(version)
                    else -> Decoded.Backup(BackupJson.decodeFromString(json))
                }
            } catch (_: SerializationException) {
                Decoded.Unreadable
            } catch (_: IllegalArgumentException) {
                Decoded.Unreadable
            }
        }
    }
}

@Serializable
data class BackupSections(
    @Serializable(with = LossyListSerializer::class) val accounts: List<BackupAccountEntry>? = null,
    val projects: BackupProjects? = null,
    val home: BackupHome? = null,
    val annotations: BackupAnnotations? = null,
    val push: BackupPush? = null,
    @Serializable(with = LossyListSerializer::class) val codeRepositories: List<BackupCodeRepository>? = null,
    @Serializable(with = LossyListSerializer::class) val authenticator: List<BackupCode>? = null,
    val preferences: BackupPreferences? = null,
)

/** The rows of the export and import screens, in their order. */
enum class BackupDataItem {
    PROJECTS,
    HOME,
    FAVORITES,
    PUSH,
    AUTHENTICATOR,
    PREFERENCES,
    ;

    internal fun isIn(sections: BackupSections): Boolean = when (this) {
        PROJECTS -> sections.projects != null
        HOME -> sections.home != null
        FAVORITES -> sections.annotations != null || sections.codeRepositories != null
        PUSH -> sections.push != null
        AUTHENTICATOR -> sections.authenticator != null
        PREFERENCES -> sections.preferences != null
    }
}
