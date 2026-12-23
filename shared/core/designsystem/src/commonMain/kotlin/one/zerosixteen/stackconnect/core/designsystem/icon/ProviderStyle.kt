package one.zerosixteen.stackconnect.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.ProviderType
import org.jetbrains.compose.resources.DrawableResource

/** How a store or a code host looks. Names are product names: never translated. */
sealed interface ProviderMark {
    data class Glyph(val icon: DrawableResource) : ProviderMark

    /** Two letters: the logos of the code hosts are trademarks. */
    data class Letters(val text: String) : ProviderMark
}

data class ProviderStyle(val name: String, val color: Color, val mark: ProviderMark)

val ProviderType.style: ProviderStyle
    get() = when (this) {
        ProviderType.APPLE -> {
            ProviderStyle("App Store Connect", TileColors.blue, ProviderMark.Glyph(StackIcons.AppsFilled))
        }

        ProviderType.GOOGLE_PLAY -> {
            ProviderStyle("Google Play", TileColors.green, ProviderMark.Glyph(StackIcons.PlayArrowFilled))
        }

        ProviderType.FIREBASE -> {
            ProviderStyle("Firebase", TileColors.orange, ProviderMark.Glyph(StackIcons.LocalFireDepartmentFilled))
        }

        ProviderType.GITHUB -> {
            ProviderStyle("GitHub", Color(0xFF24292E), ProviderMark.Letters("GH"))
        }

        ProviderType.GITLAB -> {
            ProviderStyle("GitLab", Color(0xFFE34226), ProviderMark.Letters("GL"))
        }

        ProviderType.AZURE_DEV_OPS -> {
            ProviderStyle("Azure DevOps", Color(0xFF0078D6), ProviderMark.Letters("Az"))
        }

        ProviderType.UNKNOWN -> {
            ProviderStyle("", TileColors.gray, ProviderMark.Glyph(StackIcons.QuestionMark))
        }
    }
