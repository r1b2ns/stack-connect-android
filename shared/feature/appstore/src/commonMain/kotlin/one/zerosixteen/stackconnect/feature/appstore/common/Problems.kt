package one.zerosixteen.stackconnect.feature.appstore.common

import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cant_remove_via_api
import one.zerosixteen.stackconnect.core.resources.open_app_store_connect

/** With the way out on the website for a submission that the API cannot remove. */
fun AppError.toProblem(appId: String): Problem {
    val problem = toProblem()
    val isStuck = this is AppError.Refused && reason == AppError.Refused.Reason.SUBMISSION_NOT_REMOVABLE
    if (!isStuck) return problem
    return problem.copy(
        title = UiText.of(Res.string.cant_remove_via_api),
        link = Problem.Link(UiText.of(Res.string.open_app_store_connect), AppStoreLinks.distribution(appId)),
    )
}
