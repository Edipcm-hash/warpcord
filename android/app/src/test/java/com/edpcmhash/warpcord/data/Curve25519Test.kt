package com.edpcmhash.warpcord.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** RFC 7748 section 6.1 test vectors. */
class Curve25519Test {

    private fun hex(text: String): ByteArray {
        val clean = text.replace(" ", "").replace("\n", "")
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    @Test
    fun alicePublicKeyMatchesRfc() {
        val private = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val expected = hex("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        assertArrayEquals(expected, Curve25519.publicKey(private))
    }

    @Test
    fun bobPublicKeyMatchesRfc() {
        val private = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        val expected = hex("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")
        assertArrayEquals(expected, Curve25519.publicKey(private))
    }

    @Test
    fun sharedSecretMatchesRfc() {
        val alicePrivate = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val bobPrivate = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        val expected = hex("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742")

        val aliceShared = Curve25519.sharedSecret(alicePrivate, Curve25519.publicKey(bobPrivate))
        val bobShared = Curve25519.sharedSecret(bobPrivate, Curve25519.publicKey(alicePrivate))

        assertArrayEquals(expected, aliceShared)
        assertArrayEquals(expected, bobShared)
    }

    @Test
    fun generatedKeysAreBase64AndRoundTrip() {
        val pair = Curve25519.generateKeyPair()
        assertEquals(44, pair.publicBase64().length) // 32 bytes -> 44 base64 chars
        assertEquals(44, pair.privateBase64().length)

        val restored = Curve25519.keyPairFromPrivate(Curve25519.decode(pair.privateBase64()))
        assertArrayEquals(pair.publicKey, restored.publicKey)
    }

    @Test
    fun differentKeysDoNotCollide() {
        val first = Curve25519.generateKeyPair()
        val second = Curve25519.generateKeyPair()
        assertFalse(first.publicKey.contentEquals(second.publicKey))
    }
}
