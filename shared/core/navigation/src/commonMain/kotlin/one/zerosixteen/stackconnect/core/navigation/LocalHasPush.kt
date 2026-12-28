package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf

/** Whether this copy of the app can have push alerts. Without them no screen leads to what is about them. */
val LocalHasPush = staticCompositionLocalOf { true }
