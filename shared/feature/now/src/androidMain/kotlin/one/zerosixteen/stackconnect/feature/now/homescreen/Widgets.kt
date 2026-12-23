package one.zerosixteen.stackconnect.feature.now.homescreen

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.StackJson
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** A widget of the home screen. It reads what is stored and nothing else: no network, no secret. */
internal abstract class HomeScreenWidget(val kind: HomeWidgetKind) :
    GlanceAppWidget(),
    KoinComponent {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizes.of(kind))
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(WidgetSizes.of(kind))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val icons = WidgetIcons(context)
        val chosen = WidgetChoice.of(context, this, id)
        // Before the first drawing, so that the widget never shows an empty state it is not in.
        val first = pictures(chosen, icons).first()
        val onChoose = actionStartActivity(WidgetSettingsActivity.intent(context, GlanceAppWidgetManager(context).getAppWidgetId(id)))
        provideContent {
            // While this runs, a change of the data or of the settings draws it again.
            val current = WidgetChoice.of(currentState<Preferences>())
            val picture by remember(current) { pictures(current, icons) }.collectAsState(first)
            WidgetContent(picture.card, picture.icons, onChoose)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val card = sampleCard(kind)
        provideContent { WidgetContent(card, emptyMap(), actionStartActivity(Intent())) }
    }

    private data class Picture(val card: HomeScreenCard, val icons: Map<HomeScreenApp, Bitmap>)

    private fun pictures(chosen: ChosenProject?, icons: WidgetIcons): Flow<Picture> = get<HomeScreenCards>()
        .card(kind, chosen)
        .map { Picture(it, icons.cached(it.apps)) }
        .catch { error ->
            StackLog.tag("Widgets").w { "A widget could not read the data: ${error::class.simpleName}" }
            emit(Picture(unreadableCard(kind), emptyMap()))
        }.flowOn(Dispatchers.Default)
}

/** The project of one Firebase widget. Glance keeps it with the widget and deletes it with the widget. */
internal object WidgetChoice {
    private val key = stringPreferencesKey("project")

    /** Changes when a widget is placed, removed or set to another project. */
    val changes = MutableStateFlow(0)

    fun of(state: Preferences): ChosenProject? = state[key]?.let {
        try {
            StackJson.decodeFromString(ChosenProject.serializer(), it)
        } catch (_: SerializationException) {
            null
        }
    }

    suspend fun of(context: Context, widget: GlanceAppWidget, id: GlanceId): ChosenProject? =
        of(widget.getAppWidgetState<Preferences>(context, id))

    /** @param project `null` to follow the first one again */
    suspend fun set(context: Context, id: GlanceId, project: ChosenProject?) {
        updateAppWidgetState(context, id) { state ->
            if (project == null) state.remove(key) else state[key] = StackJson.encodeToString(ChosenProject.serializer(), project)
        }
        changes.update { it + 1 }
    }
}

internal class InReviewWidget : HomeScreenWidget(HomeWidgetKind.IN_REVIEW)

internal class AwaitingReleaseWidget : HomeScreenWidget(HomeWidgetKind.AWAITING_RELEASE)

internal class RecentReviewsWidget : HomeScreenWidget(HomeWidgetKind.RECENT_REVIEWS)

internal class RealtimeWidget : HomeScreenWidget(HomeWidgetKind.FIREBASE_REALTIME)

internal class ActiveUsersWidget : HomeScreenWidget(HomeWidgetKind.FIREBASE_ACTIVE_USERS)

internal class StabilityWidget : HomeScreenWidget(HomeWidgetKind.FIREBASE_STABILITY)

/** What Android tells about the widgets of one kind. The names of these classes must stay: launchers keep them. */
sealed class HomeScreenWidgetReceiver(private val create: () -> GlanceAppWidget) : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = create()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetChoice.changes.update { it + 1 }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetChoice.changes.update { it + 1 }
    }
}

class InReviewReceiver : HomeScreenWidgetReceiver(::InReviewWidget)

class AwaitingReleaseReceiver : HomeScreenWidgetReceiver(::AwaitingReleaseWidget)

class RecentReviewsReceiver : HomeScreenWidgetReceiver(::RecentReviewsWidget)

class RealtimeReceiver : HomeScreenWidgetReceiver(::RealtimeWidget)

class ActiveUsersReceiver : HomeScreenWidgetReceiver(::ActiveUsersWidget)

class StabilityReceiver : HomeScreenWidgetReceiver(::StabilityWidget)
