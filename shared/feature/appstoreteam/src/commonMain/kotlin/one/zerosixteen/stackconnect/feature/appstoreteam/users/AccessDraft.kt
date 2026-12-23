package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.model.UserModel

/**
 * What a person may do, while it is edited. It only ever holds what App Store Connect accepts: another role drops the
 * extras it cannot have.
 */
@Immutable
data class AccessDraft(
    val role: String?,
    val addOns: Set<String> = emptySet(),
    val seesAllApps: Boolean = true,
    val isProvisioningAllowed: Boolean = false,
    /** What the person has now. An invitation has nothing yet. */
    private val current: List<String> = emptyList(),
    /** Nobody chose a role: every one the person has stays, also those the app does not know. */
    private val keepsRoles: Boolean = false,
) {
    private val roles: List<String> = if (keepsRoles) UserRoles.primariesOf(current) else listOfNotNull(role)

    val possibleAddOns: List<String> = UserRoles.addOns.filter { addOn -> roles.any { addOn in UserRoles.addOnsOf(it) } }

    val canAllowProvisioning: Boolean = roles.any(UserRoles::allowsProvisioning)

    /** Saving a single role takes the others away. */
    val hasSeveralRoles: Boolean get() = UserRoles.primariesOf(current).size > 1

    /** The one main role from now on. */
    fun pick(role: String): AccessDraft {
        val new = copy(role = role, keepsRoles = false)
        return new.copy(
            addOns = addOns.filterTo(mutableSetOf()) { it in new.possibleAddOns },
            isProvisioningAllowed = isProvisioningAllowed && new.canAllowProvisioning,
        )
    }

    fun toggle(addOn: String): AccessDraft = copy(addOns = if (addOn in addOns) addOns - addOn else addOns + addOn)

    /** What to send. */
    fun compose(): List<String> = when {
        role == null -> emptyList()
        keepsRoles -> current - UserRoles.addOns.toSet() + possibleAddOns.filter { it in addOns }
        else -> UserRoles.compose(role, addOns, current)
    }

    companion object {
        fun of(user: UserModel): AccessDraft {
            val draft = AccessDraft(
                UserRoles.primaryOf(user.roles),
                user.roles.filterTo(mutableSetOf()) { it in UserRoles.addOns },
                user.allAppsVisible,
                user.provisioningAllowed,
                user.roles,
                keepsRoles = true,
            )
            return draft.copy(
                addOns = draft.addOns.filterTo(mutableSetOf()) { it in draft.possibleAddOns },
                isProvisioningAllowed = user.provisioningAllowed && draft.canAllowProvisioning,
            )
        }
    }
}
