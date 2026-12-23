package one.zerosixteen.stackconnect.feature.projects.platform

import androidx.compose.runtime.Composable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.files.rememberFilePicker
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

@Composable
internal actual fun rememberPhotoSources(onChosen: (ChosenPhoto) -> Unit, onDenied: () -> Unit): PhotoSources {
    val choose = rememberFilePicker { file ->
        onChosen { withContext(Dispatchers.IO) { file.read(MAX_FILE)?.let(::squarePhoto) } }
    }
    return PhotoSources(choose, take = null)
}

private const val MAX_FILE = 50_000_000

/** `null` when it is no picture. */
internal fun squarePhoto(bytes: ByteArray): ByteArray? = try {
    ImageIO.read(bytes.inputStream())?.let { source ->
        val side = minOf(source.width, source.height)
        val target = minOf(side, MAX_PHOTO_SIDE)
        val square = source.getSubimage((source.width - side) / 2, (source.height - side) / 2, side, side)
        val photo = BufferedImage(target, target, BufferedImage.TYPE_INT_RGB)
        val graphics = photo.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        graphics.drawImage(square, 0, 0, target, target, null)
        graphics.dispose()
        photo.toJpeg()
    }
} catch (_: IOException) {
    null
}

private fun BufferedImage.toJpeg(): ByteArray {
    val output = ByteArrayOutputStream()
    val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
    val parameters = writer.defaultWriteParam.apply {
        compressionMode = ImageWriteParam.MODE_EXPLICIT
        compressionQuality = PHOTO_QUALITY / 100f
    }
    ImageIO.createImageOutputStream(output).use {
        writer.output = it
        writer.write(null, IIOImage(this, null, null), parameters)
    }
    writer.dispose()
    return output.toByteArray()
}
