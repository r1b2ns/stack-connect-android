package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.ui.platform.UriHandler
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.isOpenableLink

/** Opens pages, mail and phone numbers, and nothing else. A device where no app takes them is no reason to crash. */
internal class LinkHandler(private val system: UriHandler) : UriHandler {
    private val log = StackLog.tag("Links")

    override fun openUri(uri: String) {
        val _ = open(uri)
    }

    // What these errors say quotes the address.
    fun open(url: String): Boolean = try {
        isOpenableLink(url).also { if (it) system.openUri(url) else log.w { "An address of another kind was not opened" } }
    } catch (error: IllegalArgumentException) {
        failed(error)
    } catch (error: SecurityException) {
        failed(error)
    }

    private fun failed(error: Exception): Boolean {
        log.w { "No app opened the address: ${error::class.simpleName}" }
        return false
    }
}

/** Whether something could open the address, for a screen that says so when not. */
fun UriHandler.opens(url: String): Boolean = if (this is LinkHandler) open(url) else runCatching { openUri(url) }.isSuccess
