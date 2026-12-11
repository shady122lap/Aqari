package com.aqari.app.security

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * تخزين الرقم السري: PBKDF2-HMAC-SHA256 مع Salt عشوائي،
 * ثم يُشفَّر الناتج (salt + hash) بمفتاح Keystore قبل حفظه.
 * لا يُحفظ الرقم السري نفسه أبداً.
 */
@Singleton
class PinStore @Inject constructor(
    @ApplicationContext context: Context,
    private val crypto: KeystoreCrypto
) {
    private val prefs = context.getSharedPreferences("aqari_security", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.contains(KEY_PIN)

    fun setPin(pin: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val blob = crypto.encrypt(salt + derive(pin, salt))
        prefs.edit()
            .putString(KEY_PIN, Base64.encodeToString(blob, Base64.NO_WRAP))
            .commit()
    }

    fun verify(pin: String): Boolean = try {
        val stored = prefs.getString(KEY_PIN, null)
        if (stored == null) {
            false
        } else {
            val plain = crypto.decrypt(Base64.decode(stored, Base64.NO_WRAP))
            val salt = plain.copyOfRange(0, SALT_BYTES)
            val expected = plain.copyOfRange(SALT_BYTES, plain.size)
            MessageDigest.isEqual(expected, derive(pin, salt))
        }
    } catch (e: Exception) {
        false
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    // ---- الحماية من التخمين ----
    fun lockRemainingMs(): Long =
        maxOf(0L, prefs.getLong(KEY_LOCK_UNTIL, 0L) - System.currentTimeMillis())

    fun registerFailure() {
        val fails = prefs.getInt(KEY_FAILS, 0) + 1
        val editor = prefs.edit().putInt(KEY_FAILS, fails)
        if (fails >= FREE_ATTEMPTS) {
            val exp = minOf(fails - FREE_ATTEMPTS, 5)
            val delayMs = minOf(30_000L shl exp, 15 * 60_000L)
            editor.putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + delayMs)
        }
        editor.commit()
    }

    fun resetFailures() {
        prefs.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCK_UNTIL, 0L).commit()
    }

    // ---- البصمة ----
    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIO, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BIO, value).commit()
        }

    private companion object {
        const val KEY_PIN = "pin_blob"
        const val KEY_FAILS = "fail_count"
        const val KEY_LOCK_UNTIL = "lock_until"
        const val KEY_BIO = "biometric_enabled"
        const val SALT_BYTES = 16
        const val ITERATIONS = 150_000
        const val FREE_ATTEMPTS = 5
    }
}
