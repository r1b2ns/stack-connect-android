package one.zerosixteen.stackconnect.core.common

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinksTest {
    @Test
    fun onlyPagesMailAndPhoneOpen() {
        listOf(
            "https://example.com/a",
            "HTTP://example.com",
            "mailto:dana@example.com",
            "tel:+123",
        ).forEach { assertTrue(isOpenableLink(it), it) }
        listOf(
            "",
            "example.com",
            "stackconnect://home",
            "intent://x#Intent;end",
            "content://a/b",
            "file:///a",
            "javascript:x",
            " https://a",
        ).forEach { assertFalse(isOpenableLink(it), it) }
    }
}
