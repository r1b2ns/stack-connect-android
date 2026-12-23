package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable

/**
 * What is left to do on this phone after a backup was imported, at the end of the result: the push alerts, the purchases
 * and the permission to notify. The features that own them bind it. Without any, the section does not show.
 */
interface BackupFollowUp {
    /** @param hasPendingPush the backup brought push settings, which wait in `CacheTypes.backupPendingPush` */
    @Composable
    fun Content(hasPendingPush: Boolean)
}
