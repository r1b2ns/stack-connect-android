package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.common.StackLog

/** Makes names and values fit Firebase. Something unusable is logged and dropped, never a crash. */
internal object AnalyticsPayload {
    const val MAX_NAME = 40
    const val MAX_TEXT = 100
    const val MAX_PARAMETERS = 25
    const val MAX_PROPERTY_NAME = 24
    const val MAX_PROPERTY_VALUE = 36

    private val log = StackLog.tag("Analytics")
    private val reservedPrefixes = listOf("firebase_", "google_", "ga_")
    private val reservedEvents = setOf(
        "ad_activeview",
        "ad_click",
        "ad_exposure",
        "ad_impression",
        "ad_query",
        "ad_reward",
        "adunit_exposure",
        "app_background",
        "app_clear_data",
        "app_exception",
        "app_remove",
        "app_store_refund",
        "app_store_subscription_cancel",
        "app_store_subscription_convert",
        "app_store_subscription_renew",
        "app_upgrade",
        "app_update",
        "dynamic_link_app_open",
        "dynamic_link_app_update",
        "dynamic_link_first_open",
        "error",
        "first_open",
        "first_visit",
        "in_app_purchase",
        "notification_dismiss",
        "notification_foreground",
        "notification_open",
        "notification_receive",
        "os_update",
        "session_start",
        "session_start_with_rollout",
        "user_engagement",
    )
    private val reservedProperties =
        setOf("first_open_after_install", "first_open_time", "first_visit_time", "last_deep_link_referrer", "user_id")

    fun eventName(raw: String): String? = name(raw, MAX_NAME)?.takeIf { it !in reservedEvents }.orLog("event", raw)

    /** The first [MAX_PARAMETERS] in alphabetical order. Booleans become text: GA4 dimensions are text. */
    fun parameters(raw: Map<String, AnalyticsValue>): Map<String, AnalyticsValue> {
        val result = linkedMapOf<String, AnalyticsValue>()
        for (key in raw.keys.sorted()) {
            val name = name(key, MAX_NAME).orLog("parameter", key)
            val value = raw.getValue(key).fitted()
            when {
                name == null || value == null || name in result -> Unit
                result.size == MAX_PARAMETERS -> log.w { "Dropped parameter $key: over $MAX_PARAMETERS" }
                else -> result[name] = value
            }
        }
        return result
    }

    fun userProperty(name: String, value: String?): Pair<String, String?>? =
        name(name, MAX_PROPERTY_NAME)
            ?.takeIf { it !in reservedProperties }
            .orLog("user property", name)
            ?.let { it to value?.take(MAX_PROPERTY_VALUE) }

    private fun name(raw: String, limit: Int): String? {
        val valid = raw.isNotEmpty() && raw.first().isAsciiLetter() && raw.all { it.isAsciiLetter() || it in '0'..'9' || it == '_' }
        if (!valid || reservedPrefixes.any { raw.lowercase().startsWith(it) }) return null
        return raw.take(limit)
    }

    private fun AnalyticsValue.fitted(): AnalyticsValue? = when (this) {
        is AnalyticsValue.Text -> AnalyticsValue.Text(value.take(MAX_TEXT))
        is AnalyticsValue.Flag -> AnalyticsValue.Text(value.toString())
        is AnalyticsValue.Decimal -> takeIf { value.isFinite() }
        is AnalyticsValue.Integer -> this
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'

    private fun String?.orLog(kind: String, raw: String): String? = also {
        if (it ==
            null
        ) {
            log.w { "Dropped $kind with unusable name $raw" }
        }
    }
}
