package one.zerosixteen.stackconnect.feature.code.diff

import androidx.lifecycle.viewModelScope
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.list.host

/** What every screen with the diff of a file does with it. */
abstract class FileStepperViewModel(
    hosts: CodeHosts,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
    target: RepositoryRef,
    path: String,
) : RepositoryViewModel(hosts, tracker, screen, target) {
    internal val files = FileStepper(viewModelScope, target.host, path, ::compare)

    protected abstract suspend fun compare(file: CodeFileChange): Outcome<CodeDiff>

    /** Reads which files there are. */
    protected abstract fun open()

    fun step(by: Int) {
        tap(if (by > 0) AnalyticsButton.NEXT_FILE else AnalyticsButton.PREVIOUS_FILE)
        files.step(by)
    }

    fun setWrapsLines(wraps: Boolean) {
        tap(AnalyticsButton.WRAP_LINES, details = mapOf(AnalyticsParameterKey.ENABLED to wraps.analytics))
        files.setWrapsLines(wraps)
    }

    fun setOnlyChanges(only: Boolean) {
        tap(AnalyticsButton.ONLY_CHANGES, details = mapOf(AnalyticsParameterKey.ENABLED to only.analytics))
        files.setOnlyChanges(only)
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        if (files.hasFiles) files.again() else open()
    }
}
