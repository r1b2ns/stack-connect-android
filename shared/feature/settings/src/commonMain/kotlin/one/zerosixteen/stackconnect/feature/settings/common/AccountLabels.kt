package one.zerosixteen.stackconnect.feature.settings.common

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.admin
import one.zerosixteen.stackconnect.core.resources.api_key
import one.zerosixteen.stackconnect.core.resources.app_manager
import one.zerosixteen.stackconnect.core.resources.apple_id
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.customer_support
import one.zerosixteen.stackconnect.core.resources.developer
import one.zerosixteen.stackconnect.core.resources.finance
import one.zerosixteen.stackconnect.core.resources.google_account
import one.zerosixteen.stackconnect.core.resources.marketing
import one.zerosixteen.stackconnect.core.resources.personal_access_token
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.sales_8de4
import one.zerosixteen.stackconnect.core.resources.service_account_key
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** `App Store Connect · API key · Developer`: what the user knows an account by, besides its name. */
@Composable
internal fun accountFacts(provider: ProviderType, connection: AccountAuthMethod?, role: AccountRole): String = listOfNotNull(
    provider.style.name,
    connection?.let { stringResource(it.title(provider)) },
    role.title?.let { stringResource(it) },
).joinToString(" · ")

private fun AccountAuthMethod.title(provider: ProviderType): StringResource = when (this) {
    AccountAuthMethod.GOOGLE_SIGN_IN -> Res.string.google_account
    AccountAuthMethod.APPLE_ID_SIGN_IN -> Res.string.apple_id
    AccountAuthMethod.ACCESS_TOKEN -> Res.string.personal_access_token
    AccountAuthMethod.KEY_FILE -> if (provider == ProviderType.APPLE) Res.string.api_key else Res.string.service_account_key
}

/** `null` for an account without one. */
private val AccountRole.title: StringResource?
    get() = when (this) {
        AccountRole.UNSPECIFIED -> null
        AccountRole.ADMIN -> Res.string.admin
        AccountRole.APP_MANAGER -> Res.string.app_manager
        AccountRole.DEVELOPER -> Res.string.developer
        AccountRole.MARKETING -> Res.string.marketing
        AccountRole.SALES -> Res.string.sales_8de4
        AccountRole.FINANCE -> Res.string.finance
        AccountRole.CUSTOMER_SUPPORT -> Res.string.customer_support
    }
