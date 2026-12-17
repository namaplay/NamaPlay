package com.namaplay.app.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Round 53, item 6 — encrypted secure backup.
 *
 * The encrypted file is a wrapper around the exact plain backup JSON:
 * PBKDF2-HMAC-SHA256 (600k iterations) + AES-256-GCM, random salt/IV
 * per file, header bound as GCM AAD. These tests pin the round-trip,
 * wrong-password and tamper rejection, plain-file detection (plain
 * import must keep working untouched), and the two hand-coded pieces
 * (PBKDF2 over Mac, RFC 4648 Base64) against the JDK implementations
 * and published vectors.
 *
 * Most tests encrypt with a low iteration count for speed; the
 * production default is pinned separately. Decryption reads the count
 * from the envelope, exactly like a real file.
 */
class BackupCryptoRound53Test {

    private val testIterations = 1_000

    // Shaped like a real plain backup (formatVersion 1), with Persian
    // text so UTF-8 handling is exercised end to end.
    private val plainBackupJson = """
        {
            "formatVersion": 1,
            "appVersion": "2.53.0",
            "exportedAt": 1765600000000,
            "favorites": [
                {"id": 42, "type": "movie", "title": "فیلم نمونه"}
            ],
            "searchHistory": ["جستجوی نمونه"]
        }
    """.trimIndent()

    private fun encrypt(
        plain: String = plainBackupJson,
        password: String = "correct horse battery"
    ): String = BackupCrypto.encryptBackupJson(plain, password, testIterations)

    private fun decryptSuccess(envelope: String, password: String): String {
        val result = BackupCrypto.decryptBackupJson(envelope, password)
        assertTrue("expected Success, was $result", result is BackupCrypto.DecryptResult.Success)
        return (result as BackupCrypto.DecryptResult.Success).plainJson
    }

    @Test
    fun encryptDecryptRoundTrip() {
        val envelope = encrypt()
        assertTrue(BackupCrypto.isEncryptedBackup(envelope))
        assertEquals(plainBackupJson, decryptSuccess(envelope, "correct horse battery"))
    }

    @Test
    fun decryptedJsonIsThePlainBackupImportExpects() {
        // The decrypted text goes into the existing importBackupJson
        // unchanged, so it must still carry formatVersion 1 at the top.
        val decrypted = decryptSuccess(encrypt(), "correct horse battery")
        val root = Json.parseToJsonElement(decrypted).jsonObject
        assertEquals(1, root["formatVersion"]?.jsonPrimitive?.intOrNull)
    }

    @Test
    fun envelopeDoesNotLeakPlaintext() {
        val envelope = encrypt()
        assertFalse(envelope.contains("فیلم نمونه"))
        assertFalse(envelope.contains("formatVersion"))
        assertFalse(envelope.contains("correct horse"))
    }

    @Test
    fun productionDefaultsAreStrongAndSelfDescribing() {
        val envelope = BackupCrypto.encryptBackupJson(plainBackupJson, "رمز عبور قوی")
        val root = Json.parseToJsonElement(envelope).jsonObject
        assertEquals(
            BackupCrypto.ENVELOPE_VERSION,
            root[BackupCrypto.MAGIC_FIELD]?.jsonPrimitive?.intOrNull
        )
        assertEquals(
            BackupCrypto.KDF_NAME,
            root["kdf"]?.jsonPrimitive?.content
        )
        assertEquals(
            BackupCrypto.CIPHER_NAME,
            root["cipher"]?.jsonPrimitive?.content
        )
        assertEquals(
            600_000,
            root["iterations"]?.jsonPrimitive?.intOrNull
        )
        // Salt / IV sizes, decoded with the JDK codec (not ours).
        assertEquals(16, Base64.getDecoder().decode(root["salt"]!!.jsonPrimitive.content).size)
        assertEquals(12, Base64.getDecoder().decode(root["iv"]!!.jsonPrimitive.content).size)
        assertEquals(plainBackupJson, decryptSuccess(envelope, "رمز عبور قوی"))
    }

