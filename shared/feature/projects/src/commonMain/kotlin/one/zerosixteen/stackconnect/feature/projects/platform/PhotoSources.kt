package one.zerosixteen.stackconnect.feature.projects.platform

import androidx.compose.runtime.Composable

/** Reads the photo that was chosen: the square in its middle, not larger than [MAX_PHOTO_SIDE], as a JPEG. `null`: it cannot be used. */
internal fun interface ChosenPhoto {
    suspend fun read(): ByteArray?
}

internal const val MAX_PHOTO_SIDE = 512
internal const val PHOTO_QUALITY = 85

/** @param take `null` without a camera */
internal class PhotoSources(val choose: () -> Unit, val take: (() -> Unit)?)

/** @param onDenied the user does not let the app use the camera */
@Composable
internal expect fun rememberPhotoSources(onChosen: (ChosenPhoto) -> Unit, onDenied: () -> Unit): PhotoSources
