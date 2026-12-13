package com.example.enterprise

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

object SecurityCryptoUtils {

    private val BASE32_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray()

    /**
     * Validates a 15-digit numeric IMEI format matching Firestore rules.
     */
    fun isValidImeiFormat15(imei: String): Boolean {
        return imei.trim().matches(Regex("^[0-9]{15}$"))
    }

    /**
     * Validates a 15-digit IMEI using format and Luhn check digit verification.
     * Note: IMEI is strictly a hardware identifier for financing records, NOT an authentication credential.
     */
    fun isValidImei15(imei: String): Boolean {
        val cleaned = imei.trim()
        if (!isValidImeiFormat15(cleaned)) return false
        var sum = 0
        for (i in 0 until 14) {
            var digit = cleaned[i] - '0'
            if (i % 2 == 1) {
                digit *= 2
                if (digit > 9) digit -= 9
            }
            sum += digit
        }
        val checkDigit = (10 - (sum % 10)) % 10
        return checkDigit == (cleaned[14] - '0')
    }

    fun generateTwoFactorSecret(): String {
        val bytes = ByteArray(10)
        SecureRandom().nextBytes(bytes)
        val sb = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                sb.append(BASE32_CHARS[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            sb.append(BASE32_CHARS[index])
        }
        return sb.toString()
    }

    fun computeCurrentTotp(base32Secret: String, timeMillis: Long = System.currentTimeMillis()): String {
        val keyBytes = decodeBase32(base32Secret)
        if (keyBytes.isEmpty()) return "000000"
        val timeStep = timeMillis / 30_000L
        return generateHotp(keyBytes, timeStep)
    }

    fun verifyTotp(base32Secret: String, code: String, timeMillis: Long = System.currentTimeMillis()): Boolean {
        val cleaned = code.trim()
        if (!cleaned.matches(Regex("^[0-9]{6}$"))) return false
        val keyBytes = decodeBase32(base32Secret)
        if (keyBytes.isEmpty()) return false
        val currentStep = timeMillis / 30_000L
        for (offset in -1L..1L) {
            if (generateHotp(keyBytes, currentStep + offset) == cleaned) {
                return true
            }
        }
        return false
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateCommandVerificationToken(
        actorUid: String,
        deviceId: String,
        command: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val raw = "$actorUid|$deviceId|$command|$timestampMillis"
        val digest = sha256Hex(raw).take(16).uppercase()
        return "MW-CMD-$digest"
    }

    private fun generateHotp(secret: ByteArray, counter: Long): String {
        val data = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(secret, "HmacSHA1"))
        val hash = mac.doFinal(data)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 10.0.pow(6).toInt()
        return "%06d".format(otp)
    }

    private fun decodeBase32(input: String): ByteArray {
        val cleaned = input.uppercase().replace("=", "").replace(" ", "")
        val output = mutableListOf<Byte>()
        var buffer = 0
        var bitsLeft = 0
        for (ch in cleaned) {
            val value = BASE32_CHARS.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                output.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return output.toByteArray()
    }
}
