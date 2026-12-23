package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep

/** "Delete all accounts" also takes the reports that were downloaded. */
internal class ReportsReset(private val store: AnalyticsReportStore) : ResetStep {
    override val phase = ResetStep.Phase.LOCAL

    override suspend fun run() = store.clear()
}
