package one.zerosixteen.stackconnect.feature.accounts

import android.app.Application
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.feature.accounts.platform.DocumentFile
import one.zerosixteen.stackconnect.feature.accounts.platform.SharedExports
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DocumentsTest {
    private val context: Application = RuntimeEnvironment.getApplication()

    @Test
    fun aFileIsReadUpToTheLimit() = runTest {
        val content = ByteArray(40_000) { it.toByte() }
        val uri = Uri.parse("content://files.example/1")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { content.inputStream() }

        assertContentEquals(content, DocumentFile(context, uri).read(limit = 40_000))
        assertNull(DocumentFile(context, uri).read(limit = 39_999))
        assertNull(DocumentFile(context, Uri.parse("file:///nowhere/key.p8")).read(limit = 10))
    }

    @Test
    fun aSharedFileIsGoneAfterAnHour() = runTest {
        val folder = context.cacheDir.resolve("exports").apply { mkdirs() }
        val now = Clock.System.now()
        folder.resolve("old.scexport").run {
            writeText("old")
            setLastModified((now - 1.hours - 1.minutes).toEpochMilliseconds())
        }
        folder.resolve("new.scexport").writeText("new")

        SharedExports(context, Clock.System, Dispatchers.IO).deleteOld()

        assertEquals(listOf("new.scexport"), folder.list().orEmpty().toList())
    }
}
