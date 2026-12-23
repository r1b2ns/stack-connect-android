package one.zerosixteen.stackconnect.android.inspector

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import io.github.r1b2ns.stackaudit.StackAudit
import io.github.r1b2ns.stackaudit.StorageBrowser
import io.github.r1b2ns.stackaudit.StorageChange
import io.github.r1b2ns.stackaudit.StorageEntry
import io.github.r1b2ns.stackaudit.StorageOperation
import io.github.r1b2ns.stackaudit.StorageRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.time.Clock

/**
 * The preferences of the app, to look at: what is stored now, and each change. They hold no secret, those are in the
 * `SecretStore`, which StackAudit never sees. What names a person or a purchase stays out too ([isShown]).
 *
 * They cannot be edited from the viewer: turning the app lock off there would go around the owner of the device.
 */
class InspectorPreferences(
    private val store: DataStore<Preferences>,
    private val cleaner: InspectorCleaner,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val recorder: StorageRecorder = StackAudit,
) : StorageBrowser {
    @Volatile
    private var current: Map<String, Any>? = null

    fun start() {
        StackAudit.registerStorageBrowser(SOURCE, this)
        scope.launch {
            // The app itself logs a file that cannot be read.
            store.data.catch { if (it !is IOException) throw it }.collect(::onStored)
        }
    }

    private fun onStored(preferences: Preferences) {
        val now = preferences
            .asMap()
            .mapKeys { it.key.name }
            .filterKeys(::isShown)
        val before = current
        current = now
        // The first ones are what was there before.
        if (before == null) return
        (before.keys + now.keys).filter { before[it] != now[it] }.forEach { name ->
            recorder.record(
                StorageChange(
                    source = SOURCE,
                    store = STORE,
                    key = name,
                    operation = if (name in now) StorageOperation.Write else StorageOperation.Remove,
                    timestamp = clock.now().toEpochMilliseconds(),
                    oldValue = before[name]?.let(::describe),
                    newValue = now[name]?.let(::describe),
                    valueType = (now[name] ?: before[name])?.typeName,
                ),
            )
        }
    }

    override fun stores(): List<String> = listOf(STORE)

    override fun entries(store: String): List<StorageEntry> =
        current.orEmpty().map { (name, value) -> StorageEntry(name, describe(value), value.typeName) }

    private fun describe(value: Any): String = cleaner.text(if (value is Set<*>) value.joinToString() else value.toString())

    private val Any.typeName: String get() = if (this is Set<*>) "Set" else this::class.java.simpleName

    companion object {
        const val SOURCE = "datastore"
        const val STORE = "preferences"

        /** Apple IDs, Google logins, purchases and the state of the push service. */
        private val hidden =
            listOf(
                "appleSession.",
                "googleLogin.",
                "tipJar.",
                "pushSubscription.",
                "pushEntitlement.",
                "pushRelay.",
                "push.",
                "onboarding.imported",
            )

        fun isShown(name: String): Boolean = hidden.none(name::startsWith)
    }
}
