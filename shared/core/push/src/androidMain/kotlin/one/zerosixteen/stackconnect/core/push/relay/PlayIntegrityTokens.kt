package one.zerosixteen.stackconnect.core.push.relay

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.IntegrityTokenRequest
import com.google.android.play.core.integrity.model.IntegrityErrorCode
import one.zerosixteen.stackconnect.core.push.await

/**
 * The classic request: the push service checks the nonce, which covers the whole registration. The Cloud project is the
 * one linked to the app in Play Console, so none is named here.
 */
internal class PlayIntegrityTokens(private val context: Context) : IntegrityTokens {
    override suspend fun token(nonce: String): String {
        val request = IntegrityTokenRequest.builder().setNonce(nonce).build()
        val answer = IntegrityManagerFactory.create(context).requestIntegrityToken(request).await()
        return answer.getOrElse { throw IntegrityUnavailable(isTransient(it), it) }.token()
    }

    private fun isTransient(error: Throwable): Boolean = (error as? IntegrityServiceException)?.errorCode in transient

    private companion object {
        val transient = setOf(
            IntegrityErrorCode.NETWORK_ERROR,
            IntegrityErrorCode.TOO_MANY_REQUESTS,
            IntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE,
            IntegrityErrorCode.CLIENT_TRANSIENT_ERROR,
            IntegrityErrorCode.INTERNAL_ERROR,
        )
    }
}
