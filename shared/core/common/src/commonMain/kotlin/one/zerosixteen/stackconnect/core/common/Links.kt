package one.zerosixteen.stackconnect.core.common

private val openable = listOf("https:", "http:", "mailto:", "tel:")

/**
 * Whether the app hands this address to another one. Most addresses come from an answer of a server, or from what a
 * stranger wrote: they may not start whatever an app on the device offers under a scheme of its own.
 */
fun isOpenableLink(url: String): Boolean = openable.any { url.startsWith(it, ignoreCase = true) }
