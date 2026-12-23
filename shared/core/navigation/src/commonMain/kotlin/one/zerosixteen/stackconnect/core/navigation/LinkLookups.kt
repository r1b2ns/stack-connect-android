package one.zerosixteen.stackconnect.core.navigation

/** Says whether a delivery can still be shown. The Now feature provides it. */
fun interface DeliveryLookup {
    suspend fun isAvailable(accountId: String, repositoryId: String, runId: String): Boolean
}

/** Asks the host for a run that is not on the device. The code feature provides it: the only request a link can cause. */
fun interface RemoteRunLookup {
    suspend fun exists(accountId: String, repositoryId: String, runId: String): Boolean
}
