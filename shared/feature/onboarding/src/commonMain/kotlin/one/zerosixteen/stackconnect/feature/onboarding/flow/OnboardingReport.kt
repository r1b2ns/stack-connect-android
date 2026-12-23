package one.zerosixteen.stackconnect.feature.onboarding.flow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.awayBucket
import one.zerosixteen.stackconnect.core.analytics.durationBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsStepExit
import one.zerosixteen.stackconnect.core.analytics.stepSeconds
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.ServiceCategory
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** Where an onboarding is, kept while it runs: the next launch reports one that never ended. */
@Serializable
internal data class OnboardingSession(
    val step: String,
    val stepEnteredAt: Long,
    val startedAt: Long,
    val lastSeenAt: Long,
    val wasBackgrounded: Boolean = false,
)

/** @param entry how this onboarding started. [value] goes to analytics */
internal enum class OnboardingEntry(val value: String) { FIRST_LAUNCH("first_launch"), RESET("reset"), RESUMED("resumed") }

/** The analytics of the onboarding: where the user is, for how long, and how each step is left. */
internal class OnboardingReport(
    private val analytics: AnalyticsTracker,
    private val preferences: PreferenceStore,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private var step: OnboardingStep = OnboardingStep.Welcome(1)
    private var stepIndex = 0
    private var stepEnteredAt = clock.now()
    private var startedAt = clock.now()
    private var leftAt: Instant? = null
    private var isOver = false

    /** Of an onboarding that never ended. */
    suspend fun takeEarlier(): OnboardingSession? {
        val text = preferences.get(PreferenceKeys.onboardingSession).ifEmpty { return null }
        preferences.remove(PreferenceKeys.onboardingSession)
        return try {
            StackJson.decodeFromString<OnboardingSession>(text)
        } catch (error: SerializationException) {
            StackLog.tag("Onboarding").w(error) { "The session of the last onboarding could not be read" }
            null
        }
    }

    fun abandoned(session: OnboardingSession) {
        val stepTime = (session.lastSeenAt - session.stepEnteredAt).coerceAtLeast(0).milliseconds
        val total = (session.lastSeenAt - session.startedAt).coerceAtLeast(0).milliseconds
        val since = clock.now() - Instant.fromEpochMilliseconds(session.lastSeenAt)
        action(
            AnalyticsAction.ONBOARDING_ABANDONED,
            screen = null,
            details = mapOf(
                AnalyticsParameterKey.LAST_STEP to session.step.analytics,
                AnalyticsParameterKey.LAST_STEP_DURATION_BUCKET to durationBucket(stepTime).value.analytics,
                AnalyticsParameterKey.TOTAL_DURATION_BUCKET to durationBucket(total).value.analytics,
                AnalyticsParameterKey.STEP_DURATION_SECONDS to stepSeconds(stepTime).analytics,
                AnalyticsParameterKey.TOTAL_DURATION_SECONDS to stepSeconds(total).analytics,
                AnalyticsParameterKey.WAS_BACKGROUNDED to session.wasBackgrounded.analytics,
                AnalyticsParameterKey.SINCE_BUCKET to awayBucket(since.coerceAtLeast(Duration.ZERO)).value.analytics,
            ),
        )
    }

    /** @param earlier the session this one goes on with, after the system closed the app */
    fun started(state: OnboardingUiState, entry: OnboardingEntry, earlier: OnboardingSession? = null) {
        startedAt = earlier?.let { Instant.fromEpochMilliseconds(it.startedAt) } ?: clock.now()
        step = state.step
        if (earlier == null) {
            action(
                AnalyticsAction.ONBOARDING_STARTED,
                screen = null,
                details = mapOf(
                    AnalyticsParameterKey.ENTRY to entry.value.analytics,
                    AnalyticsParameterKey.OFFERS_PUSH to state.offersPush.analytics,
                    AnalyticsParameterKey.OFFERS_APP_LOCK to state.offersAppLock.analytics,
                    AnalyticsParameterKey.CONNECT_STEPS to state.connectSteps.size.analytics,
                ),
            )
        }
        entered(state)
    }

    /** The step of [state] shows. */
    fun entered(state: OnboardingUiState, isSwipe: Boolean = false) {
        step = state.step
        stepIndex++
        resumeStep()
        viewed(state, if (isSwipe) mapOf(AnalyticsParameterKey.SOURCE to "swipe".analytics) else emptyMap())
    }

    /** The step is in front again: its time starts over. */
    fun resumeStep() {
        stepEnteredAt = clock.now()
        save()
    }

    /** The push pages count their own. */
    fun viewed(state: OnboardingUiState, details: Map<String, AnalyticsValue> = emptyMap()) {
        if (isOver || step == OnboardingStep.Push) return
        analytics.track(AnalyticsEvent.screenView(step.screen, step.details + connectDetails(state) + details))
    }

    private fun connectDetails(state: OnboardingUiState): Map<String, AnalyticsValue> {
        val category = (step as? OnboardingStep.Connect)?.category ?: return emptyMap()
        return mapOf(
            AnalyticsParameterKey.PROVIDERS to
                state.providers[category]
                    .orEmpty()
                    .joinToString(",") { it.analyticsValue }
                    .analytics,
            AnalyticsParameterKey.ACCOUNT_COUNT to state.accountsOf(category).size.analytics,
        )
    }

    fun left(exit: AnalyticsStepExit) {
        if (isOver || step == OnboardingStep.Push) return
        val details = step.details + mapOf(
            AnalyticsParameterKey.EXIT to exit.value.analytics,
            AnalyticsParameterKey.STEP_INDEX to stepIndex.analytics,
            AnalyticsParameterKey.STEP_DURATION_SECONDS to stepSeconds(clock.now() - stepEnteredAt).analytics,
        )
        action(AnalyticsAction.ONBOARDING_STEP_EXIT, details = details)
    }

    fun tap(button: AnalyticsButton, vararg details: Pair<String, AnalyticsValue>) {
        if (!isOver) analytics.track(AnalyticsEvent.buttonTap(button, step.screen, details.toMap()))
    }

    fun action(
        action: AnalyticsAction,
        screen: AnalyticsScreen? = step.screen,
        result: AnalyticsResult? = null,
        details: Map<String, AnalyticsValue> = emptyMap(),
    ) {
        if (!isOver) analytics.track(AnalyticsEvent.action(action, result, screen, details))
    }

    fun errorShown(category: AnalyticsErrorCategory, vararg details: Pair<String, AnalyticsValue>) {
        if (isOver) return
        analytics.track(AnalyticsEvent.errorShown(AnalyticsErrorPresentation.INLINE, category, step.screen, details.toMap()))
    }

    fun onBackground(isInWizard: Boolean) {
        if (isOver || leftAt != null) return
        val now = clock.now()
        leftAt = now
        action(
            AnalyticsAction.ONBOARDING_BACKGROUNDED,
            details = mapOf(
                AnalyticsParameterKey.STEP to step.screen.value.analytics,
                AnalyticsParameterKey.STEP_DURATION_SECONDS to stepSeconds(now - stepEnteredAt).analytics,
                AnalyticsParameterKey.TOTAL_DURATION_SECONDS to stepSeconds(now - startedAt).analytics,
                AnalyticsParameterKey.IN_WIZARD to isInWizard.analytics,
            ),
        )
        save()
    }

    fun onForeground() {
        val since = leftAt ?: return
        leftAt = null
        val away = (clock.now() - since).coerceAtLeast(Duration.ZERO)
        action(
            AnalyticsAction.ONBOARDING_RESUMED,
            details = mapOf(
                AnalyticsParameterKey.STEP to step.screen.value.analytics,
                AnalyticsParameterKey.AWAY_BUCKET to awayBucket(away).value.analytics,
            ),
        )
        save()
    }

    /** The last event: nothing is counted after it. */
    fun completed(state: OnboardingUiState, end: OnboardingEnd, hasAppLock: Boolean, push: OnboardingPushResult?) {
        left(AnalyticsStepExit.COMPLETED)
        action(
            AnalyticsAction.ONBOARDING_COMPLETED,
            screen = null,
            details = mapOf(
                AnalyticsParameterKey.RESULT to end.value.analytics,
                AnalyticsParameterKey.PROFILE to (state.profile?.raw ?: "none").analytics,
                AnalyticsParameterKey.COUNT to state.accounts.size.analytics,
                AnalyticsParameterKey.PROJECT_COUNT to state.createdProjects.size.analytics,
                AnalyticsParameterKey.APP_LOCK to hasAppLock.analytics,
                AnalyticsParameterKey.PUSH to (push ?: OnboardingPushResult.SKIPPED).value.analytics,
            ),
        )
        analytics.track(AnalyticsEvent.screenView(AnalyticsScreen.HOME, mapOf(AnalyticsParameterKey.SOURCE to "onboarding".analytics)))
        isOver = true
    }

    private fun save() {
        if (isOver) return
        val session = OnboardingSession(
            step.screen.value,
            stepEnteredAt.toEpochMilliseconds(),
            startedAt.toEpochMilliseconds(),
            clock.now().toEpochMilliseconds(),
            wasBackgrounded = leftAt != null,
        )
        scope.launch { if (!isOver) preferences.set(PreferenceKeys.onboardingSession, StackJson.encodeToString(session)) }
    }
}

private val OnboardingStep.details: Map<String, AnalyticsValue>
    get() = when (this) {
        is OnboardingStep.Welcome -> mapOf(AnalyticsParameterKey.PAGE to page.analytics)
        is OnboardingStep.Connect -> mapOf(AnalyticsParameterKey.CATEGORY to category.analyticsValue.analytics)
        is OnboardingStep.GroupItems -> mapOf(AnalyticsParameterKey.KIND to group.value.analytics)
        else -> emptyMap()
    }

internal val ServiceCategory.analyticsValue: String get() = name.lowercase()

internal val ProviderType.analyticsValue: String
    get() = when (this) {
        ProviderType.APPLE -> "app_store_connect"
        ProviderType.GOOGLE_PLAY -> "google_play"
        ProviderType.FIREBASE -> "firebase"
        ProviderType.GITHUB -> "github"
        ProviderType.GITLAB -> "gitlab"
        ProviderType.AZURE_DEV_OPS -> "azure_devops"
        ProviderType.UNKNOWN -> "unknown"
    }
