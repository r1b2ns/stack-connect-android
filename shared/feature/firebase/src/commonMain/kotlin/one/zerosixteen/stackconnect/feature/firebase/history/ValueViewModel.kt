package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigTextChange
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.github.r1b2ns.stackcore.formatJson
import io.github.r1b2ns.stackcore.remoteConfigDiff
import io.github.r1b2ns.stackcore.remoteConfigLineChange
import io.github.r1b2ns.stackcore.remoteConfigTextChange
import io.ktor.client.request.parameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.copied
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

/** A value in full: the [text] that was published, and how it is shown. */
@Immutable
data class ValueText(val text: String, val rows: DiffRows)

@Immutable
data class ValueState(
    val key: ValueKey,
    val from: String?,
    val to: String,
    val load: LoadState = LoadState(),
    val isJson: Boolean = false,
    val before: ValueText? = null,
    val after: ValueText? = null,
    /** `null` when the two texts are only shown on their own. */
    val diff: DiffRows? = null,
)

/** @param from `null` to show the value of one version. */
class ValueViewModel(
    accountId: String,
    projectId: String,
    private val from: String?,
    private val to: String,
    private val key: ValueKey,
    versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : HistoryViewModel(accountId, projectId, versions, access, tracker, AnalyticsScreen.REMOTE_CONFIG_VALUE_DIFF) {
    private val content = MutableStateFlow(ValueState(key, from, to))

    val state: StateFlow<ValueState> = combine(content, loads) { content, load -> content.copy(load = load) }
        .stateIn(viewModelScope, whileShown, ValueState(key, from, to))

    init {
        retry()
    }

    override fun retry() = read {
        storageOutcome {
            val older = from?.let { versions.snapshot(accountId, projectId, it).getOrThrow() }
            val newer = versions.snapshot(accountId, projectId, to).getOrThrow()
            withContext(Dispatchers.Default) { if (key.parameter == null) template(older, newer) else value(older, newer, key.parameter) }
        }.onSuccess { content.value = it }
    }

    private fun template(older: RemoteConfigSnapshotInfo?, newer: RemoteConfigSnapshotInfo) = ValueState(
        key,
        from,
        to,
        isJson = true,
        before = older?.rawJson?.let { shown(it, isIndented = true) },
        after = shown(newer.rawJson, isIndented = true),
        diff = older?.let { lineByLine(it.rawJson, newer.rawJson, isJson = true) },
    )

    private fun value(older: RemoteConfigSnapshotInfo?, newer: RemoteConfigSnapshotInfo, parameter: String): ValueState {
        val current = newer.template.parameters.firstOrNull { it.name == parameter }
        val previous = older?.template?.parameters?.firstOrNull { it.name == parameter }
        val isJson = (current ?: previous)?.valueType == RemoteConfigValueType.Json
        val after = current?.textOf(key.condition)
        val before = older?.let { previous?.textOf(conditionBefore(it, newer)) }
        val change = if (before != null && after != null) remoteConfigTextChange(before, after, isJson) else null
        // Only spaces or the order of keys changed: indented the same, the two texts would look equal.
        val isIndented = isJson && change !is RemoteConfigTextChange.FormattingOnly
        return ValueState(
            key,
            from,
            to,
            isJson = isJson,
            before = before?.let { shown(it, isIndented) },
            after = after?.let { shown(it, isIndented) },
            diff = when (change) {
                is RemoteConfigTextChange.Lines -> change.asRows()
                is RemoteConfigTextChange.Short -> lineByLine(before.orEmpty(), after.orEmpty(), isJson)
                else -> null
            },
        )
    }

    /** The condition may have had another name before. */
    private fun conditionBefore(older: RemoteConfigSnapshotInfo, newer: RemoteConfigSnapshotInfo): String? {
        val name = key.condition ?: return null
        val renamed = remoteConfigDiff(older, newer).conditions.firstOrNull { it.name == name }
        return renamed?.old?.name ?: name
    }

    private fun RemoteConfigParameterInfo.textOf(condition: String?): String? {
        val value = if (condition == null) defaultValue else conditionalValues[condition]
        return (value?.content as? RemoteConfigValueContent.Text)?.value
    }

    private fun shown(text: String, isIndented: Boolean) =
        ValueText(text, DiffRows.ofText(if (isIndented) formatJson(text) ?: text else text))

    /** Google sends JSON in one line. */
    private fun lineByLine(before: String, after: String, isJson: Boolean): DiffRows? {
        fun lines(text: String) = if (isJson) formatJson(text) ?: text else text
        return remoteConfigLineChange(lines(before), lines(after), isJson).asRows()
    }

    fun tellToggle(button: AnalyticsButton, isOn: Boolean) = tap(button, mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))

    fun tellCopied() {
        tap(AnalyticsButton.COPY)
        tell(Res.string.copied)
    }
}
