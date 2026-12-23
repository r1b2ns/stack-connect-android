package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.size
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.flags.AccountPolicies
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost

/** What can be connected, in the order of the first step. */
internal enum class WizardKind(val provider: ProviderType?) {
    APP_STORE_CONNECT(ProviderType.APPLE),
    GOOGLE_PLAY(ProviderType.GOOGLE_PLAY),
    FIREBASE(ProviderType.FIREBASE),
    GITHUB(ProviderType.GITHUB),
    GITLAB(ProviderType.GITLAB),
    AZURE_DEV_OPS(ProviderType.AZURE_DEV_OPS),

    /** The file says what service it is of. */
    IMPORT(null),
    ;

    val isCodeHost: Boolean get() = provider?.codeHost != null

    companion object {
        fun of(provider: ProviderType): WizardKind? = entries.firstOrNull { it.provider == provider }
    }
}

/** The ways to connect. */
internal enum class WizardMethod {
    /** The e-mail and the password of App Store Connect. */
    APPLE_ID,
    TEAM_KEY,
    INDIVIDUAL_KEY,
    SERVICE_ACCOUNT,
    GOOGLE,
    ACCESS_TOKEN,
    EXPORT_FILE,
    ;

    /** Whether there is a list to choose from. */
    val hasItems: Boolean get() = this == APPLE_ID || this == GOOGLE || this == ACCESS_TOKEN
}

internal enum class WizardStep(val analytics: AnalyticsScreen) {
    KIND(AnalyticsScreen.ACCOUNT_WIZARD_TYPE),
    METHOD(AnalyticsScreen.ACCOUNT_WIZARD_METHOD),
    CREDENTIALS(AnalyticsScreen.ACCOUNT_WIZARD_CREDENTIALS),
    CODE(AnalyticsScreen.ACCOUNT_WIZARD_CODE),
    ITEMS(AnalyticsScreen.ACCOUNT_WIZARD_ITEMS),
    REVIEW(AnalyticsScreen.ACCOUNT_WIZARD_REVIEW),

    /** Not counted. */
    DONE(AnalyticsScreen.ACCOUNT_WIZARD_DONE),
}

/** What this build and its flags offer. */
internal class WizardOffer(private val policies: AccountPolicies) {
    fun kinds(): List<WizardKind> = WizardKind.entries.filter { it.provider?.let(policies::canAddAccounts) ?: true }

    fun methods(kind: WizardKind, onlyKeys: Boolean = false): List<WizardMethod> = when (kind) {
        WizardKind.APP_STORE_CONNECT -> listOfNotNull(
            WizardMethod.APPLE_ID.takeIf { !onlyKeys && policies.offersAppleIdSignIn() },
            WizardMethod.TEAM_KEY,
            WizardMethod.INDIVIDUAL_KEY,
        )

        WizardKind.GOOGLE_PLAY, WizardKind.FIREBASE -> listOfNotNull(
            WizardMethod.SERVICE_ACCOUNT,
            WizardMethod.GOOGLE.takeIf { kind.provider?.let(policies::offersGoogleSignIn) == true },
        )

        WizardKind.GITHUB, WizardKind.GITLAB, WizardKind.AZURE_DEV_OPS -> listOf(WizardMethod.ACCESS_TOKEN)

        WizardKind.IMPORT -> listOf(WizardMethod.EXPORT_FILE)
    }
}

/** The steps of one way through the wizard. Pure, so that the progress and Back always agree. */
internal object WizardPlan {
    /**
     * @param choosesKind the wizard opened without knowing what to connect
     * @param method `null` before it is chosen: the shortest way then
     */
    fun steps(choosesKind: Boolean, methods: List<WizardMethod>, method: WizardMethod?, isReconnect: Boolean): List<WizardStep> {
        if (isReconnect) {
            return listOfNotNull(WizardStep.CREDENTIALS, WizardStep.CODE.takeIf { method == WizardMethod.APPLE_ID })
        }
        return listOfNotNull(
            WizardStep.KIND.takeIf { choosesKind },
            WizardStep.METHOD.takeIf { methods.size > 1 },
            WizardStep.CREDENTIALS,
            WizardStep.CODE.takeIf { method == WizardMethod.APPLE_ID },
            WizardStep.ITEMS.takeIf { method?.hasItems == true },
            WizardStep.REVIEW,
        )
    }

    /** What repairs an account, `null` when nothing does: a key cannot be renewed, only added again. */
    fun reconnection(account: AccountModel): WizardMethod? = when {
        account.origin == AccountOrigin.IMPORTED -> WizardMethod.EXPORT_FILE
        account.authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN -> WizardMethod.APPLE_ID
        account.authMethod == AccountAuthMethod.GOOGLE_SIGN_IN -> WizardMethod.GOOGLE
        account.authMethod == AccountAuthMethod.ACCESS_TOKEN -> WizardMethod.ACCESS_TOKEN
        else -> null
    }
}
