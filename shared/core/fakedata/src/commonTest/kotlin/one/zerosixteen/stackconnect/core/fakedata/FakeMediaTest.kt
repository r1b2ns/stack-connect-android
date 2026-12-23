package one.zerosixteen.stackconnect.core.fakedata

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FakeMediaTest {
    private val screenshot = "https://media.fakedata.example/screenshot/trailhead.png?symbol=map&color=2E7D5B&caption=Plan+a+hike"

    @Test
    fun aScreenshotHasTheShapeItsAddressAsksFor() {
        val png = assertNotNull(FakeMedia.png("$screenshot&width=1290&height=2796"))
        assertEquals("PNG", png.decodeToString(1, 4))
        assertEquals(430 to 932, ByteBuffer.wrap(png, 16, 8).let { it.getInt() to it.getInt() })
        assertContentEquals(png, FakeMedia.png("$screenshot&width=1290&height=2796"))
    }

    @Test
    fun anIconIsASquareAndARealAddressIsLeftAlone() {
        val png = assertNotNull(FakeMedia.png("https://media.fakedata.example/icon/trailhead.png?symbol=map&color=2E7D5B"))
        assertEquals(128 to 128, ByteBuffer.wrap(png, 16, 8).let { it.getInt() to it.getInt() })
        assertNull(FakeMedia.png("https://example.com/icon.png"))
    }
}
