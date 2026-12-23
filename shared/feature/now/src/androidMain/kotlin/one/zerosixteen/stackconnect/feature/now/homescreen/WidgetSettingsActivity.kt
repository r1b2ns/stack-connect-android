package one.zerosixteen.stackconnect.feature.now.homescreen

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import org.koin.android.ext.android.get

/**
 * The settings of a Firebase widget. The launcher opens it for "Widget settings", and before Android 12 when the widget is
 * placed: leaving it without a choice then takes the widget back.
 */
class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        val widget = widgetOf(id)
        if (widget == null) {
            finish()
            return
        }
        val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(id)
        val choices = get<HomeScreenCards>().changes
        setContent {
            val usesDynamicColor by get<PreferenceStore>().observe(PreferenceKeys.usesDynamicColor).collectAsState(false)
            val state by produceState(ProjectPickerState()) {
                val chosen = WidgetChoice.of(this@WidgetSettingsActivity, widget, glanceId)
                choices.collect { data ->
                    value = ProjectPickerState(
                        data.now.firebaseProjects,
                        data.now.accounts.values
                            .any { it.providerType == ProviderType.FIREBASE },
                        chosen?.target ?: data.now.firebaseProjects
                            .firstOrNull()
                            ?.let { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) },
                    )
                }
            }
            StackTheme(dynamicColor = usesDynamicColor) {
                ProjectPicker(
                    state,
                    onPick = { project ->
                        lifecycleScope.launch {
                            WidgetChoice.set(this@WidgetSettingsActivity, glanceId, project)
                            widget.update(this@WidgetSettingsActivity, glanceId)
                            setResult(RESULT_OK, result)
                            finish()
                        }
                    },
                    onClose = ::finish,
                )
            }
        }
    }

    /** Another app may start this one with any number: only a widget of ours has settings. */
    private fun widgetOf(id: Int): HomeScreenWidget? {
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider ?: return null
        if (provider.packageName != packageName) return null
        return when (provider.className) {
            RealtimeReceiver::class.java.name -> RealtimeWidget()
            ActiveUsersReceiver::class.java.name -> ActiveUsersWidget()
            StabilityReceiver::class.java.name -> StabilityWidget()
            else -> null
        }
    }

    companion object {
        /** The address keeps the settings of two widgets apart: Android does not compare the extras. */
        internal fun intent(context: Context, id: Int): Intent = Intent(context, WidgetSettingsActivity::class.java)
            .setData(Uri.fromParts("stackconnect-widget", id.toString(), null))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }
}
