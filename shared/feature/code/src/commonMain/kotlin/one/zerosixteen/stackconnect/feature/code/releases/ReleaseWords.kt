package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_new_release_badge_upcoming
import one.zerosixteen.stackconnect.core.resources.code_releases_draft
import one.zerosixteen.stackconnect.core.resources.code_releases_latest
import one.zerosixteen.stackconnect.core.resources.code_releases_prerelease
import org.jetbrains.compose.resources.stringResource

internal val CodeRelease.title: String get() = name?.takeIf { it.isNotBlank() } ?: tagName

/** GitLab has no pre-releases: it calls "upcoming" one whose date is still to come. */
@Composable
internal fun ReleaseBadge(release: CodeRelease, host: CodeHostKind, modifier: Modifier = Modifier) {
    val (text, tone) = when {
        release.isDraft -> Res.string.code_releases_draft to StatusTone.NEUTRAL
        release.isPrerelease && host == CodeHostKind.GITLAB -> Res.string.code_new_release_badge_upcoming to StatusTone.INFO
        release.isPrerelease -> Res.string.code_releases_prerelease to StatusTone.WARNING
        release.isLatest -> Res.string.code_releases_latest to StatusTone.SUCCESS
        else -> return
    }
    StackStatusLabel(stringResource(text), tone, modifier)
}

internal val CodeRelease.hasBadge: Boolean get() = isDraft || isPrerelease || isLatest
