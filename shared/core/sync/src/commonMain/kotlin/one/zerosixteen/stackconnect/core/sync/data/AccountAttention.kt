package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.providers.AccountIssue

/** The accounts that need the user: signed out, expired or with something to accept. The accounts feature binds it. */
interface AccountAttention {
    val accountIds: Flow<Set<String>>

    /** The most serious thing that is wrong, by account id. Also of the ones the app is signing in again by itself. */
    val issues: Flow<Map<String, AccountIssue>>
}
