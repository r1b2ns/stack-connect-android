package one.zerosixteen.stackconnect.core.sync.code

import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRepository

/**
 * Told of the jobs of a run each time a screen reads them. The live notification of a run is fed by the push service, which
 * can have missed the first events: the push feature passes on what it lacks. Returns at once and never throws.
 */
fun interface RunJobsListener {
    fun onJobsRead(accountId: String, repository: CodeRepository, run: CodePipelineRun, jobs: List<CodePipelineJob>)
}
