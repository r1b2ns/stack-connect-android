package one.zerosixteen.stackconnect.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.issuerColor
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.with
import org.jetbrains.compose.resources.DrawableResource

/** The outline of every app icon and tile: corners of 22.5% of the side. */
val TileShape: Shape = RoundedCornerShape(percent = 22)

/** A white icon on a colored square: the leading element of navigation rows. Decorative, the row says what it is. */
@Composable
fun StackIconTile(icon: DrawableResource, color: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val side = size.scaledWithText()
    Box(modifier.size(side).background(color, TileShape), contentAlignment = Alignment.Center) {
        StackIcon(icon, contentDescription = null, size = side * GLYPH_RATIO, tint = contentColorOn(color))
    }
}

/** One or two letters on a colored square, for something with a name and a color but no image. */
@Composable
fun StackMonogramTile(text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp, shape: Shape = TileShape) {
    val side = size.scaledWithText()
    Box(
        modifier.size(side).background(color, shape).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) { Letters(text, side, contentColorOn(color)) }
}

/** The mark of a store or a code host. [isDecorative] when its name is written next to it. */
@Composable
fun StackProviderTile(provider: ProviderType, modifier: Modifier = Modifier, size: Dp = 32.dp, isDecorative: Boolean = true) {
    val style = provider.style
    val semantics = if (isDecorative) modifier else modifier.clearAndSetSemantics { contentDescription = style.name }
    when (val mark = style.mark) {
        is ProviderMark.Glyph -> StackIconTile(mark.icon, style.color, semantics, size)
        is ProviderMark.Letters -> Box(semantics) { StackMonogramTile(mark.text, style.color, size = size) }
    }
}

/** The initial of a service of the authenticator on its color. */
@Composable
fun StackIssuerTile(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    StackMonogramTile(
        name
            .trim()
            .take(1)
            .uppercase()
            .ifEmpty { "?" },
        issuerColor(name),
        modifier,
        size,
    )
}

/** A person: their initials, or a generic figure without a name. */
@Composable
fun StackAvatar(initials: String, modifier: Modifier = Modifier, size: Dp = 40.dp, imageUrl: String? = null) {
    val side = size.scaledWithText()
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .size(side)
            .clip(CircleShape)
            .background(scheme.secondaryContainer)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        if (initials.isBlank()) {
            StackIcon(StackIcons.PersonFilled, contentDescription = null, size = side * GLYPH_RATIO, tint = scheme.onSecondaryContainer)
        } else {
            Letters(initials.take(2).uppercase(), side, scheme.onSecondaryContainer)
        }
        if (imageUrl !=
            null
        ) {
            AsyncImage(imageUrl, contentDescription = null, modifier = Modifier.size(side), contentScale = ContentScale.Crop)
        }
    }
}

/** An app's icon from its store. A placeholder shows while it loads and when it cannot be loaded. */
@Composable
fun StackAppIcon(url: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val side = size.scaledWithText()
    val scheme = MaterialTheme.colorScheme
    var attempt by remember(url) { mutableStateOf(0) }
    var isFailed by remember(url, attempt) { mutableStateOf(false) }
    if (isFailed && attempt < ICON_RETRIES) {
        LaunchedEffect(url, attempt) {
            delay(ICON_RETRY_MILLIS)
            attempt++
        }
    }
    Box(
        modifier
            .size(side)
            .clip(TileShape)
            .background(scheme.surfaceContainerHighest)
            .border(1.dp, scheme.outlineVariant, TileShape),
        contentAlignment = Alignment.Center,
    ) {
        StackIcon(StackIcons.AppsFilled, contentDescription = null, size = side * GLYPH_RATIO, tint = scheme.onSurfaceVariant)
        if (url != null) {
            val context = LocalPlatformContext.current
            val request = remember(url, attempt) {
                ImageRequest
                    .Builder(context)
                    .data(url)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.size(side),
                onState = { if (it is AsyncImagePainter.State.Error) isFailed = true },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** What the tile of a project shows. */
sealed interface ProjectTile {
    data class Initials(val text: String, val color: Color) : ProjectTile

    /** [name] is the symbol name of iOS (`StackProjectIcon.Symbol`). */
    data class Symbol(val name: String, val color: Color) : ProjectTile

    data class Photo(val image: ImageBitmap) : ProjectTile

    data class App(val iconUrl: String?) : ProjectTile
}

@Composable
fun StackProjectTile(tile: ProjectTile, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    when (tile) {
        is ProjectTile.Initials -> StackMonogramTile(tile.text, tile.color, modifier, size)

        is ProjectTile.Symbol -> StackIconTile(iconForSfSymbol(tile.name) ?: StackIcons.LayersFilled, tile.color, modifier, size)

        is ProjectTile.App -> StackAppIcon(tile.iconUrl, modifier, size)

        is ProjectTile.Photo -> Image(
            bitmap = tile.image,
            contentDescription = null,
            modifier = modifier.size(size.scaledWithText()).clip(TileShape),
            contentScale = ContentScale.Crop,
        )
    }
}

/** White, or black on the few light colors a user or a service can pick. For an icon or large letters: at least 3:1. */
fun contentColorOn(color: Color): Color = if (color.luminance() > LIGHT_COLOR) Color.Black else Color.White

/** The same for small text: at least 4.5:1. */
fun textColorOn(color: Color): Color = if (color.luminance() > DARKEST_FOR_BLACK_TEXT) Color.Black else Color.White

/** White on this luminance is exactly 4.5:1. */
private const val DARKEST_FOR_BLACK_TEXT = 0.1833f

/** The letters are part of a drawing: they follow the size of the tile, not the size of the text. */
@Composable
private fun Letters(text: String, side: Dp, color: Color) {
    val fontSize = with(LocalDensity.current) { (side * LETTERS_RATIO).toSp() }
    Text(
        text = text,
        color = color,
        maxLines = 1,
        style = TextStyle(
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        ),
    )
}

private const val GLYPH_RATIO = 0.6f
private const val LETTERS_RATIO = 0.38f
private const val LIGHT_COLOR = 0.3f
private const val ICON_RETRIES = 2
private const val ICON_RETRY_MILLIS = 400L
