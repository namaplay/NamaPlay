package com.namaplay.app.utils

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Round 53, item 6 — encrypted secure backup (device-only, no account).
 *
 * This is a thin encryption WRAPPER around the existing plain backup
 * JSON (see [BackupUtils]): the exact same JSON text that plain export
 * writes is encrypted here, and import decrypts back to that text and
 * then runs the existing, unchanged import path. Nothing about the
 * backup contents changes.
 *
 * Scheme (standard practice, platform primitives only — no invented
 * crypto):
 * - KDF: PBKDF2-HMAC-SHA256, [DEFAULT_ITERATIONS] iterations (the OWASP
 *   recommendation for PBKDF2-HMAC-SHA256), 16-byte random salt,
 *   256-bit derived key. The password is encoded as UTF-8 bytes first,
 *   so Persian / emoji passwords derive identically on every device.
 *   PBKDF2 itself is computed over [Mac] "HmacSHA256" (RFC 8018)
 *   because `SecretKeyFactory` "PBKDF2WithHmacSHA256" only exists on
 *   API 26+ and minSdk is 24, and because PBEKeySpec's char-to-byte
 *   conversion differs between Android and the JVM (it would mangle
 *   non-ASCII passwords). The output is byte-identical to the JCA
 *   implementation for ASCII passwords — a unit test pins that.
 * - Cipher: AES-256-GCM ("AES/GCM/NoPadding"), 12-byte random IV,
 *   128-bit authentication tag. The envelope header (version, KDF,
 *   iterations, salt, cipher, IV) is bound as GCM additional
 *   authenticated data, so tampering with any header field also fails
 *   authentication instead of being silently honoured.
 * - Salt and IV are fresh [SecureRandom] values per file, so exporting
 *   the same data twice with the same password yields unrelated files.
 *
 * File format: a self-describing JSON envelope (extension `.npbak`),
 * e.g.
 * ```
 * {
 *     "namaplayEncryptedBackup": 1,
 *     "kdf": "PBKDF2-HMAC-SHA256",
 *     "iterations": 600000,
 *     "salt": "<base64, 16 bytes>",
 *     "cipher": "AES-256-GCM",
 *     "iv": "<base64, 12 bytes>",
 *     "ciphertext": "<base64, ciphertext with the GCM tag appended>"
 * }
 * ```
 * The magic field name lets import tell an encrypted file from a plain
 * backup JSON, and every parameter needed to decrypt travels inside
 * the file, so a future version can raise the iteration count (or add
 * a new envelope version) without breaking old files.
 *
 * Base64 is coded here instead of `android.util.Base64` /
 * `java.util.Base64` (the latter is API 26+ on Android) so this file
 * stays pure JVM and unit-testable; it is RFC 4648, standard alphabet,
 * with padding, cross-checked against the JDK codec in tests.
 *
 * The password is never stored anywhere: it lives in the dialog state
 * and in wiped byte arrays for the duration of one encrypt/decrypt.
 */
object BackupCrypto {

    /** Envelope format version written by this build. */
    const val ENVELOPE_VERSION = 1

    /** Magic top-level field that marks a file as an encrypted backup. */
    const val MAGIC_FIELD = "namaplayEncryptedBackup"

    const val KDF_NAME = "PBKDF2-HMAC-SHA256"
    const val CIPHER_NAME = "AES-256-GCM"

    /** OWASP-recommended iteration count for PBKDF2-HMAC-SHA256. */
    const val DEFAULT_ITERATIONS = 600_000

    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val KEY_BYTES = 32
    const val TAG_BITS = 128

    /**
     * Minimum password length for a NEW encrypted export (round 54,
     * item 3; raised from 6). One of the [BackupPasswordRules]; the
     * import password field has no rules — an existing file must open
     * with whatever password it was created with.
     */
    const val MIN_PASSWORD_LENGTH = 10

    // Import-side sanity bounds. A crafted file claiming e.g. two
    // billion iterations would otherwise hang the import for hours;
    // anything outside these bounds is rejected as malformed before
    // any key derivation runs.
    private const val MAX_ITERATIONS = 5_000_000
    private const val MIN_SALT_BYTES = 8
    private const val MAX_SALT_BYTES = 64
    private const val MIN_IV_BYTES = 8
    private const val MAX_IV_BYTES = 32

