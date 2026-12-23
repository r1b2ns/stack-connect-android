package one.zerosixteen.stackconnect.core.model

const val GOOGLE_PLAY_ADMIN_PERMISSION: String = "CAN_MANAGE_PERMISSIONS_GLOBAL"

enum class GooglePlayUserAccessState(val raw: String?) {
    INVITED("INVITED"),
    INVITATION_EXPIRED("INVITATION_EXPIRED"),
    ACCESS_GRANTED("ACCESS_GRANTED"),
    ACCESS_EXPIRED("ACCESS_EXPIRED"),
    UNKNOWN(null),
    ;

    val isPendingInvitation: Boolean get() = this == INVITED || this == INVITATION_EXPIRED
    val isExpired: Boolean get() = this == INVITATION_EXPIRED || this == ACCESS_EXPIRED

    companion object {
        fun fromRaw(raw: String?): GooglePlayUserAccessState = entries.firstOrNull { it.raw == raw } ?: UNKNOWN
    }
}

val GooglePlayUserModel.accessState: GooglePlayUserAccessState get() = GooglePlayUserAccessState.fromRaw(accessStateRaw)

val GooglePlayUserModel.isAdmin: Boolean get() = GOOGLE_PLAY_ADMIN_PERMISSION in developerAccountPermissions

/** A permission of the account counts for every app. */
val GooglePlayUserModel.hasAllAppsAccess: Boolean get() = developerAccountPermissions.isNotEmpty()

val GooglePlayUserModel.isServiceAccount: Boolean get() = isGoogleServiceAccount(email)

fun isGoogleServiceAccount(email: String): Boolean =
    email.substringAfterLast('@').lowercase().let { it.endsWith("gserviceaccount.com") || ".iam." in it }

fun GooglePlayUserModel.matches(otherEmail: String): Boolean = email.equals(otherEmail, ignoreCase = true)

fun GooglePlayUserModel.grantFor(packageName: String): GooglePlayGrantModel? = grants.firstOrNull { it.packageName == packageName }

/** Google gives no names: `dana.lee@…` reads as "Dana Lee". */
val GooglePlayUserModel.displayName: String
    get() {
        if (accessState.isPendingInvitation) return email
        if (isServiceAccount) return localPart
        return nameWords
            .filterNot { word -> word.all(Char::isDigit) }
            .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            .ifEmpty { email }
    }

val GooglePlayUserModel.initials: String
    get() = when {
        isServiceAccount -> localPart.take(2).lowercase()
        nameWords.size >= 2 -> nameWords.take(2).joinToString("") { it.take(1).uppercase() }
        else -> localPart.take(2).uppercase()
    }

private val GooglePlayUserModel.localPart: String get() = email.substringBefore('@')

private val GooglePlayUserModel.nameWords: List<String> get() = localPart.split('.', '_', '-', '+').filter(String::isNotEmpty)

/** The number of a Play Console developer account, typed or inside a pasted Play Console address. */
object GooglePlayDeveloperId {
    private val invisible = setOf('\u200B', '\u200C', '\u200D', '\u2060', '\uFEFF', '\u00A0', '\u202F', '\u0085')

    // The digits must end the path segment: "developers/12ab" is no id.
    private val inAddress = Regex("""developers/([0-9]+)(?=$|[/?#&.,;:)\]>"'])""")

    fun normalized(input: String): String? {
        val compact = input.filterNot { it.isWhitespace() || it in invisible }
        return when {
            compact.isEmpty() -> null
            compact.all { it in '0'..'9' } -> compact
            else -> inAddress.find(compact)?.groupValues?.get(1)
        }
    }

    /** The field is optional. */
    fun isAcceptable(input: String): Boolean = input.isBlank() || normalized(input) != null
}
