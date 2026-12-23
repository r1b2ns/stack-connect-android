package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeContributor
import one.zerosixteen.stackconnect.core.model.CodeDiscoveredRepository
import one.zerosixteen.stackconnect.core.model.CodeForkDestination
import one.zerosixteen.stackconnect.core.model.CodeForkDestinationKind
import one.zerosixteen.stackconnect.core.model.CodeForkReadiness
import one.zerosixteen.stackconnect.core.model.CodeForkRequest
import one.zerosixteen.stackconnect.core.model.CodeHostWriteAccess
import one.zerosixteen.stackconnect.core.model.CodeRepositoryExtras
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import io.github.r1b2ns.stackcore.CodeContributor as CoreCodeContributor
import io.github.r1b2ns.stackcore.CodeDiscoveredRepository as CoreCodeDiscoveredRepository
import io.github.r1b2ns.stackcore.CodeForkDestination as CoreCodeForkDestination
import io.github.r1b2ns.stackcore.CodeForkDestinationKind as CoreCodeForkDestinationKind
import io.github.r1b2ns.stackcore.CodeForkReadiness as CoreCodeForkReadiness
import io.github.r1b2ns.stackcore.CodeForkRequest as CoreCodeForkRequest
import io.github.r1b2ns.stackcore.CodeHostWriteAccess as CoreCodeHostWriteAccess
import io.github.r1b2ns.stackcore.CodeRepositoryExtras as CoreCodeRepositoryExtras
import io.github.r1b2ns.stackcore.CodeRepositorySearchSort as CoreCodeRepositorySearchSort

fun CoreCodeRepositoryExtras.toModel() = CodeRepositoryExtras(
    stars = stars?.toInt(),
    forks = forks?.toInt(),
    watchers = watchers?.toInt(),
    license = license,
    website = website,
    language = language,
    openIssues = openIssues?.toInt(),
    isStarred = isStarred,
    isWatching = isWatching,
    forkedFrom = forkedFrom,
    parent = parent?.toModel(),
)

fun CoreCodeDiscoveredRepository.toModel() = CodeDiscoveredRepository(repository.toModel(), extras.toModel())

fun CodeRepositorySearchSort.toCore(): CoreCodeRepositorySearchSort = when (this) {
    CodeRepositorySearchSort.BEST_MATCH -> CoreCodeRepositorySearchSort.BEST_MATCH
    CodeRepositorySearchSort.MOST_STARS -> CoreCodeRepositorySearchSort.MOST_STARS
    CodeRepositorySearchSort.RECENTLY_UPDATED -> CoreCodeRepositorySearchSort.RECENTLY_UPDATED
}

fun CoreCodeContributor.toModel() = CodeContributor(
    login = login,
    displayName = displayName,
    contributions = contributions.toInt(),
    avatarUrl = avatarUrl,
    webUrl = webUrl,
)

fun CoreCodeForkDestination.toModel() = CodeForkDestination(
    id = id,
    name = name,
    kind = kind.toModel(),
    isDisabled = isDisabled,
    isSource = isSource,
)

fun CoreCodeForkDestinationKind.toModel(): CodeForkDestinationKind = when (this) {
    CoreCodeForkDestinationKind.PERSONAL -> CodeForkDestinationKind.PERSONAL
    CoreCodeForkDestinationKind.ORGANIZATION -> CodeForkDestinationKind.ORGANIZATION
    CoreCodeForkDestinationKind.GROUP -> CodeForkDestinationKind.GROUP
    CoreCodeForkDestinationKind.PROJECT -> CodeForkDestinationKind.PROJECT
}

fun CodeForkRequest.toCore() = CoreCodeForkRequest(namespace, name, defaultBranchOnly)

fun CoreCodeForkReadiness.toModel(): CodeForkReadiness = when (this) {
    is CoreCodeForkReadiness.Ready -> CodeForkReadiness.Ready(repository.toModel())
    CoreCodeForkReadiness.Creating -> CodeForkReadiness.Creating
    CoreCodeForkReadiness.Failed -> CodeForkReadiness.Failed
}

fun CoreCodeHostWriteAccess.toModel(): CodeHostWriteAccess = when (this) {
    CoreCodeHostWriteAccess.UNKNOWN -> CodeHostWriteAccess.UNKNOWN
    CoreCodeHostWriteAccess.READ_ONLY -> CodeHostWriteAccess.READ_ONLY
    CoreCodeHostWriteAccess.CAN_WRITE -> CodeHostWriteAccess.CAN_WRITE
}
