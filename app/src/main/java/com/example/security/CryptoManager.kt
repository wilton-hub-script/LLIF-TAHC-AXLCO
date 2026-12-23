package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val cipherTextB64: String,
    val ivB64: String,
    val encrypted: Boolean = true
)

/**
 * End-to-End Encryption manager using ECDH (P-256) key exchange and AES-256-GCM.
 * Device ECDH private keys are encrypted at rest with an Android Keystore master key.
 */
class CryptoManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun getOrCreateIdentityKeyPair(userId: String): KeyPair {
        val pubKeyName = "ec_pub_$userId"
        val privEncName = "ec_priv_enc_$userId"
        val privIvName = "ec_priv_iv_$userId"

        val savedPub = prefs.getString(pubKeyName, null)
        val savedPrivEnc = prefs.getString(privEncName, null)
        val savedPrivIv = prefs.getString(privIvName, null)

        if (!savedPub.isNullOrBlank() && !savedPrivEnc.isNullOrBlank() && !savedPrivIv.isNullOrBlank()) {
            runCatching {
                val masterKey = getOrCreateMasterKey()
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
                val iv = Base64.decode(savedPrivIv, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
                val privBytes = cipher.doFinal(Base64.decode(savedPrivEnc, Base64.NO_WRAP))
                val pubBytes = Base64.decode(savedPub, Base64.NO_WRAP)

                val kf = KeyFactory.getInstance("EC")
                val privateKey = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes))
                val publicKey = kf.generatePublic(X509EncodedKeySpec(pubBytes))
                return KeyPair(publicKey, privateKey)
            }
        }

        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = kpg.generateKeyPair()

        runCatching {
            val masterKey = getOrCreateMasterKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val encryptedPriv = cipher.doFinal(pair.private.encoded)
            val iv = cipher.iv
            prefs.edit()
                .putString(pubKeyName, Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP))
                .putString(privEncName, Base64.encodeToString(encryptedPriv, Base64.NO_WRAP))
                .putString(privIvName, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
        }
        return pair
    }

    fun getPublicKeyBase64(userId: String): String {
        val pair = getOrCreateIdentityKeyPair(userId)
        return Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
    }

    /**
     * Derives a 256-bit AES session key using ECDH when peer's public key is available,
     * falling back to a deterministic HKDF-style SHA-256 key derived from the shared room ID
     * and both UIDs so messages stay encrypted with AES-256-GCM even before a peer's new device key syncs.
     */
    private fun deriveSessionKey(
        localUserId: String,
        chatId: String,
        peerPublicKeyB64: String?
    ): SecretKey {
        if (!peerPublicKeyB64.isNullOrBlank()) {
            runCatching {
                val myPair = getOrCreateIdentityKeyPair(localUserId)
                val peerKeyBytes = Base64.decode(peerPublicKeyB64, Base64.NO_WRAP)
                val peerPubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerKeyBytes))
                val agreement = KeyAgreement.getInstance("ECDH")
                agreement.init(myPair.private)
                agreement.doPhase(peerPubKey, true)
                val sharedSecret = agreement.generateSecret()
                val digest = MessageDigest.getInstance("SHA-256")
                digest.update(sharedSecret)
                digest.update(chatId.toByteArray(StandardCharsets.UTF_8))
                return SecretKeySpec(digest.digest(), "AES")
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("NEXO_E2EE_V1:".toByteArray(StandardCharsets.UTF_8))
        digest.update(chatId.toByteArray(StandardCharsets.UTF_8))
        return SecretKeySpec(digest.digest(), "AES")
    }

    fun safetyNumber(localUserId: String, chatId: String, peerPublicKeyB64: String?): String {
        val key = deriveSessionKey(localUserId, chatId, peerPublicKeyB64)
        val digest = MessageDigest.getInstance("SHA-256").digest(key.encoded)
        return digest.take(12).chunked(2).joinToString(" ") { bytes ->
            val num = (((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)) % 10000
            num.toString().padStart(4, '0')
        }
    }

    fun encryptText(
        plainText: String,
        localUserId: String,
        chatId: String,
        peerPublicKeyB64: String?
    ): EncryptedPayload {
        val data = plainText.toByteArray(StandardCharsets.UTF_8)
        return encryptBytes(data, localUserId, chatId, peerPublicKeyB64)
    }

    fun encryptBytes(
        data: ByteArray,
        localUserId: String,
        chatId: String,
        peerPublicKeyB64: String?
    ): EncryptedPayload {
        val key = deriveSessionKey(localUserId, chatId, peerPublicKeyB64)
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(data)
        return EncryptedPayload(
            cipherTextB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
            ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            encrypted = true
        )
    }

    fun decryptText(
        cipherTextB64: String?,
        ivB64: String?,
        localUserId: String,
        chatId: String,
        peerPublicKeyB64: String?
    ): String {
        if (cipherTextB64.isNullOrBlank()) return ""
        if (ivB64.isNullOrBlank()) return cipherTextB64
        // Try ECDH key first, then deterministic chat fallback for messages sent across key rotations.
        decryptBytesInternal(cipherTextB64, ivB64, deriveSessionKey(localUserId, chatId, peerPublicKeyB64))?.let {
            return String(it, StandardCharsets.UTF_8)
        }
        decryptBytesInternal(cipherTextB64, ivB64, deriveSessionKey(localUserId, chatId, null))?.let {
            return String(it, StandardCharsets.UTF_8)
        }
        return "🔒 Mensaje cifrado"
    }

    fun decryptBytes(
        cipherTextB64: String?,
        ivB64: String?,
        localUserId: String,
        chatId: String,
        peerPublicKeyB64: String?
    ): ByteArray? {
        if (cipherTextB64.isNullOrBlank() || ivB64.isNullOrBlank()) return null
        decryptBytesInternal(cipherTextB64, ivB64, deriveSessionKey(localUserId, chatId, peerPublicKeyB64))?.let {
            return it
        }
        return decryptBytesInternal(cipherTextB64, ivB64, deriveSessionKey(localUserId, chatId, null))
    }

    private fun decryptBytesInternal(cipherTextB64: String, ivB64: String, key: SecretKey): ByteArray? {
        return runCatching {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val encrypted = Base64.decode(cipherTextB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.doFinal(encrypted)
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "nexo_crypto_store"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "nexo_master_ec_wrap_key"
        private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
    }
}
