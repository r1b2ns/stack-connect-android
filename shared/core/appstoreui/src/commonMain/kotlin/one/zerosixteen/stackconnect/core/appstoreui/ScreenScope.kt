package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner

/** ViewModels that live as long as a dialog or a pane, not as long as the screen below it. */
@Composable
fun ScreenScope(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content = content)
