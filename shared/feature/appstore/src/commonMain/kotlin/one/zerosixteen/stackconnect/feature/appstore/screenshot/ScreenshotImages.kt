package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.error
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.image_unavailable
import one.zerosixteen.stackconnect.core.resources.loading
import org.jetbrains.compose.resources.stringResource

/** A small one, cropped to its place. */
@Composable
internal fun ScreenshotThumbnail(url: String?, contentDescription: String?, modifier: Modifier = Modifier) =
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        StackIcon(StackIcons.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (url != null) AsyncImage(url, contentDescription, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }

/** The whole of it, with what to do while it loads and when it cannot. */
@Composable
internal fun ScreenshotImage(url: String?, contentDescription: String, modifier: Modifier = Modifier) = SubcomposeAsyncImage(
    url,
    contentDescription,
    modifier,
    contentScale = ContentScale.Fit,
    loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { StackProgress(stringResource(Res.string.loading)) } },
    error = {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StackIcon(StackIcons.BrokenImage, contentDescription = null)
            Text(stringResource(Res.string.image_unavailable), style = MaterialTheme.typography.bodyMedium)
        }
    },
)
