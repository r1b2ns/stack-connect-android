package one.zerosixteen.stackconnect.feature.accounts.data

import one.zerosixteen.stackconnect.core.flags.AccountPolicies
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn

/** What the flags allow right now: they can change while a screen shows. */
internal class CurrentPolicies(private val flags: FeatureFlags, private val google: GoogleAccountSignIn) {
    fun now() = AccountPolicies(flags.changes.value, hasGoogleOAuthClient = google.isConfigured)
}
