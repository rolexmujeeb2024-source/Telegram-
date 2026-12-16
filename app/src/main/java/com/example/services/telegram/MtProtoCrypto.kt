package com.example.services.telegram

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class TelegramRsaKey(
    val n: BigInteger,
    val e: BigInteger,
    val useRsaPad: Boolean = true,
) {
    val fingerprint: Long by lazy {
        val serialized = TlWriter()
            .writeBytes(n.toUnsignedBytes())
            .writeBytes(e.toUnsignedBytes())
            .toByteArray()
        val digest = MtProtoCrypto.sha1(serialized)
        ByteBuffer.wrap(digest, 12, 8).order(ByteOrder.LITTLE_ENDIAN).long
    }

    companion object {
        /**
         * Parses a PKCS#1 RSAPublicKey DER byte sequence (SEQUENCE { INTEGER n, INTEGER e }).
         */
        fun fromPkcs1Base64(base64: String, useRsaPad: Boolean = true): TelegramRsaKey {
            val der = decodeBase64(base64)
            var idx = 0
            fun readLength(): Int {
                val b = der[idx++].toInt() and 0xFF
                if (b and 0x80 == 0) return b
                val numBytes = b and 0x7F
                var len = 0
                repeat(numBytes) { len = (len shl 8) or (der[idx++].toInt() and 0xFF) }
                return len
            }
            require(der[idx++].toInt() == 0x30) { "Expected ASN.1 SEQUENCE" }
            readLength()
            require(der[idx++].toInt() == 0x02) { "Expected ASN.1 INTEGER for modulus n" }
            val nLen = readLength()
            val nBytes = der.copyOfRange(idx, idx + nLen)
            idx += nLen
            require(der[idx++].toInt() == 0x02) { "Expected ASN.1 INTEGER for exponent e" }
            val eLen = readLength()
            val eBytes = der.copyOfRange(idx, idx + eLen)
            return TelegramRsaKey(
                n = BigInteger(1, nBytes),
                e = BigInteger(1, eBytes),
                useRsaPad = useRsaPad,
            )
        }

        private fun decodeBase64(input: String): ByteArray {
            val table = IntArray(256) { -1 }
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".forEachIndexed { i, c ->
                table[c.code] = i
            }
            val clean = input.filter { !it.isWhitespace() }
            val out = java.io.ByteArrayOutputStream((clean.length * 3) / 4)
            var i = 0
            while (i + 3 < clean.length) {
                val c0 = table[clean[i].code]
                val c1 = table[clean[i + 1].code]
                val c2 = if (clean[i + 2] == '=') -1 else table[clean[i + 2].code]
                val c3 = if (clean[i + 3] == '=') -1 else table[clean[i + 3].code]
                out.write((c0 shl 2) or (c1 ushr 4))
                if (c2 >= 0) out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
                if (c3 >= 0) out.write(((c2 and 0x03) shl 6) or c3)
                i += 4
            }
            return out.toByteArray()
        }
    }
}

data class SrpProof(
    val srpId: Long,
    val aBytes: ByteArray,
    val m1Bytes: ByteArray,
)

/**
 * Cryptographic primitives for Telegram MTProto 2.0 and SRP-6a 2FA verification.
 */
object MtProtoCrypto {
    val secureRandom = SecureRandom()

    // Official Telegram production server RSA public key (fingerprint 0xc3b42b026ce86b21)
    private const val TELEGRAM_RSA_PUBKEY_BASE64 =
        "MIIBCgKCAQEAwVACPi9w23mF3tBkdZz+zwrzKOaaQdr01vAbU4E1pvkfj4sqDsm6" +
            "lyDONS789sVoD/xCS9Y0hkkC3gtL1tSfTlgCMOOul9lcixlEKzwKENj1Yz/s7daS" +
            "an9tqw3bfUV/nqgbhGX81v/+7RFAEd+RwFnK7a+XYl9sluzHRyVVaTTveB2GazTw" +
            "Efzk2DWgkBluml8OREmvfraX3bkHZJTKX4EQSjBbbdJ2ZXIsRrYOXfaA+xayEGB+" +
            "8hdlLmAjbCVfaigxX0CDqWeR1yFL9kwd9P0NsZRPsmoqVwMbMu7mStFai6aIhc3n" +
            "Slv8kg9qv1m6XHVQY3PnEw+QQtqSIXklHwIDAQAB"

