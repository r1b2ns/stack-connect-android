package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.isSensitiveData
import androidx.compose.ui.semantics.semantics

/** The keyboard is told to learn nothing from the fields in [content]. */
@Composable
expect fun PrivateInput(content: @Composable () -> Unit)

/** A key that no password manager should offer to keep, and that only real accessibility tools may read off the screen. */
fun Modifier.keyMaterial(): Modifier = semantics {
    contentDataType = ContentDataType.None
    isSensitiveData = true
}
