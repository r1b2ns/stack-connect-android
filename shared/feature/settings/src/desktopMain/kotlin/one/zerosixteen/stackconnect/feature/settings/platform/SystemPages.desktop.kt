package one.zerosixteen.stackconnect.feature.settings.platform

import androidx.compose.runtime.Composable

private val none = SystemPages(openLanguage = null, openNotifications = null, openPermissions = null)

@Composable
internal actual fun rememberSystemPages(): SystemPages = none
