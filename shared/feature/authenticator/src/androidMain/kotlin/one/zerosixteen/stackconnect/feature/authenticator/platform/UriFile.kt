package one.zerosixteen.stackconnect.feature.authenticator.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.suspendCancellableCoroutine
import one.zerosixteen.stackconnect.core.common.StackLog
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.coroutines.resume

internal fun qrCodeScanner(): BarcodeScanner =
    BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())

/** Reads through the permission that the picker gave: nothing is copied. */
internal class UriFile(private val context: Context, private val uri: Uri) : PickedFile {
    private val log = StackLog.tag("Authenticator")

    override suspend fun read(limit: Int): ByteArray? = reading {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val content = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            var count = stream.read(buffer)
            while (count >= 0 && content.size() <= limit) {
                content.write(buffer, 0, count)
                count = stream.read(buffer)
            }
            content.toByteArray().takeIf { it.size <= limit }
        }
    }

    override suspend fun qrCodes(): List<String> {
        val picture = reading(::picture) ?: return emptyList()
        val scanner = qrCodeScanner()
        return try {
            suspendCancellableCoroutine { continuation ->
                scanner
                    .process(InputImage.fromBitmap(picture, rotation()))
                    .addOnSuccessListener { found -> continuation.resume(found.mapNotNull { it.rawValue }) }
                    .addOnFailureListener {
                        log.w { "The picture could not be searched: ${it::class.simpleName}" }
                        continuation.resume(emptyList())
                    }
            }
        } finally {
            scanner.close()
            picture.recycle()
        }
    }

    private fun picture(): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        val longest = maxOf(size.outWidth, size.outHeight)
        if (longest <= 0) return null
        val options = BitmapFactory.Options().apply {
            // Powers of two only: the first that is small enough.
            inSampleSize = 1
            while (longest / inSampleSize > MAX_SIDE) inSampleSize *= 2
        }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun rotation(): Int = reading {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees }
    } ?: 0

    /** `null` when the file is gone, cannot be read or does not fit in memory. Its name stays out of the log. */
    private inline fun <T> reading(block: () -> T?): T? = try {
        block()
    } catch (error: IOException) {
        failed(error)
    } catch (error: SecurityException) {
        failed(error)
    } catch (error: IllegalArgumentException) {
        failed(error)
    } catch (error: OutOfMemoryError) {
        failed(error)
    }

    private fun failed(error: Throwable): Nothing? {
        log.w { "The chosen file could not be read: ${error::class.simpleName}" }
        return null
    }

    private companion object {
        const val MAX_SIDE = 3_000
        const val BUFFER_BYTES = 16 * 1024
    }
}
