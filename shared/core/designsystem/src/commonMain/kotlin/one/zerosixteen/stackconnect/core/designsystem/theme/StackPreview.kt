package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.AndroidUiModes
import androidx.compose.ui.tooling.preview.Preview

/** Light, dark and the largest text. */
@Preview(name = "Light", widthDp = 400)
@Preview(name = "Dark", widthDp = 400, uiMode = AndroidUiModes.UI_MODE_NIGHT_YES)
@Preview(name = "200% text", widthDp = 400, fontScale = 2f)
annotation class StackPreview

/** A whole screen: also on a tablet. */
@Preview(name = "Light", widthDp = 400, heightDp = 800)
@Preview(name = "Dark", widthDp = 400, heightDp = 800, uiMode = AndroidUiModes.UI_MODE_NIGHT_YES)
@Preview(name = "200% text", widthDp = 400, heightDp = 800, fontScale = 2f)
@Preview(name = "Expanded", widthDp = 1000, heightDp = 700)
annotation class StackScreenPreview

@Composable
fun PreviewTheme(content: @Composable () -> Unit) {
    StackTheme { Surface(content = content) }
}
