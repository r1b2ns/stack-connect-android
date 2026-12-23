package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseAsset
import one.zerosixteen.stackconnect.core.model.CodeReleaseDraft
import one.zerosixteen.stackconnect.core.model.CodeReleaseLink
import one.zerosixteen.stackconnect.core.model.CodeReleaseLinkKind
import one.zerosixteen.stackconnect.core.model.CodeReleaseNotesRequest
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeRelease as CoreCodeRelease
import io.github.r1b2ns.stackcore.CodeReleaseAsset as CoreCodeReleaseAsset
import io.github.r1b2ns.stackcore.CodeReleaseDraft as CoreCodeReleaseDraft
import io.github.r1b2ns.stackcore.CodeReleaseLink as CoreCodeReleaseLink
import io.github.r1b2ns.stackcore.CodeReleaseLinkKind as CoreCodeReleaseLinkKind
import io.github.r1b2ns.stackcore.CodeReleaseNotesRequest as CoreCodeReleaseNotesRequest

fun CoreCodeReleaseAsset.toModel() = CodeReleaseAsset(
    id = id,
    name = name,
    sizeBytes = sizeBytes,
    downloadCount = downloadCount,
    downloadUrl = downloadUrl,
    isSourceArchive = isSourceArchive,
)

fun CoreCodeRelease.toModel() = CodeRelease(
    id = id,
    tagName = tagName,
    name = name,
    body = body,
    author = author,
    publishedAt = publishedAtMs?.let { Instant.fromEpochMilliseconds(it) },
    isPrerelease = isPrerelease,
    isDraft = isDraft,
    isLatest = isLatest,
    commitSha = commitSha,
    assets = assets.map { it.toModel() },
    webUrl = webUrl,
)

fun CodeReleaseDraft.toCore() = CoreCodeReleaseDraft(
    tagName = tagName,
    newTagTarget = newTagTarget,
    name = name,
    notes = notes,
    isDraft = isDraft,
    isPrerelease = isPrerelease,
    makeLatest = makeLatest,
    tagMessage = tagMessage,
    milestones = milestones,
    releasedAtMs = releasedAt?.toEpochMilliseconds(),
    links = links.map { it.toCore() },
)

fun CodeReleaseLink.toCore() = CoreCodeReleaseLink(name, url, kind.toCore())

fun CodeReleaseLinkKind.toCore(): CoreCodeReleaseLinkKind = when (this) {
    CodeReleaseLinkKind.OTHER -> CoreCodeReleaseLinkKind.OTHER
    CodeReleaseLinkKind.PACKAGE -> CoreCodeReleaseLinkKind.PACKAGE
    CodeReleaseLinkKind.IMAGE -> CoreCodeReleaseLinkKind.IMAGE
    CodeReleaseLinkKind.RUNBOOK -> CoreCodeReleaseLinkKind.RUNBOOK
}

fun CodeReleaseNotesRequest.toCore() = CoreCodeReleaseNotesRequest(tagName, target, previousTag)
