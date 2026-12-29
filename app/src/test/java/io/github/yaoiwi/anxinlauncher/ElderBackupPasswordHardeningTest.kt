package io.github.yaoiwi.anxinlauncher

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.3：备份口令加固（6~12 位字母数字 + 310,000 次 PBKDF2），并验证旧加密备份兼容。 */
class ElderBackupPasswordHardeningTest {

    /** 按旧版参数（100,000 次迭代、纯数字口令）构造真实可解密的旧信封 */
    private fun legacyEncrypt(plain: String, password: String, iterations: Int = 100_000): String {
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        val key =
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JSONObject()
            .put("type", ElderBackup.ENCRYPTED_TYPE)
            .put("version", ElderBackup.ENCRYPTED_VERSION)
            .put("kdf", "pbkdf2-sha256")
            .put("iterations", iterations)
            .put("cipher", "aes-256-gcm")
            .put("salt", b64.encodeToString(salt))
            .put("iv", b64.encodeToString(iv))
            .put("data", b64.encodeToString(sealed))
            .toString()
    }

    @Test
    fun newPassword_alphanumericRoundtripUsesStrongerKdf() {
        val plain = """{"note":"住址与病史"}"""
        val password = "AnXin2026ab"
        val envelope = ElderBackup.encrypt(plain, password)!!
        val meta = JSONObject(envelope)
        assertEquals(ElderBackup.CRYPTO_ITERATIONS, meta.getInt("iterations"))
        assertTrue(ElderBackup.CRYPTO_ITERATIONS >= 310_000)
        assertEquals(plain, ElderBackup.decrypt(envelope, password))
        assertNull(ElderBackup.decrypt(envelope, "AnXin2026ac"))
        assertFalse(ElderBackup.isValidPassword("AnXin2026ab!"))
    }

    @Test
    fun legacyNumericBackups_stillDecrypt() {
        val plain = """{"legacy":true}"""
        for (pwd in listOf("1234", "12345", "123456")) {
            val legacy = legacyEncrypt(plain, pwd)
            assertEquals(100_000, JSONObject(legacy).getInt("iterations"))
            assertEquals(plain, ElderBackup.decrypt(legacy, pwd))
            assertNull(ElderBackup.decrypt(legacy, "000000"))
        }
    }

    @Test
    fun decrypt_rejectsIterationsAboveWhitelist() {
        val plain = """{"a":1}"""
        val evil = legacyEncrypt(plain, "123456", iterations = 600_001)
        assertNull(ElderBackup.decrypt(evil, "123456"))
    }
}
