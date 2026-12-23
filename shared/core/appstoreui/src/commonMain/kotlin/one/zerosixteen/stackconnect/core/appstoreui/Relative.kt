package one.zerosixteen.stackconnect.core.appstoreui

import kotlin.time.Instant

/** "5 minutes ago", in the language of the app. */
expect fun Instant.ago(now: Instant): String

/** `1.2K`, in the way of the locale. */
expect fun Long.compact(): String