    private val envelopeJson = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val secureRandom = SecureRandom()

    @Serializable
    private data class Envelope(
        val namaplayEncryptedBackup: Int,
        val kdf: String,
        val iterations: Int,
        val salt: String,
        val cipher: String,
        val iv: String,
        val ciphertext: String
    )

    sealed class DecryptResult {
        /** Decrypted plain backup JSON, ready for the existing import path. */
        data class Success(val plainJson: String) : DecryptResult()

        /**
         * GCM authentication failed. A wrong password and a tampered /
         * corrupted ciphertext are indistinguishable by design, so they
         * share this result and one user-facing message.
         */
        object WrongPassword : DecryptResult()

        /** Recognisably an encrypted backup, but a version/KDF/cipher this build cannot read. */
        object UnsupportedVersion : DecryptResult()

        /** Claims to be an encrypted backup but is structurally broken. */
        object Malformed : DecryptResult()
    }

    /**
     * True when [text] is an encrypted-backup envelope (any version).
     * Never throws; plain backup JSON and garbage both return false.
     */
    fun isEncryptedBackup(text: String): Boolean {
        // Cheap pre-check so a large plain backup is not fully parsed
        // twice; the parse below still confirms the magic is a real
        // top-level field, not a string inside the backup data.
        if (!text.contains("\"$MAGIC_FIELD\"")) return false
        return try {
            envelopeJson.parseToJsonElement(cleanEnvelopeText(text))
                .jsonObject.containsKey(MAGIC_FIELD)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Encrypts [plainJson] under [password] and returns the envelope
     * text to write to the `.npbak` file.
     *
     * @throws IllegalArgumentException if the password is empty (the UI
     * enforces [MIN_PASSWORD_LENGTH] before this is ever called).
     */
    fun encryptBackupJson(
        plainJson: String,
        password: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        require(password.isNotEmpty()) { "Encrypted backup password must not be empty" }
        require(iterations in 1..MAX_ITERATIONS) { "Iteration count out of range" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val saltB64 = base64Encode(salt)
        val ivB64 = base64Encode(iv)
        val keyBytes = deriveKey(password, salt, iterations)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(
                headerAad(ENVELOPE_VERSION, KDF_NAME, iterations, saltB64, CIPHER_NAME, ivB64)
            )
            val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
            return envelopeJson.encodeToString(
                Envelope(
                    namaplayEncryptedBackup = ENVELOPE_VERSION,
                    kdf = KDF_NAME,
                    iterations = iterations,
                    salt = saltB64,
                    cipher = CIPHER_NAME,
                    iv = ivB64,
                    ciphertext = base64Encode(ciphertext)
                )
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    /**
     * Decrypts an envelope produced by [encryptBackupJson]. Never
     * throws: every failure is a [DecryptResult] the UI can message,
     * and no local data has been touched at this point — the caller
     * only feeds [DecryptResult.Success.plainJson] into the existing
     * import, which validates before writing anything.
     */
    fun decryptBackupJson(envelopeText: String, password: String): DecryptResult {
        val envelope = try {
            val root = envelopeJson.parseToJsonElement(cleanEnvelopeText(envelopeText))
                .jsonObject
            val version = root[MAGIC_FIELD]?.jsonPrimitive?.intOrNull
                ?: return DecryptResult.Malformed
            if (version != ENVELOPE_VERSION) return DecryptResult.UnsupportedVersion
            envelopeJson.decodeFromJsonElement(Envelope.serializer(), root)
        } catch (e: Exception) {
            return DecryptResult.Malformed
        }
        if (envelope.kdf != KDF_NAME || envelope.cipher != CIPHER_NAME) {
            return DecryptResult.UnsupportedVersion
        }
        if (envelope.iterations !in 1..MAX_ITERATIONS) return DecryptResult.Malformed
        val salt = base64DecodeOrNull(envelope.salt) ?: return DecryptResult.Malformed
        val iv = base64DecodeOrNull(envelope.iv) ?: return DecryptResult.Malformed
        val ciphertext = base64DecodeOrNull(envelope.ciphertext)
            ?: return DecryptResult.Malformed
        if (salt.size !in MIN_SALT_BYTES..MAX_SALT_BYTES) return DecryptResult.Malformed
        if (iv.size !in MIN_IV_BYTES..MAX_IV_BYTES) return DecryptResult.Malformed
        // At minimum the 16-byte GCM tag plus one plaintext byte.
        if (ciphertext.size <= TAG_BITS / 8) return DecryptResult.Malformed
        if (password.isEmpty()) return DecryptResult.WrongPassword

        val keyBytes = deriveKey(password, salt, envelope.iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(TAG_BITS, iv)
            )
            cipher.updateAAD(
                headerAad(
                    envelope.namaplayEncryptedBackup, envelope.kdf,
                    envelope.iterations, envelope.salt.filterNot { it.isWhitespace() },
                    envelope.cipher, envelope.iv.filterNot { it.isWhitespace() }
                )
            )
            val plain = cipher.doFinal(ciphertext)
            DecryptResult.Success(String(plain, Charsets.UTF_8))
        } catch (e: AEADBadTagException) {
            DecryptResult.WrongPassword
        } catch (e: Exception) {
            DecryptResult.Malformed
        } finally {
            keyBytes.fill(0)
        }
    }

    /** Trims whitespace and a leading UTF-8 BOM some editors add. */
    private fun cleanEnvelopeText(text: String): String =
        text.trim().removePrefix("\uFEFF").trim()

    /** Canonical header string bound into the GCM tag as AAD. */
    private fun headerAad(
        version: Int,
        kdf: String,
        iterations: Int,
        saltB64: String,
        cipher: String,
        ivB64: String
    ): ByteArray =
        "namaplay-encrypted-backup|$version|$kdf|$iterations|$saltB64|$cipher|$ivB64"
            .toByteArray(Charsets.UTF_8)

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val passwordBytes = password.toByteArray(Charsets.UTF_8)
        try {
            return pbkdf2HmacSha256(passwordBytes, salt, iterations, KEY_BYTES)
        } finally {
            passwordBytes.fill(0)
        }
    }

    /**
     * PBKDF2-HMAC-SHA256 (RFC 8018) over the platform [Mac] primitive.
     * Public so tests can pin it against the JCA implementation and
     * published vectors; see the class KDoc for why this is not
     * `SecretKeyFactory`.
     */
    fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        derivedKeyLength: Int
    ): ByteArray {
        require(password.isNotEmpty()) { "PBKDF2 password must not be empty" }
        require(iterations >= 1) { "PBKDF2 iterations must be >= 1" }
        require(derivedKeyLength >= 1) { "PBKDF2 derived key length must be >= 1" }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hashLength = mac.macLength
        val blockCount = (derivedKeyLength + hashLength - 1) / hashLength
        val derived = ByteArray(blockCount * hashLength)
        val blockIndex = ByteArray(4)
        for (block in 1..blockCount) {
            // U1 = PRF(password, salt || INT32BE(block))
            blockIndex[0] = (block ushr 24).toByte()
            blockIndex[1] = (block ushr 16).toByte()
            blockIndex[2] = (block ushr 8).toByte()
            blockIndex[3] = block.toByte()
            mac.update(salt)
            var u = mac.doFinal(blockIndex) // doFinal resets the Mac, same key
            val t = u.copyOf()
            // Uc = PRF(password, Uc-1); T = U1 xor U2 xor ... xor Uc
            repeat(iterations - 1) {
                u = mac.doFinal(u)
                for (i in t.indices) t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
            }
            t.copyInto(derived, (block - 1) * hashLength)
            t.fill(0)
            u.fill(0)
        }
        return derived.copyOf(derivedKeyLength)
    }

    // ---- RFC 4648 Base64 (standard alphabet, padded) ----
    // Hand-coded only because neither platform codec is usable here
    // (see class KDoc); tests cross-check it against java.util.Base64.

    private const val BASE64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun base64Encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i + 3 <= data.size) {
            val n = (data[i].toInt() and 0xFF shl 16) or
                (data[i + 1].toInt() and 0xFF shl 8) or
                (data[i + 2].toInt() and 0xFF)
            out.append(BASE64_ALPHABET[n ushr 18])
            out.append(BASE64_ALPHABET[n ushr 12 and 0x3F])
            out.append(BASE64_ALPHABET[n ushr 6 and 0x3F])
            out.append(BASE64_ALPHABET[n and 0x3F])
            i += 3
        }
        when (data.size - i) {
            1 -> {
                val n = data[i].toInt() and 0xFF shl 16
                out.append(BASE64_ALPHABET[n ushr 18])
                out.append(BASE64_ALPHABET[n ushr 12 and 0x3F])
                out.append("==")
            }
            2 -> {
                val n = (data[i].toInt() and 0xFF shl 16) or
                    (data[i + 1].toInt() and 0xFF shl 8)
                out.append(BASE64_ALPHABET[n ushr 18])
                out.append(BASE64_ALPHABET[n ushr 12 and 0x3F])
                out.append(BASE64_ALPHABET[n ushr 6 and 0x3F])
                out.append('=')
            }
        }
        return out.toString()
    }

