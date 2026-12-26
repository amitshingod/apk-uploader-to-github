package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class RepoDefaults(
    val owner: String = DEFAULT_OWNER,
    val repo: String = DEFAULT_REPO,
    val branch: String = DEFAULT_BRANCH,
) {
    companion object {
        const val DEFAULT_OWNER = "amitshingod"
        const val DEFAULT_REPO = "AMITKODE-APPS"
        const val DEFAULT_BRANCH = "main"
    }
}

/**
 * Stores the GitHub Personal Access Token encrypted with an Android Keystore
 * AES-256-GCM key, and stores non-sensitive repository defaults locally.
 * No secrets are ever hardcoded or logged.
 */
class SecureTokenStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveToken(rawToken: String): Boolean {
        val trimmed = rawToken.trim()
        if (trimmed.isEmpty()) {
            clearToken()
            return true
        }
        return runCatching {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit().putString(KEY_TOKEN_CIPHERTEXT, encoded).apply()
            true
        }.getOrElse {
            false
        }
    }

    fun loadToken(): String {
        val encoded = prefs.getString(KEY_TOKEN_CIPHERTEXT, null) ?: return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) {
                clearToken()
                return ""
            }
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse {
            // Key invalidated or corrupted blob — remove it cleanly so user can re-enter.
            clearToken()
            ""
        }
    }

    fun clearToken() {
        prefs.edit().remove(KEY_TOKEN_CIPHERTEXT).apply()
    }

    fun hasSavedToken(): Boolean = !prefs.getString(KEY_TOKEN_CIPHERTEXT, null).isNullOrBlank()

    fun saveRepoDefaults(owner: String, repo: String, branch: String) {
        prefs.edit()
            .putString(KEY_OWNER, owner.trim().ifEmpty { RepoDefaults.DEFAULT_OWNER })
            .putString(KEY_REPO, repo.trim().ifEmpty { RepoDefaults.DEFAULT_REPO })
            .putString(KEY_BRANCH, branch.trim().ifEmpty { RepoDefaults.DEFAULT_BRANCH })
            .apply()
    }

    fun loadRepoDefaults(): RepoDefaults = RepoDefaults(
        owner = prefs.getString(KEY_OWNER, RepoDefaults.DEFAULT_OWNER) ?: RepoDefaults.DEFAULT_OWNER,
        repo = prefs.getString(KEY_REPO, RepoDefaults.DEFAULT_REPO) ?: RepoDefaults.DEFAULT_REPO,
        branch = prefs.getString(KEY_BRANCH, RepoDefaults.DEFAULT_BRANCH) ?: RepoDefaults.DEFAULT_BRANCH,
    )

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "apk_uploader_secure_prefs"
        private const val KEY_TOKEN_CIPHERTEXT = "github_pat_gcm"
        private const val KEY_OWNER = "repo_owner"
        private const val KEY_REPO = "repo_name"
        private const val KEY_BRANCH = "repo_branch"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "apk_uploader_pat_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
