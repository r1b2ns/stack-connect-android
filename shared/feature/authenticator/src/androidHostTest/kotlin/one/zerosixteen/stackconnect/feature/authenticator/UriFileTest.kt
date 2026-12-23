package one.zerosixteen.stackconnect.feature.authenticator

import android.app.Application
import android.net.Uri
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.feature.authenticator.platform.UriFile
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UriFileTest {
    private val context: Application = RuntimeEnvironment.getApplication()

    private fun file(content: ByteArray): UriFile {
        val uri = Uri.parse("content://files.example/1")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { content.inputStream() }
        return UriFile(context, uri)
    }

    @Test
    fun aFileIsReadUpToTheLimit() = runTest {
        val content = ByteArray(40_000) { it.toByte() }

        assertContentEquals(content, file(content).read(limit = 40_000))
        assertNull(file(content).read(limit = 39_999))
    }

    @Test
    fun aFileThatIsGoneIsNotRead() = runTest {
        assertNull(UriFile(context, Uri.parse("file:///nowhere/export.json")).read(limit = 10))
    }
}
