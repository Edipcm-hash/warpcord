package com.edpcmhash.warpcord.data

import java.math.BigInteger
import java.security.SecureRandom

/**
 * Minimal X25519 (RFC 7748) for WARP key generation. We previously pulled in the
 * WireGuard AAR only for its key pair; that also shipped 2.6 MB of native
 * libraries we do not use anymore, so this replaces it. Verified against the
 * RFC test vectors in Curve25519Test.
 */
object Curve25519 {

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24: BigInteger = BigInteger.valueOf(121665)
    private val ZERO: BigInteger = BigInteger.ZERO
    private val ONE: BigInteger = BigInteger.ONE

    data class KeyPair(val privateKey: ByteArray, val publicKey: ByteArray) {
        fun privateBase64(): String = encode(privateKey)
        fun publicBase64(): String = encode(publicKey)

        override fun equals(other: Any?): Boolean =
            other is KeyPair && privateKey.contentEquals(other.privateKey) && publicKey.contentEquals(other.publicKey)

        override fun hashCode(): Int = 31 * privateKey.contentHashCode() + publicKey.contentHashCode()
    }

    fun generateKeyPair(): KeyPair {
        val private = ByteArray(32)
        SecureRandom().nextBytes(private)
        return KeyPair(private, publicKey(private))
    }

    fun keyPairFromPrivate(private: ByteArray): KeyPair = KeyPair(private.copyOf(), publicKey(private))

    fun publicKey(privateKey: ByteArray): ByteArray {
        val base = ByteArray(32)
        base[0] = 9
        return scalarMult(privateKey, base)
    }

    fun sharedSecret(privateKey: ByteArray, peerPublic: ByteArray): ByteArray =
        scalarMult(privateKey, peerPublic)

    fun scalarMult(privateKey: ByteArray, point: ByteArray): ByteArray {
        require(privateKey.size == 32) { "private key must be 32 bytes" }
        require(point.size == 32) { "public key must be 32 bytes" }

        val k = privateKey.copyOf()
        k[0] = (k[0].toInt() and 248).toByte()
        k[31] = (k[31].toInt() and 127).toByte()
        k[31] = (k[31].toInt() or 64).toByte()

        val kInt = toInteger(k)
        val u = point.copyOf()
        u[31] = (u[31].toInt() and 127).toByte()
        val x1 = toInteger(u)

        var x2 = ONE
        var z2 = ZERO
        var x3 = x1
        var z3 = ONE
        var swap = ZERO

        for (t in 254 downTo 0) {
            val kt = if (kInt.testBit(t)) ONE else ZERO
            swap = swap.xor(kt)
            if (swap.signum() != 0) {
                var tmp = x2; x2 = x3; x3 = tmp
                tmp = z2; z2 = z3; z3 = tmp
            }
            swap = kt

            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)
            val sum = da.add(cb).mod(P)
            val diff = da.subtract(cb).mod(P)

            x3 = sum.multiply(sum).mod(P)
            z3 = x1.multiply(diff.multiply(diff).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e).mod(P)).mod(P)).mod(P)
        }

        if (swap.signum() != 0) {
            var tmp = x2; x2 = x3; x3 = tmp
            tmp = z2; z2 = z3; z3 = tmp
        }

        val inverse = z2.modPow(P.subtract(BigInteger.valueOf(2)), P)
        return toBytes(x2.multiply(inverse).mod(P))
    }

    private fun toInteger(bytes: ByteArray): BigInteger {
        // little endian -> positive BigInteger
        val big = ByteArray(bytes.size + 1)
        for (i in bytes.indices) big[big.size - 1 - i] = bytes[i]
        return BigInteger(big)
    }

    private fun toBytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(32)
        var i = raw.size - 1
        var j = 0
        while (i >= 0 && j < 32) {
            out[j++] = raw[i--]
        }
        return out
    }

    fun encode(bytes: ByteArray): String = java.util.Base64.getEncoder().encodeToString(bytes)

    fun decode(text: String): ByteArray = java.util.Base64.getDecoder().decode(text)
}
