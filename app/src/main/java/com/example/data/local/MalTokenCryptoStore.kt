package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class MalTokenBundle(
  val accessToken: String,
  val refreshToken: String,
  val expiresAtEpochMs: Long
) {
  fun isExpiredOrNearExpiry(nowMs: Long = System.currentTimeMillis()): Boolean {
    // Refresh proactively 5 minutes before actual expiry
    return accessToken.isBlank() || nowMs >= (expiresAtEpochMs - 300_000L)
  }
}

@Singleton
class MalTokenCryptoStore @Inject constructor(
  @ApplicationContext context: Context
) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  @Synchronized
  fun saveTokens(accessToken: String, refreshToken: String, expiresInSeconds: Long) {
    val expiresAt = System.currentTimeMillis() + expiresInSeconds.coerceAtLeast(60L) * 1000L
    val payload = JSONObject().apply {
      put("access_token", accessToken)
      put("refresh_token", refreshToken)
      put("expires_at", expiresAt)
    }.toString()
    val encrypted = encrypt(payload)
    prefs.edit().putString(KEY_ENC_TOKENS, encrypted).apply()
  }

  @Synchronized
  fun getTokens(): MalTokenBundle? {
    val raw = prefs.getString(KEY_ENC_TOKENS, null) ?: return null
    val decrypted = decrypt(raw) ?: run {
      prefs.edit().remove(KEY_ENC_TOKENS).apply()
      return null
    }
    return runCatching {
      val json = JSONObject(decrypted)
      val access = json.optString("access_token", "")
      val refresh = json.optString("refresh_token", "")
      val expiresAt = json.optLong("expires_at", 0L)
      if (access.isBlank()) null else MalTokenBundle(access, refresh, expiresAt)
    }.getOrNull()
  }

  @Synchronized
  fun hasTokens(): Boolean = getTokens() != null

  @Synchronized
  fun savePendingPkce(state: String, codeVerifier: String) {
    val payload = JSONObject().apply {
      put("state", state)
      put("code_verifier", codeVerifier)
      put("created_at", System.currentTimeMillis())
    }.toString()
    prefs.edit().putString(KEY_ENC_PKCE, encrypt(payload)).apply()
  }

  @Synchronized
  fun consumePendingPkce(): Pair<String, String>? {
    val raw = prefs.getString(KEY_ENC_PKCE, null) ?: return null
    prefs.edit().remove(KEY_ENC_PKCE).apply()
    val decrypted = decrypt(raw) ?: return null
    return runCatching {
      val json = JSONObject(decrypted)
      val createdAt = json.optLong("created_at", 0L)
      // Expire abandoned PKCE flows after 15 minutes
      if (System.currentTimeMillis() - createdAt > 15 * 60_000L) return null
      val state = json.optString("state", "")
      val verifier = json.optString("code_verifier", "")
      if (state.isBlank() || verifier.isBlank()) null else state to verifier
    }.getOrNull()
  }

  @Synchronized
  fun clearAll() {
    prefs.edit().clear().apply()
  }

  private fun getOrCreateAesKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) return existing.secretKey

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  private fun encrypt(plaintext: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
    val iv = cipher.iv
    val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
    val cipherB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
    return "$ivB64:$cipherB64"
  }

  private fun decrypt(stored: String): String? {
    return runCatching {
      val parts = stored.split(":", limit = 2)
      if (parts.size != 2) return null
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
      val plainBytes = cipher.doFinal(cipherBytes)
      String(plainBytes, StandardCharsets.UTF_8)
    }.getOrNull()
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "animeplay_mal_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFS_NAME = "animeplay_mal_secure"
    private const val KEY_ENC_TOKENS = "enc_tokens"
    private const val KEY_ENC_PKCE = "enc_pkce"
  }
}
