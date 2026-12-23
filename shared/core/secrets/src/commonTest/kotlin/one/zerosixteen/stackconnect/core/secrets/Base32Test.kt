package one.zerosixteen.stackconnect.core.secrets

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class Base32Test {
    /** RFC 4648 §10. */
    private val vectors = mapOf(
        "f" to "MY======",
        "fo" to "MZXQ====",
        "foo" to "MZXW6===",
        "foob" to "MZXW6YQ=",
        "fooba" to "MZXW6YTB",
        "foobar" to "MZXW6YTBOI======",
    )

    @Test
    fun readsAndWritesTheVectorsOfTheStandard() = vectors.forEach { (plain, encoded) ->
        assertContentEquals(plain.encodeToByteArray(), Base32.decodeOrNull(encoded))
        assertEquals(encoded.trimEnd('='), Base32.encode(plain.encodeToByteArray()))
    }

    @Test
    fun everyByteSurvives() {
        val bytes = ByteArray(256) { it.toByte() }
        assertContentEquals(bytes, Base32.decodeOrNull(Base32.encode(bytes)))
    }

    @Test
    fun takesWhatPeopleType() = assertContentEquals("foobar".encodeToByteArray(), Base32.decodeOrNull(" mzxw-6ytb oi== \n"))

    @Test
    fun refusesOtherCharactersAndImpossibleLengths() {
        listOf("MZXW6YT1", "MZXW6YT0", "MZX=W6YTB", "MÄXW6YTB", "M", "MZX", "MZXW6Y").forEach {
            assertEquals(Base32.Result.Invalid, Base32.decode(it), it)
        }
        listOf("", "  ", "==", "-").forEach { assertEquals(Base32.Result.Empty, Base32.decode(it)) }
    }
}