    /**
     * Strict decode (whitespace ignored); null on any invalid input
     * instead of throwing, so a corrupt envelope is a clean failure.
     */
    fun base64DecodeOrNull(text: String): ByteArray? {
        val clean = text.filterNot { it.isWhitespace() }
        if (clean.isEmpty() || clean.length % 4 != 0) return null
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray(clean.length / 4 * 3 - padding)
        var outIndex = 0
        var i = 0
        while (i < clean.length) {
            var n = 0
            for (j in 0 until 4) {
                val c = clean[i + j]
                val value = when {
                    c == '=' -> {
                        // Padding is only legal in the final group.
                        if (i + 4 != clean.length || j < 4 - padding) return null
                        0
                    }
                    else -> BASE64_ALPHABET.indexOf(c).also { if (it < 0) return null }
                }
                n = n shl 6 or value
            }
            if (outIndex < out.size) out[outIndex++] = (n ushr 16).toByte()
            if (outIndex < out.size) out[outIndex++] = (n ushr 8).toByte()
            if (outIndex < out.size) out[outIndex++] = n.toByte()
            i += 4
        }
        return out
    }
}

/**
 * Round 54, item 3 — password strength rules for a NEW encrypted
 * backup export, so a weak password cannot be chosen. The export
 * dialog shows each rule met/unmet live and keeps its button disabled
 * until every rule passes and the confirmation matches.
 *
 * Rules (all four required):
 * - at least [BackupCrypto.MIN_PASSWORD_LENGTH] (10) characters,
 * - at least one letter,
 * - at least one digit,
 * - at least one symbol (anything that is not a letter, digit or
 *   whitespace — e.g. ! @ # $ %).
 *
 * Deliberately script-agnostic: Persian letters count as letters and
 * Persian digits (۰۱۲۳…) count as digits, and there is no Latin
 * upper/lower-case requirement, so a strong Persian password is just
 * as acceptable as a Latin one. Length counts Unicode code points,
 * so an emoji counts once.
 *
 * These rules gate CREATING an encrypted backup only. Importing an
 * existing file accepts whatever password it was created with (older
 * files were allowed 6-character passwords) — nothing here is applied
 * on the import path, and the KDF/cipher are unchanged.
 */
object BackupPasswordRules {

    enum class Rule { LENGTH, LETTER, DIGIT, SYMBOL }

    /** Every rule, in the order the dialog lists them. */
    val ALL: List<Rule> = Rule.entries

    /** The subset of [ALL] that [password] already satisfies. */
    fun metRules(password: String): Set<Rule> {
        val met = mutableSetOf<Rule>()
        if (password.codePointCount(0, password.length) >=
            BackupCrypto.MIN_PASSWORD_LENGTH
        ) {
            met += Rule.LENGTH
        }
        var index = 0
        while (index < password.length) {
            val codePoint = password.codePointAt(index)
            when {
                Character.isLetter(codePoint) -> met += Rule.LETTER
                Character.isDigit(codePoint) -> met += Rule.DIGIT
                !Character.isWhitespace(codePoint) -> met += Rule.SYMBOL
            }
            index += Character.charCount(codePoint)
        }
        return met
    }

    /** True only when every rule passes. */
    fun isStrong(password: String): Boolean = metRules(password).size == ALL.size
}