    val knownRsaKeys: List<TelegramRsaKey> = listOf(
        TelegramRsaKey.fromPkcs1Base64(TELEGRAM_RSA_PUBKEY_BASE64, useRsaPad = true),
    )

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

    fun sha1(vararg inputs: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        inputs.forEach { md.update(it) }
        return md.digest()
    }

    fun sha256(vararg inputs: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        inputs.forEach { md.update(it) }
        return md.digest()
    }

    fun pbkdf2HmacSha512(password: ByteArray, salt: ByteArray, iterations: Int, keyLengthBytes: Int): ByteArray {
        // Implement PBKDF2-HMAC-SHA512 directly on raw ByteArray password bytes (RFC 2898)
        // because PBEKeySpec only accepts CharArray and corrupts arbitrary binary PH1 output.
        val mac = javax.crypto.Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(password, "HmacSHA512"))
        val hLen = 64
        val blockCount = (keyLengthBytes + hLen - 1) / hLen
        val result = ByteArray(blockCount * hLen)
        val blockIndexBytes = ByteArray(4)

        for (i in 1..blockCount) {
            blockIndexBytes[0] = (i ushr 24).toByte()
            blockIndexBytes[1] = (i ushr 16).toByte()
            blockIndexBytes[2] = (i ushr 8).toByte()
            blockIndexBytes[3] = i.toByte()

            mac.reset()
            mac.update(salt)
            mac.update(blockIndexBytes)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (iter in 2..iterations) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in 0 until hLen) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, result, (i - 1) * hLen, hLen)
        }
        return result.copyOf(keyLengthBytes)
    }

    /**
     * AES-256-IGE encryption (Infinite Garble Extension) per MTProto 2.0 specification.
     */
    fun aesIgeEncrypt(plaintext: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        require(plaintext.size % 16 == 0) { "AES-IGE plaintext must be a multiple of 16 bytes" }
        require(key.size == 32 && iv.size == 32) { "AES-256-IGE requires 32-byte key and 32-byte IV" }

        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))

        val out = ByteArray(plaintext.size)
        var iv1 = iv.copyOfRange(0, 16) // c_{i-1}
        var iv2 = iv.copyOfRange(16, 32) // m_{i-1}
        val block = ByteArray(16)

        var offset = 0
        while (offset < plaintext.size) {
            val m = plaintext.copyOfRange(offset, offset + 16)
            for (i in 0 until 16) block[i] = (m[i].toInt() xor iv1[i].toInt()).toByte()
            val enc = cipher.doFinal(block)
            for (i in 0 until 16) enc[i] = (enc[i].toInt() xor iv2[i].toInt()).toByte()
            System.arraycopy(enc, 0, out, offset, 16)
            iv1 = enc
            iv2 = m
            offset += 16
        }
        return out
    }

    /**
     * AES-256-IGE decryption per MTProto 2.0 specification.
     */
    fun aesIgeDecrypt(ciphertext: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        require(ciphertext.size % 16 == 0) { "AES-IGE ciphertext must be a multiple of 16 bytes" }
        require(key.size == 32 && iv.size == 32) { "AES-256-IGE requires 32-byte key and 32-byte IV" }

        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))

        val out = ByteArray(ciphertext.size)
        var iv1 = iv.copyOfRange(0, 16) // c_{i-1}
        var iv2 = iv.copyOfRange(16, 32) // m_{i-1}
        val block = ByteArray(16)

        var offset = 0
        while (offset < ciphertext.size) {
            val c = ciphertext.copyOfRange(offset, offset + 16)
            for (i in 0 until 16) block[i] = (c[i].toInt() xor iv2[i].toInt()).toByte()
            val dec = cipher.doFinal(block)
            for (i in 0 until 16) dec[i] = (dec[i].toInt() xor iv1[i].toInt()).toByte()
            System.arraycopy(dec, 0, out, offset, 16)
            iv1 = c
            iv2 = dec
            offset += 16
        }
        return out
    }

    /**
     * MTProto 2.0 KDF v2: derives 32-byte AES key and 32-byte AES IV from auth_key and msg_key.
     * x = 0 for client -> server, x = 8 for server -> client.
     */
    fun deriveAesKeyIv(authKey: ByteArray, msgKey: ByteArray, fromClient: Boolean): Pair<ByteArray, ByteArray> {
        val x = if (fromClient) 0 else 8
        val sha256a = sha256(msgKey, authKey.copyOfRange(x, x + 36))
        val sha256b = sha256(authKey.copyOfRange(40 + x, 40 + x + 36), msgKey)

        val aesKey = ByteArray(32)
        System.arraycopy(sha256a, 0, aesKey, 0, 8)
        System.arraycopy(sha256b, 8, aesKey, 8, 16)
        System.arraycopy(sha256a, 24, aesKey, 24, 8)

        val aesIv = ByteArray(32)
        System.arraycopy(sha256b, 0, aesIv, 0, 8)
        System.arraycopy(sha256a, 8, aesIv, 8, 16)
        System.arraycopy(sha256b, 24, aesIv, 24, 8)

        return aesKey to aesIv
    }

    fun computeMsgKey(authKey: ByteArray, plaintext: ByteArray, fromClient: Boolean): ByteArray {
        val x = if (fromClient) 0 else 8
        val large = sha256(authKey.copyOfRange(88 + x, 88 + x + 32), plaintext)
        return large.copyOfRange(8, 24)
    }

    fun computeAuthKeyId(authKey: ByteArray): Long {
        val hash = sha1(authKey)
        return ByteBuffer.wrap(hash, 12, 8).order(ByteOrder.LITTLE_ENDIAN).long
    }

    /**
     * MTProto RSA_PAD encryption (modern Telegram spec) with automatic < n retry.
     */
    fun rsaEncryptPad(data: ByteArray, key: TelegramRsaKey): ByteArray {
        require(data.size <= 144) { "p_q_inner_data too large for RSA_PAD (${data.size} bytes)" }
        val paddingLen = 192 - data.size
        repeat(20) {
            val dataWithPadding = data + randomBytes(paddingLen)
            val dataPadReversed = dataWithPadding.reversedArray()
            val tempKey = randomBytes(32)
            val dataWithHash = dataPadReversed + sha256(tempKey, dataWithPadding)
            val aesEncrypted = aesIgeEncrypt(dataWithHash, tempKey, ByteArray(32))
            val aesHash = sha256(aesEncrypted)
            val tempKeyXor = ByteArray(32) { i -> (tempKey[i].toInt() xor aesHash[i].toInt()).toByte() }
            val keyAesEncrypted = tempKeyXor + aesEncrypted
            val bigVal = BigInteger(1, keyAesEncrypted)
            if (bigVal < key.n) {
                val encrypted = bigVal.modPow(key.e, key.n)
                return encrypted.toFixedBytes(256)
            }
        }
        throw IllegalStateException("Failed to generate RSA_PAD block smaller than modulus")
    }

    /**
     * Legacy MTProto RSA encryption fallback (SHA1(data) + data + random_pad).
     */
    fun rsaEncryptLegacy(data: ByteArray, key: TelegramRsaKey): ByteArray {
        val hash = sha1(data)
        val total = ByteArray(255)
        System.arraycopy(hash, 0, total, 0, 20)
        System.arraycopy(data, 0, total, 20, data.size)
        val padLen = 255 - 20 - data.size
        if (padLen > 0) {
            System.arraycopy(randomBytes(padLen), 0, total, 20 + data.size, padLen)
        }
        val encrypted = BigInteger(1, total).modPow(key.e, key.n)
        return encrypted.toFixedBytes(256)
    }

    /**
     * Factorizes a 64-bit semiprime pq into (p, q) with p <= q using Pollard's rho (Brent).
     */
    fun factorizePq(pqBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val pq = BigInteger(1, pqBytes).toLong()
        require(pq > 3L) { "Invalid PQ value" }
        val factor = pollardRhoBrent(pq)
        val other = pq / factor
        val p = minOf(factor, other)
        val q = maxOf(factor, other)
        return BigInteger.valueOf(p).toUnsignedBytes() to BigInteger.valueOf(q).toUnsignedBytes()
    }

    private fun pollardRhoBrent(n: Long): Long {
        if (n % 2L == 0L) return 2L
        val bigN = BigInteger.valueOf(n)
        for (attempt in 1..20) {
            var y = (attempt * 17L + 1L) % n
            val c = (attempt * 31L + 3L) % n
            val m = 128L
            var g = 1L
            var r = 1L
            var q = 1L
            var x = 0L
            var ys = 0L

            while (g == 1L) {
                x = y
                for (i in 0 until r) {
                    y = mulMod(y, y, n, bigN)
                    y = (y + c) % n
                }
                var k = 0L
                while (k < r && g == 1L) {
                    ys = y
                    val limit = minOf(m, r - k)
                    for (i in 0 until limit) {
                        y = mulMod(y, y, n, bigN)
                        y = (y + c) % n
                        val diff = if (x > y) x - y else y - x
                        q = mulMod(q, diff, n, bigN)
                    }
                    g = gcd(q, n)
                    k += m
                }
                r *= 2L
            }

            if (g == n) {
                do {
                    ys = mulMod(ys, ys, n, bigN)
                    ys = (ys + c) % n
                    val diff = if (x > ys) x - ys else ys - x
                    g = gcd(diff, n)
                } while (g == 1L)
            }

            if (g in 2 until n) return g
        }
        throw IllegalStateException("Could not factorize PQ")
    }

    private fun mulMod(a: Long, b: Long, mod: Long, bigMod: BigInteger): Long =
        BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)).mod(bigMod).toLong()

    private fun gcd(a0: Long, b0: Long): Long {
        var a = a0
        var b = b0
        while (b != 0L) {
            val t = a % b
            a = b
            b = t
        }
        return if (a < 0) -a else a
    }

    /**
     * Computes Telegram 2FA SRP-6a proof (A and M1) using PBKDF2-HMAC-SHA512 (100,000 iterations).
     */
    fun computeSrpCheck(password: String, info: TwoFaPasswordInfo): SrpProof {
        val p = BigInteger(1, info.p)
        val g = BigInteger.valueOf(info.g.toLong())
        val gB = BigInteger(1, info.srpB)

        // Cryptographic safety checks per Telegram SRP spec
        require(gB > BigInteger.ZERO && gB < p) { "Invalid SRP B parameter" }
        val pBytes = p.toFixedBytes(256)
        val gBytes = g.toFixedBytes(256)
        val bBytes = gB.toFixedBytes(256)

        fun sh(data: ByteArray, salt: ByteArray): ByteArray = sha256(salt, data, salt)

        val passwordBytes = password.toByteArray(Charsets.UTF_8)
        val ph1 = sh(sh(passwordBytes, info.salt1), info.salt2)
        val pbkdf = pbkdf2HmacSha512(ph1, info.salt1, 100_000, 64)
        val ph2 = sh(pbkdf, info.salt2)

        val x = BigInteger(1, ph2)
        val v = g.modPow(x, p)

        val k = BigInteger(1, sha256(pBytes, gBytes))
        val a = BigInteger(1, randomBytes(256))
        val gA = g.modPow(a, p)
        val aBytes = gA.toFixedBytes(256)

        val u = BigInteger(1, sha256(aBytes, bBytes))
        require(u > BigInteger.ZERO) { "Invalid SRP u parameter" }

        val kv = k.multiply(v).mod(p)
        var t = gB.subtract(kv).mod(p)
        if (t < BigInteger.ZERO) t = t.add(p)

        val exp = a.add(u.multiply(x))
        val sA = t.modPow(exp, p)
        val kA = sha256(sA.toFixedBytes(256))

        val hp = sha256(pBytes)
        val hg = sha256(gBytes)
        val hXor = ByteArray(32) { i -> (hp[i].toInt() xor hg[i].toInt()).toByte() }
        val m1 = sha256(hXor, sha256(info.salt1), sha256(info.salt2), aBytes, bBytes, kA)

        return SrpProof(
            srpId = info.srpId,
            aBytes = aBytes,
            m1Bytes = m1,
        )
    }
}

fun BigInteger.toUnsignedBytes(): ByteArray {
    val raw = toByteArray()
    return if (raw.size > 1 && raw[0] == 0.toByte()) {
        raw.copyOfRange(1, raw.size)
    } else {
        raw
    }
}

fun BigInteger.toFixedBytes(length: Int): ByteArray {
    val unsigned = toUnsignedBytes()
    if (unsigned.size == length) return unsigned
    if (unsigned.size > length) return unsigned.copyOfRange(unsigned.size - length, unsigned.size)
    val padded = ByteArray(length)
    System.arraycopy(unsigned, 0, padded, length - unsigned.size, unsigned.size)
    return padded
}

fun hexToBytes(hex: String): ByteArray {
    val clean = hex.replace(" ", "").replace("\n", "")
    val result = ByteArray(clean.length / 2)
    for (i in result.indices) {
        val idx = i * 2
        result[i] = clean.substring(idx, idx + 2).toInt(16).toByte()
    }
    return result
}
