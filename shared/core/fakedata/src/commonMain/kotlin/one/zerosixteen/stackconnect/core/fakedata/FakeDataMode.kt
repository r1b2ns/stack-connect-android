package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.CodeHostKind

/**
 * How a debug build runs on invented data. The switches have the names of the iOS launch arguments and arrive as
 * intent extras: `adb shell am start -n <activity> --es StackFakeData YES`.
 */
data class FakeDataMode(
    val isEnabled: Boolean = false,
    /** Drops what earlier demo sessions changed. */
    val shouldReset: Boolean = false,
    /** Enabled, but with no accounts: onboarding and empty states. */
    val startsEmpty: Boolean = false,
    /** Another developer id for the Google Play account; an empty text removes it. */
    val playDeveloperId: String? = null,
    /** The personal App Store Connect account uses an Apple ID session instead of a key. */
    val seedsAppleIdSession: Boolean = false,
    val codeHosts: Set<CodeHostKind> = allCodeHosts,
    /** Accounts added after the usual ones, to try long lists. */
    val extraAccounts: Int = 0,
    /** A second project with a symbol for icon. */
    val seedsProjectIcons: Boolean = false,
    /** Every list of releases of Google Play answers that the quota is used up. */
    val simulatesPlayQuota: Boolean = false,
    /** Google refuses the link of the Firebase projects to Analytics. */
    val deniesFirebaseAnalytics: Boolean = false,
    /** The Google Play and Firebase accounts use one Google login instead of keys. */
    val seedsGoogleLogin: Boolean = false,
    /** What the first page of "Sign in with Google" answers. */
    val googleAnswer: FakeGoogleAnswer = FakeGoogleAnswer.EVERYTHING,
) {
    companion object {
        val allCodeHosts = setOf(CodeHostKind.GITHUB, CodeHostKind.GITLAB, CodeHostKind.AZURE_DEV_OPS)

        private const val ENABLED = "StackFakeData"

        /** What the intent has to be asked for. */
        val switches = listOf(
            ENABLED,
            "StackFakeDataReset",
            "StackFakeDataEmpty",
            "StackFakePlayDeveloperId",
            "StackFakeAppleIdSession",
            "StackFakeCodeHosts",
            "StackFakeExtraAccounts",
            "StackFakeProjectIcons",
            "StackFakePlayQuota",
            "StackFakeFirebaseAnalyticsDenied",
            "StackFakeGoogleLogin",
            "StackFakeGoogleSignIn",
        )

        fun parse(values: Map<String, String>): FakeDataMode {
            fun flag(name: String) = values[name]?.trim()?.lowercase() in setOf("yes", "true", "1")
            if (!flag(ENABLED)) return FakeDataMode()
            return FakeDataMode(
                isEnabled = true,
                shouldReset = flag("StackFakeDataReset"),
                startsEmpty = flag("StackFakeDataEmpty"),
                playDeveloperId = values["StackFakePlayDeveloperId"],
                seedsAppleIdSession = flag("StackFakeAppleIdSession"),
                codeHosts = values["StackFakeCodeHosts"]?.let(::codeHosts) ?: allCodeHosts,
                extraAccounts = values["StackFakeExtraAccounts"]?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                seedsProjectIcons = flag("StackFakeProjectIcons"),
                simulatesPlayQuota = flag("StackFakePlayQuota"),
                deniesFirebaseAnalytics = flag("StackFakeFirebaseAnalyticsDenied"),
                seedsGoogleLogin = flag("StackFakeGoogleLogin"),
                googleAnswer = values["StackFakeGoogleSignIn"].let { raw -> FakeGoogleAnswer.entries.find { it.raw == raw?.trim() } }
                    ?: FakeGoogleAnswer.EVERYTHING,
            )
        }

        private fun codeHosts(raw: String): Set<CodeHostKind> {
            val names = raw.split(",").map { it.trim() }
            return allCodeHosts.filterTo(mutableSetOf()) { it.raw in names }
        }
    }
}
