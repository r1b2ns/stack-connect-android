package one.zerosixteen.stackconnect.android.inspector

import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

/** Robolectric has no Android Keystore, and StackAudit encrypts the bodies it stores with a key from there. */
internal object FakeAndroidKeyStore {
    private const val NAME = "AndroidKeyStore"
    private var key: SecretKey? = null

    fun install() {
        if (Security.getProvider(NAME) == null) Security.addProvider(FakeProvider())
    }

    fun remove() {
        Security.removeProvider(NAME)
        key = null
    }

    private class FakeProvider : Provider(NAME, 1.0, "An Android Keystore with one key in memory") {
        init {
            put("KeyStore.$NAME", Store::class.java.name)
            put("KeyGenerator.AES", Generator::class.java.name)
        }
    }

    class Generator : KeyGeneratorSpi() {
        override fun engineInit(random: SecureRandom?) = Unit

        override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) = Unit

        override fun engineInit(keysize: Int, random: SecureRandom?) = Unit

        override fun engineGenerateKey(): SecretKey = KeyGenerator.getInstance("AES", "SunJCE").generateKey().also { key = it }
    }

    @Suppress("TooManyFunctions")
    class Store : KeyStoreSpi() {
        override fun engineGetEntry(alias: String?, protParam: KeyStore.ProtectionParameter?): KeyStore.Entry? =
            key?.let { KeyStore.SecretKeyEntry(it) }

        override fun engineGetKey(alias: String?, password: CharArray?): Key? = key

        override fun engineContainsAlias(alias: String?): Boolean = key != null

        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit

        override fun engineLoad(param: KeyStore.LoadStoreParameter?) = Unit

        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit

        override fun engineDeleteEntry(alias: String?) = Unit

        override fun engineAliases(): Enumeration<String> = Collections.emptyEnumeration()

        override fun engineSize(): Int = if (key == null) 0 else 1

        override fun engineIsKeyEntry(alias: String?): Boolean = key != null

        override fun engineIsCertificateEntry(alias: String?): Boolean = false

        override fun engineGetCertificate(alias: String?): Certificate? = null

        override fun engineGetCertificateAlias(cert: Certificate?): String? = null

        override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null

        override fun engineGetCreationDate(alias: String?): Date? = null

        override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<Certificate>?) = Unit

        override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<Certificate>?) = Unit

        override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = Unit
    }
}
