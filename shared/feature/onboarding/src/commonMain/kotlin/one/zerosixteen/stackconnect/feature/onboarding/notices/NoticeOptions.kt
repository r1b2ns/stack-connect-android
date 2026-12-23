package one.zerosixteen.stackconnect.feature.onboarding.notices

import one.zerosixteen.stackconnect.feature.onboarding.support.SupportKind

/**
 * How a debug launch changes the notices. The app binds another one over it.
 *
 * @param isDemo the demo never asks for support
 * @param forcedSupportSheet shows this one at once and remembers nothing of it
 */
data class NoticeOptions(val isDemo: Boolean = false, val forcedSupportSheet: SupportKind? = null)
