package one.zerosixteen.stackconnect.core.navigation

/**
 * The links of notifications, widgets, shortcuts and store pages, the same as on iOS: `stackconnect://<host>/<id>…`.
 * Any app can send one, so an id is only a question to the database, never an order.
 */
sealed class DeepLink(private val host: String, private vararg val segments: String) {
    data object Home : DeepLink("home")

    data object Today : DeepLink("today")

    data object Reviews : DeepLink("reviews")

    data object NetworkAudit : DeepLink("network-audit")

    data object TestFlight : DeepLink("testflight")

    data object RemoteConfig : DeepLink("remote-config")

    data object Certificates : DeepLink("certificates")

    /** Only on Android, for the shortcut of the launcher. */
    data object NewProject : DeepLink("new-project")

    data class App(val accountId: String, val appId: String) : DeepLink("app", accountId, appId)

    data class Review(val accountId: String, val appId: String, val reviewId: String) : DeepLink("review", accountId, appId, reviewId)

    data class Reimport(val accountId: String) : DeepLink("reimport", accountId)

    data class AnalyticsDashboard(val accountId: String, val projectId: String) : DeepLink("analytics", accountId, projectId)

    data class Delivery(val accountId: String, val repositoryId: String, val runId: String) :
        DeepLink("delivery", accountId, repositoryId, runId)

    data class PipelineRun(val accountId: String, val repositoryId: String, val runId: String) :
        DeepLink("run", accountId, repositoryId, runId)

    data class PullRequest(val accountId: String, val repositoryId: String, val number: Int) :
        DeepLink("pull-request", accountId, repositoryId, number.toString())

    data class Repository(val accountId: String, val repositoryId: String) : DeepLink("repository", accountId, repositoryId)

    data class Revenue(val accountId: String, val appId: String) : DeepLink("revenue", accountId, appId)

    data object PushSubscriptionManage : DeepLink("push-subscription", "manage")

    data object PushSubscriptionSubscribe : DeepLink("push-subscription", "subscribe")

    val url: String get() = "$SCHEME://$host" + segments.joinToString("") { "/" + encode(it) }

    companion object {
        const val SCHEME = "stackconnect"

        /** Far more than any link of the app. Another app may send a much longer one. */
        private const val MAX_LENGTH = 4_096

        /** `null` for a link the app does not know: it opens the app and nothing else. */
        fun parse(url: String): DeepLink? {
            if (url.length > MAX_LENGTH || !url.startsWith("$SCHEME://")) return null
            val path = url.removePrefix("$SCHEME://").substringBefore('#').substringBefore('?')
            val parts = path.split('/').filter { it.isNotEmpty() }
            val host = parts.firstOrNull() ?: return null
            return entryPoint(host) ?: withIds(host, parts.drop(1).map(::decode))
        }

        private fun entryPoint(host: String): DeepLink? = when (host) {
            "home" -> Home
            "today" -> Today
            "reviews" -> Reviews
            "network-audit" -> NetworkAudit
            "testflight" -> TestFlight
            "remote-config" -> RemoteConfig
            "certificates" -> Certificates
            "new-project" -> NewProject
            else -> null
        }

        private fun withIds(host: String, ids: List<String>): DeepLink? = when {
            host == "push-subscription" -> when (ids.singleOrNull()) {
                "manage" -> PushSubscriptionManage
                "subscribe" -> PushSubscriptionSubscribe
                else -> null
            }

            host == "reimport" && ids.isNotEmpty() -> Reimport(ids[0])

            ids.size < 2 -> null

            host == "app" -> App(ids[0], ids[1])

            host == "analytics" -> AnalyticsDashboard(ids[0], ids[1])

            host == "repository" -> Repository(ids[0], ids[1])

            host == "revenue" -> Revenue(ids[0], ids[1])

            else -> withThreeIds(host, ids)
        }

        private fun withThreeIds(host: String, ids: List<String>): DeepLink? = when {
            ids.size < 3 -> null
            host == "review" -> Review(ids[0], ids[1], ids[2])
            host == "delivery" -> Delivery(ids[0], ids[1], ids[2])
            host == "run" -> PipelineRun(ids[0], ids[1], ids[2])
            host == "pull-request" -> ids[2].toIntOrNull()?.takeIf { it > 0 }?.let { PullRequest(ids[0], ids[1], it) }
            else -> null
        }

        /** Everything but ASCII letters and digits, as the relay does. */
        private fun encode(text: String): String = text.encodeToByteArray().joinToString("") { byte ->
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9') {
                char.toString()
            } else {
                "%" + code.toString(16).uppercase().padStart(2, '0')
            }
        }

        private fun decode(text: String): String {
            val bytes = mutableListOf<Byte>()
            var index = 0
            while (index < text.length) {
                val code = if (text[index] == '%') {
                    text
                        .drop(index + 1)
                        .take(2)
                        .takeIf { it.length == 2 }
                        ?.toIntOrNull(16)
                } else {
                    null
                }
                if (code == null) {
                    bytes += text[index].toString().encodeToByteArray().asList()
                    index++
                } else {
                    bytes += code.toByte()
                    index += 3
                }
            }
            return bytes.toByteArray().decodeToString()
        }
    }
}
