package one.zerosixteen.stackconnect.core.flags

/**
 * Every flag of the app. [remoteKey] is a Boolean parameter of Remote Config, shared with iOS and with a value of
 * its own under the "Android" condition. A new flag of Android only is named `android_<feature>_enabled`.
 */
enum class FeatureFlag(
    val key: String,
    val remoteKey: String,
    val releaseDefault: Boolean,
    val debugDefault: Boolean = releaseDefault,
) {
    /** The core writes every request as cURL, secrets included. Has no effect in release builds. */
    USE_RUST_CORE_DEBUG_LOGGING("useRustCoreDebugLogging", "rust_core_debug_logging_enabled", releaseDefault = false),

    /** Safety: a mistake reaches the users of the managed app. */
    GOOGLE_PLAY_RELEASE_WRITES("googlePlayReleaseWrites", "google_play_release_writes_enabled", releaseDefault = false),

    /** Kill switch. Off on iOS because of its store's rules, which do not apply here. */
    GOOGLE_PLAY_ACCOUNTS("googlePlayAccounts", "google_play_accounts_enabled", releaseDefault = true),
    GOOGLE_SIGN_IN("googleSignIn", "google_sign_in_enabled", releaseDefault = true),
    GOOGLE_PLAY_SIGN_IN("googlePlaySignIn", "google_play_sign_in_enabled", releaseDefault = true),

    /** Off in release until Google verifies the Cloud project. */
    GOOGLE_SENSITIVE_SCOPES("googleSensitiveScopes", "google_sensitive_scopes_enabled", releaseDefault = false, debugDefault = true),

    /** Built, and off until the owner decides. */
    APPLE_ID_SIGN_IN("appleIdSignIn", "apple_id_sign_in_enabled", releaseDefault = false),
    ACCOUNT_CONNECTION_GUIDE("accountConnectionGuide", "account_connection_guide_enabled", releaseDefault = true),
    NETWORK_AUDIT("networkAudit", "network_audit_enabled", releaseDefault = true),
    CODE_FEED("codeFeed", "code_feed_enabled", releaseDefault = true),
    SUPPORT_SHEETS("supportSheets", "support_sheets_enabled", releaseDefault = true),

    /** Every place that asks for a tip. Off in release until the owner decides about the payments policy of Google Play. */
    TIP_JAR("tipJar", "android_tip_jar_enabled", releaseDefault = false, debugDefault = true),
    FULL_BACKUP("fullBackup", "full_backup_enabled", releaseDefault = true),
    ;

    companion object {
        fun fromKey(key: String): FeatureFlag? = entries.firstOrNull { it.key == key }
    }
}
