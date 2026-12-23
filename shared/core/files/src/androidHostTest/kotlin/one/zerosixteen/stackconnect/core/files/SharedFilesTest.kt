package one.zerosixteen.stackconnect.core.files

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.testing.FixedClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

@RunWith(RobolectricTestRunner::class)
class SharedFilesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clock = FixedClock()
    private val files = SharedFiles(context, clock, Dispatchers.Unconfined)
    private val folder = context.cacheDir.resolve("shared")

    private fun file(name: String) = OutgoingFile(name, byteArrayOf(1, 2, 3), FileType.BACKUP)

    @Test
    fun anotherAppReadsTheFileByItsAddress() = runTest {
        val shared = DocumentFile(context, assertNotNull(files.put(file("a.scbackup"))))
        assertEquals("a.scbackup", shared.name())
        assertContentEquals(byteArrayOf(1, 2, 3), shared.read(limit = 3))
        assertNull(shared.read(limit = 2), "Larger than what the caller can take")
    }

    @Test
    fun filesGoAfterAnHour() = runTest {
        folder.mkdirs()
        mapOf("old.scbackup" to clock.now() - 2.hours, "new.scbackup" to clock.now()).forEach { (name, at) ->
            folder.resolve(name).run {
                writeBytes(byteArrayOf(1))
                setLastModified(at.toEpochMilliseconds())
            }
        }
        files.deleteOld()
        assertEquals(listOf("new.scbackup"), folder.list().orEmpty().toList())
    }

    @Test
    fun aFileThatIsGoneReadsAsNothing() = runTest {
        val gone = DocumentFile(context, Uri.fromFile(folder.resolve("gone.scbackup")))
        assertEquals("gone.scbackup", gone.name())
        assertNull(gone.read(limit = 10))
    }
}
