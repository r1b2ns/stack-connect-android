package one.zerosixteen.stackconnect.core.catalog

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.action_needed
import one.zerosixteen.stackconnect.core.resources.app_store_connect_has_agreements_waiting
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.disconnected
import one.zerosixteen.stackconnect.core.resources.reconnecting
import one.zerosixteen.stackconnect.core.resources.the_credentials_of_this_account_are
import one.zerosixteen.stackconnect.core.resources.the_sign_in_of_this_account_expired
import one.zerosixteen.stackconnect.core.resources.the_sign_in_of_this_account_expired_sign_10e4
import one.zerosixteen.stackconnect.core.resources.this_shared_account_expired_re_import
import one.zerosixteen.stackconnect.core.resources.this_shared_account_expires_within_24

val AccountIssue.label: StatusLabel
    get() = when (this) {
        AccountIssue.RECONNECTING -> UiText.of(Res.string.reconnecting) with StatusTone.INFO
        AccountIssue.PENDING_AGREEMENTS, AccountIssue.SHARE_EXPIRES_SOON -> UiText.of(Res.string.action_needed) with StatusTone.WARNING
        else -> UiText.of(Res.string.disconnected) with StatusTone.ERROR
    }

/** What happened and what solves it. */
val AccountIssue.message: UiText
    get() = when (this) {
        AccountIssue.SIGN_IN_EXPIRED -> {
            UiText.of(Res.string.the_sign_in_of_this_account_expired_sign_10e4)
        }

        AccountIssue.RECONNECTING -> {
            UiText.of(Res.string.the_sign_in_of_this_account_expired)
        }

        AccountIssue.SHARE_EXPIRED -> {
            UiText.of(Res.string.this_shared_account_expired_re_import)
        }

        AccountIssue.MISSING_CREDENTIALS -> {
            UiText.of(Res.string.the_credentials_of_this_account_are)
        }

        AccountIssue.PENDING_AGREEMENTS -> {
            UiText.of(Res.string.app_store_connect_has_agreements_waiting)
        }

        AccountIssue.SHARE_EXPIRES_SOON -> {
            UiText.of(Res.string.this_shared_account_expires_within_24)
        }
    }

/** Each of them, one under the other. */
@Composable
fun List<AccountIssue>.messages(): String = map { it.message.asString() }.joinToString("\n")
