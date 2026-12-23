package one.zerosixteen.stackconnect.feature.now.homescreen

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.now.pinsFirebaseProject
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import java.util.Locale
import kotlin.reflect.KClass

/** The widgets and the shortcuts on the home screen of an Android device. */
internal class AndroidHomeScreen(
    private val context: Context,
    private val cards: HomeScreenCards,
    private val preferences: PreferenceStore,
    options: HomeScreenOptions,
) : HomeScreen {
    private val manager = GlanceAppWidgetManager(context)
    private val icons = WidgetIcons(context)
    private val previews = Mutex()
    private val shortcuts = ShortcutPublisher(context, icons, options)
    private val widgets: Map<HomeScreenWidget, KClass<out HomeScreenWidgetReceiver>> = mapOf(
        InReviewWidget() to InReviewReceiver::class,
        AwaitingReleaseWidget() to AwaitingReleaseReceiver::class,
        RecentReviewsWidget() to RecentReviewsReceiver::class,
        RealtimeWidget() to RealtimeReceiver::class,
        ActiveUsersWidget() to ActiveUsersReceiver::class,
        StabilityWidget() to StabilityReceiver::class,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override val followedProjects: Flow<Set<NowWidgetTarget.FirebaseProject>> = WidgetChoice.changes
        .flatMapLatest {
            val choices = placed().filterKeys { it.kind.pinsFirebaseProject }.flatMap { (widget, ids) ->
                ids.map { WidgetChoice.of(context, widget, it)?.target }
            }
            val chosen = choices.filterNotNull().toSet()
            // One without a choice shows the first project.
            if (null in choices) cards.changes.map { chosen + setOfNotNull(it.firstProject()) } else flowOf(chosen)
        }.distinctUntilChanged()

    override val lookChanges: Flow<Unit> = callbackFlow {
        val callbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(configuration: Configuration) {
                trySend(configuration.fontScale to configuration.locales)
            }

            @Deprecated("Android no longer calls it")
            override fun onLowMemory() = Unit
        }
        context.registerComponentCallbacks(callbacks)
        send(context.resources.configuration.run { fontScale to locales })
        awaitClose { context.unregisterComponentCallbacks(callbacks) }
    }.distinctUntilChanged().drop(1).map { }

    private fun HomeScreenData.firstProject() =
        now.firebaseProjects.firstOrNull()?.let { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) }

    private suspend fun placed(): Map<HomeScreenWidget, List<GlanceId>> =
        widgets.keys.associateWith { manager.getGlanceIds(it.javaClass) }.filterValues { it.isNotEmpty() }

    override suspend fun loadIcons() {
        val data = cards.changes.first()
        val inWidgets = placed().keys.flatMap { cardOf(it.kind, data, project = null).apps }
        icons.load((inWidgets + appShortcuts(data.now).map { it.app }).distinct())
    }

    override suspend fun update() {
        placed().keys.forEach { it.updateAll(context) }
        shortcuts.publish(cards.changes.first().now)
    }

    override suspend fun clear() {
        shortcuts.clear()
        placed().forEach { (widget, ids) ->
            if (widget.kind.pinsFirebaseProject) ids.forEach { WidgetChoice.set(context, it, project = null) }
        }
    }

    /**
     * Once for each installation and language: Android takes two an hour. It keeps them with the numbers of their icons, which
     * are others after an update, even to the same version.
     */
    override suspend fun publishPreviews(): Unit = previews.withLock {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val installedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val current = "$installedAt/${Locale.getDefault().toLanguageTag()}"
        if (preferences.get(PreferenceKeys.widgetPreviews) == current) return
        val results = widgets.values.map { manager.setWidgetPreviews(it) }
        if (results.all { it == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS }) {
            preferences.set(PreferenceKeys.widgetPreviews, current)
        } else {
            StackLog.tag("Widgets").w { "The previews were not taken: $results" }
        }
    }
}

val homeScreenModule: Module = module {
    single { HomeScreenOptions() }
    single<HomeScreen> { AndroidHomeScreen(androidContext(), get(), get(), get()) }
}
