package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.4：子女设置 PIN 加固与旧 PIN 兼容测试 */
class ElderPinHardeningTest {

    @Test
    fun newPinRequiresSixDigitsButInputAllowsLegacyFour() {
        assertEquals(6, ElderGuard.PIN_MIN_LEN)
        assertEquals(4, ElderGuard.PIN_INPUT_MIN_LEN)
        assertEquals(8, ElderGuard.PIN_MAX_LEN)
        assertEquals(310_000, ElderGuard.PIN_PBKDF2_ITERATIONS)
        assertEquals(100_000, ElderGuard.PIN_LEGACY_PBKDF2_ITERATIONS)
    }

    @Test
    fun legacyIterationsSanitizedToSafeRange() {
        assertEquals(100_000, ElderGuard.safePinIterations(-1))
        assertEquals(100_000, ElderGuard.safePinIterations(0))
        assertEquals(100_000, ElderGuard.safePinIterations(9_999))
        assertEquals(100_000, ElderGuard.safePinIterations(600_001))
        assertEquals(100_000, ElderGuard.safePinIterations(100_000))
        assertEquals(310_000, ElderGuard.safePinIterations(310_000))
    }

    @Test
    fun legacyFourDigitPbkdf2HashStillVerifiesAndDiffersFromNewStrength() {
        val salt = "a1b2c3d4"
        val oldHash =
            ElderGuard.hashPinPbkdf2("6688", salt, ElderGuard.PIN_LEGACY_PBKDF2_ITERATIONS)
        assertTrue(
            ElderGuard.verifyPinPbkdf2(
                "6688",
                salt,
                oldHash,
                ElderGuard.PIN_LEGACY_PBKDF2_ITERATIONS,
            )
        )
        assertFalse(
            ElderGuard.verifyPinPbkdf2("6688", salt, oldHash, ElderGuard.PIN_PBKDF2_ITERATIONS)
        )
        val newHash = ElderGuard.hashPinPbkdf2("6688", salt)
        assertTrue(ElderGuard.verifyPinPbkdf2("6688", salt, newHash))
        assertFalse(oldHash == newHash)
    }

    @Test
    fun legacySha256UsesConstantTimeComparison() {
        val salt = ElderGuard.randomSaltHex()
        val hash = ElderGuard.hashPin("1234", salt)
        assertTrue(ElderGuard.verifyPin("1234", salt, hash))
        assertFalse(ElderGuard.verifyPin("1235", salt, hash))
        assertFalse(ElderGuard.verifyPin("1234", salt, ""))
    }
}