    @Test
    fun samePasswordExportsUnrelatedFiles() {
        val first = encrypt()
        val second = encrypt()
        assertNotEquals(first, second)
        assertEquals(plainBackupJson, decryptSuccess(first, "correct horse battery"))
        assertEquals(plainBackupJson, decryptSuccess(second, "correct horse battery"))
    }

    @Test
    fun persianAndEmojiPasswordRoundTrips() {
        val password = "رمزعبور۱۲۳ 🔐"
        val envelope = encrypt(password = password)
        assertEquals(plainBackupJson, decryptSuccess(envelope, password))
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(envelope, "رمزعبور۱۲۳")
        )
    }

    @Test
    fun wrongPasswordRejected() {
        val envelope = encrypt()
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(envelope, "wrong password")
        )
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(envelope, "")
        )
    }

    @Test
    fun tamperedCiphertextRejected() {
        val envelope = encrypt()
        val tampered = flipFirstCharOfField(envelope, "ciphertext")
        assertNotEquals(envelope, tampered)
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(tampered, "correct horse battery")
        )
    }

    @Test
    fun tamperedHeaderRejected() {
        val envelope = encrypt()
        // Iteration count is bound as GCM AAD (and changes the key).
        val iterationsTampered = envelope.replace(
            "\"iterations\": $testIterations", "\"iterations\": ${testIterations + 1}"
        )
        assertNotEquals(envelope, iterationsTampered)
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(iterationsTampered, "correct horse battery")
        )
        // Salt likewise.
        val saltTampered = flipFirstCharOfField(envelope, "salt")
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(saltTampered, "correct horse battery")
        )
        // IV likewise.
        val ivTampered = flipFirstCharOfField(envelope, "iv")
        assertEquals(
            BackupCrypto.DecryptResult.WrongPassword,
            BackupCrypto.decryptBackupJson(ivTampered, "correct horse battery")
        )
    }

    @Test
    fun plainBackupIsNotDetectedAsEncrypted() {
        // Plain import keeps working: a plain backup JSON is never
        // mistaken for an envelope, even if the magic name appears
        // inside its data (e.g. a search-history entry).
        assertFalse(BackupCrypto.isEncryptedBackup(plainBackupJson))
        val tricky = """{"formatVersion":1,"searchHistory":["\"namaplayEncryptedBackup\""]}"""
        assertFalse(BackupCrypto.isEncryptedBackup(tricky))
        assertFalse(BackupCrypto.isEncryptedBackup(""))
        assertFalse(BackupCrypto.isEncryptedBackup("not json at all"))
        assertFalse(BackupCrypto.isEncryptedBackup("{}"))
        assertFalse(BackupCrypto.isEncryptedBackup("""{"namaplayEncryptedBackup":"""))
    }

    @Test
    fun unsupportedEnvelopeVersionAndKdfRejectedCleanly() {
        val envelope = encrypt()
        val futureVersion = envelope.replace(
            "\"namaplayEncryptedBackup\": 1", "\"namaplayEncryptedBackup\": 2"
        )
        assertTrue(BackupCrypto.isEncryptedBackup(futureVersion))
        assertEquals(
            BackupCrypto.DecryptResult.UnsupportedVersion,
            BackupCrypto.decryptBackupJson(futureVersion, "correct horse battery")
        )
        val otherKdf = envelope.replace("PBKDF2-HMAC-SHA256", "scrypt")
        assertEquals(
            BackupCrypto.DecryptResult.UnsupportedVersion,
            BackupCrypto.decryptBackupJson(otherKdf, "correct horse battery")
        )
    }

    @Test
    fun malformedEnvelopesRejectedCleanly() {
        val envelope = encrypt()
        // Truncated file.
        assertEquals(
            BackupCrypto.DecryptResult.Malformed,
            BackupCrypto.decryptBackupJson(envelope.dropLast(40), "correct horse battery")
        )
        // Corrupt Base64 in the ciphertext.
        val badBase64 = envelope.replace(
            Regex("\"ciphertext\": \"[^\"]*\""), "\"ciphertext\": \"!!!not-base64!!!\""
        )
        assertEquals(
            BackupCrypto.DecryptResult.Malformed,
            BackupCrypto.decryptBackupJson(badBase64, "correct horse battery")
        )
        // Absurd iteration count: rejected before any derivation runs,
        // so a crafted file cannot hang the import.
        val hugeIterations = envelope.replace(
            "\"iterations\": $testIterations", "\"iterations\": 2000000000"
        )
        assertEquals(
            BackupCrypto.DecryptResult.Malformed,
            BackupCrypto.decryptBackupJson(hugeIterations, "correct horse battery")
        )
        // Missing fields / not an envelope at all.
        assertEquals(
            BackupCrypto.DecryptResult.Malformed,
            BackupCrypto.decryptBackupJson("""{"namaplayEncryptedBackup":1}""", "x")
        )
        assertEquals(
            BackupCrypto.DecryptResult.Malformed,
            BackupCrypto.decryptBackupJson(plainBackupJson, "correct horse battery")
        )
    }

    @Test
    fun emptyPasswordCannotEncrypt() {
        try {
            BackupCrypto.encryptBackupJson(plainBackupJson, "", testIterations)
            fail("empty password must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun pbkdf2MatchesPublishedVectors() {
        // RFC 7914 PBKDF2-HMAC-SHA256 vectors, password "password", salt "salt".
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            BackupCrypto.pbkdf2HmacSha256(
                "password".toByteArray(), "salt".toByteArray(), 1, 32
            ).toHex()
        )
        assertEquals(
            "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a",
            BackupCrypto.pbkdf2HmacSha256(
                "password".toByteArray(), "salt".toByteArray(), 4096, 32
            ).toHex()
        )
    }

    @Test
    fun pbkdf2MatchesJcaImplementation() {
        val password = "correct horse battery"
        val salt = ByteArray(16) { it.toByte() }
        val jca = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 5_000, 256))
            .encoded
        val ours = BackupCrypto.pbkdf2HmacSha256(
            password.toByteArray(Charsets.UTF_8), salt, 5_000, 32
        )
        assertEquals(jca.toHex(), ours.toHex())
    }

    @Test
    fun base64MatchesJdkCodec() {
        val jdk = Base64.getEncoder()
        for (length in 0..64) {
            val data = ByteArray(length) { (it * 37 + length).toByte() }
            assertEquals(jdk.encodeToString(data), BackupCrypto.base64Encode(data))
            if (length > 0) {
                assertEquals(
                    data.toHex(),
                    BackupCrypto.base64DecodeOrNull(jdk.encodeToString(data))!!.toHex()
                )
            }
        }
        // Whitespace in a stored field is tolerated.
        assertEquals(
            "hello".toByteArray().toHex(),
            BackupCrypto.base64DecodeOrNull("aGVs\nbG8=")!!.toHex()
        )
        // Invalid input is a clean null, never an exception or garbage.
        assertNull(BackupCrypto.base64DecodeOrNull(""))
        assertNull(BackupCrypto.base64DecodeOrNull("!!!"))
        assertNull(BackupCrypto.base64DecodeOrNull("abc"))
        assertNull(BackupCrypto.base64DecodeOrNull("ab=c"))
        assertNull(BackupCrypto.base64DecodeOrNull("aGVsbG8=extra"))
    }

    /** Flips the first Base64 char of a string field to a different valid char. */
    private fun flipFirstCharOfField(envelope: String, field: String): String {
        val regex = Regex("(\"$field\": \")([A-Za-z0-9+/])")
        return regex.replace(envelope) { match ->
            val flipped = if (match.groupValues[2] == "A") "B" else "A"
            match.groupValues[1] + flipped
        }
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }
}
