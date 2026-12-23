package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.designsystem.icon.ProjectTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProjectTile
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.koinInject

/** The tile of a project, wherever one shows. While a photo loads, or without its file, it is the default one. */
@Composable
fun ProjectLookTile(look: ProjectLook, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val color = look.color.tileColor
    val tile = when (val content = look.content) {
        is ProjectLook.Content.Initials -> {
            ProjectTile.Initials(content.text, color)
        }

        is ProjectLook.Content.Symbol -> {
            ProjectTile.Symbol(content.name, color)
        }

        is ProjectLook.Content.App -> {
            ProjectTile.App(content.iconUrl)
        }

        is ProjectLook.Content.Photo -> {
            storedPhoto(content.fileName)?.let(ProjectTile::Photo) ?: ProjectTile.Symbol(ProjectLook.DEFAULT_SYMBOL, color)
        }
    }
    StackProjectTile(tile, modifier, size)
}

@Composable
private fun storedPhoto(fileName: String): ImageBitmap? {
    val photos = koinInject<ProjectPhotoStore>()
    val photo by produceState<ImageBitmap?>(null, fileName) { value = photos.read(fileName)?.let { decodePhoto(it) } }
    return photo
}

/** `null` when it is not a picture. */
suspend fun decodePhoto(bytes: ByteArray): ImageBitmap? = withContext(Dispatchers.Default) {
    // The decoders of the platforms do not agree on what they throw.
    @Suppress("TooGenericExceptionCaught")
    try {
        bytes.decodeToImageBitmap()
    } catch (_: Exception) {
        null
    }
}

/** Orange until the user picks one. */
val StackProjectColor?.tileColor: Color
    get() = when (this) {
        StackProjectColor.BLUE -> TileColors.blue
        StackProjectColor.GREEN -> TileColors.green
        StackProjectColor.ORANGE, null -> TileColors.orange
        StackProjectColor.PURPLE -> TileColors.purple
        StackProjectColor.PINK -> TileColors.pink
        StackProjectColor.GRAY -> TileColors.gray
    }
