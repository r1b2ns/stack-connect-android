package one.zerosixteen.stackconnect.feature.now.common

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowGroup
import one.zerosixteen.stackconnect.core.now.NowMetric
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.NowSection
import one.zerosixteen.stackconnect.core.now.NowSource
import one.zerosixteen.stackconnect.core.now.NowWidget
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.RunCounts
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Made up, for the previews. */
internal object PreviewNow {
    val now: Instant = Instant.parse("2026-12-20T15:00:00Z")
    val store = AccountModel("store", "Northwind Labs", ProviderType.APPLE, now)
    val firebase = AccountModel("firebase", "Northwind Firebase", ProviderType.FIREBASE, now)
    val context = WidgetContext(accounts = listOf(store, firebase).associateBy { it.id }, newCardIds = setOf("build"))

    private val storeSource = NowSource(ProviderType.APPLE, store.id)
    private val build = NowCard(
        id = "build",
        section = NowSection.LIVE,
        priority = 1,
        date = now - 12.minutes,
        source = storeSource,
        content = NowCardContent.TestFlightBuild(
            "Trailhead",
            null,
            NowPlatform.IOS,
            "2.4",
            "118",
            NowCardContent.TestFlightBuild.State.PROCESSING,
        ),
        destination = NowDestination.TestFlight(store.id, "1"),
    )
    private val signIn = NowCard(
        id = "sign-in",
        section = NowSection.ATTENTION,
        priority = 2,
        date = now - 3.hours,
        source = storeSource,
        content = NowCardContent.SignInRequired(store.name, NowCardContent.SignInRequired.Login.GOOGLE, isMissing = false),
        destination = NowDestination.Reconnect(store.id),
    )
    private val metrics = listOf(
        NowMetric(NowMetric.Kind.DOWNLOADS, 1_284.0),
        NowMetric(NowMetric.Kind.AVERAGE_RATING, 4.6, awaitingReview = 1),
        NowMetric(NowMetric.Kind.CRASH_FREE_USERS, 0.996, scope = "Trailhead"),
        NowMetric(NowMetric.Kind.PIPELINES, 14.0, runs = RunCounts(passed = 11, failed = 2, running = 1)),
    ).map {
        NowCard(it.kind.name, NowSection.NUMBERS, 0, now, storeSource, NowCardContent.Metric(it), NowDestination.AllApps)
    }

    val widgets = listOf(
        widget(NowWidgetKind.LIVE, NowWidgetBody.Cards(NowSection.LIVE, listOf(build))),
        widget(NowWidgetKind.ATTENTION, NowWidgetBody.Cards(NowSection.ATTENTION, listOf(signIn))),
        widget(NowWidgetKind.NUMBERS, NowWidgetBody.Cards(NowSection.NUMBERS, metrics)),
    )
    val cards = listOf(NowGroup(null, listOf(build)))

    private fun widget(kind: NowWidgetKind, body: NowWidgetBody) = NowWidget(NowWidgetConfiguration(kind.name, kind), body)
}
