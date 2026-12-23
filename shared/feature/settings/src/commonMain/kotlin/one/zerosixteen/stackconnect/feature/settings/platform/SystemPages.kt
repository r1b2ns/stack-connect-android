package one.zerosixteen.stackconnect.feature.settings.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/** The pages of the system about this app. `null` for one the system does not have. */
@Immutable
internal class SystemPages(val openLanguage: (() -> Unit)?, val openNotifications: (() -> Unit)?, val openPermissions: (() -> Unit)?)

@Composable
internal expect fun rememberSystemPages(): SystemPages
