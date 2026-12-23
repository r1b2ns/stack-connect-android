package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow

/** The accounts that need the user: signed out, expired or with something to accept. The accounts feature binds it. */
interface AccountAttention {
    val accountIds: Flow<Set<String>>
}
