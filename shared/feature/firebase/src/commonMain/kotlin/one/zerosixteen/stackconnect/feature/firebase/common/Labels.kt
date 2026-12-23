package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.FirebaseProjectStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.android
import one.zerosixteen.stackconnect.core.resources.android_firebase_web
import one.zerosixteen.stackconnect.core.resources.deleted
import one.zerosixteen.stackconnect.core.resources.ios
import org.jetbrains.compose.resources.DrawableResource

internal val FirebaseAppPlatform.title: UiText
    get() = when (this) {
        FirebaseAppPlatform.IOS -> UiText.of(Res.string.ios)
        FirebaseAppPlatform.ANDROID -> UiText.of(Res.string.android)
        FirebaseAppPlatform.WEB -> UiText.of(Res.string.android_firebase_web)
        FirebaseAppPlatform.UNKNOWN -> UiText.Plain(MISSING)
    }

internal val FirebaseAppPlatform.icon: DrawableResource
    get() = when (this) {
        FirebaseAppPlatform.IOS -> StackIcons.Smartphone
        FirebaseAppPlatform.ANDROID -> StackIcons.BrandAndroid
        FirebaseAppPlatform.WEB -> StackIcons.Language
        FirebaseAppPlatform.UNKNOWN -> StackIcons.QuestionMark
    }

private val FirebaseAppPlatform.color: Color
    get() = when (this) {
        FirebaseAppPlatform.IOS -> TileColors.blue
        FirebaseAppPlatform.ANDROID -> TileColors.green
        FirebaseAppPlatform.WEB -> TileColors.purple
        FirebaseAppPlatform.UNKNOWN -> TileColors.gray
    }

@Composable
internal fun PlatformTile(platform: FirebaseAppPlatform, modifier: Modifier = Modifier) =
    StackIconTile(platform.icon, platform.color, modifier, TILE)

/** `null` when Google did not say: there is nothing to show then. */
internal val FirebaseProjectStatus.label: StatusLabel?
    get() = when (this) {
        FirebaseProjectStatus.ACTIVE -> StatusLabel(UiText.of(Res.string.active), StatusTone.SUCCESS)
        FirebaseProjectStatus.DELETED -> StatusLabel(UiText.of(Res.string.deleted), StatusTone.ERROR)
        FirebaseProjectStatus.UNKNOWN -> null
    }

internal val TILE = 40.dp
