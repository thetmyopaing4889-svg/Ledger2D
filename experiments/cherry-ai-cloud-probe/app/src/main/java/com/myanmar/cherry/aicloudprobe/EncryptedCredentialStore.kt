package com.myanmar.cherry.aicloudprobe

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class DeviceCredentials(val deviceId: String, val credential: String) {
    init {
        require(deviceId.matches(Regex("^[0-9a-f]{64}$")))
        require(credential.matches(Regex("^[0-9a-f]{64}$")))
    }
    override fun toString(): String = "DeviceCredentials(redacted)"
}

data class PairedDevice(val origin: String, val credentials: DeviceCredentials) {
    init { require(origin == EndpointPolicy.normalize(origin)) }
    fun requireOrigin(candidate: String): String {
        require(EndpointPolicy.normalize(candidate) == origin) { "Gateway changed. Clear and pair again." }
        return origin
    }
    override fun toString(): String = "PairedDevice(redacted)"
}

/** Stores only the paired device credential; the AES key remains in Android Keystore. */
class EncryptedCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "cherry_cloud_device_v1", Context.MODE_PRIVATE
    )

    fun save(value: PairedDevice) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val plain = "2\n${value.origin}\n${value.credentials.deviceId}\n${value.credentials.credential}".toByteArray(StandardCharsets.UTF_8)
        val encrypted = cipher.doFinal(plain)
        val iv = cipher.iv
        check(iv.size == IV_BYTES) { "Unexpected Android Keystore IV size." }
        val packed = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, packed, 0, iv.size)
        System.arraycopy(encrypted, 0, packed, iv.size, encrypted.size)
        check(prefs.edit().putString(DATA_KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Unable to persist encrypted device credential."
        }
    }

    fun hasStored(): Boolean = prefs.contains(DATA_KEY)

    fun load(): PairedDevice? {
        val stored = prefs.getString(DATA_KEY, null) ?: return null
        try {
            val packed = Base64.decode(stored, Base64.NO_WRAP)
            require(packed.size > IV_BYTES + TAG_BYTES) { "Stored credential is incomplete." }
            val iv = packed.copyOfRange(0, IV_BYTES)
            val ciphertext = packed.copyOfRange(IV_BYTES, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            val plain = String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
            val parts = plain.split("\n")
            require(parts.size == 4 && parts[0] == "2") { "Stored credential format is invalid." }
            return PairedDevice(parts[1], DeviceCredentials(parts[2], parts[3]))
        } catch (e: Exception) {
            throw IllegalStateException("Stored device credential cannot be decrypted. Clear and pair this device again.", e)
        }
    }

    fun clear() {
        check(prefs.edit().remove(DATA_KEY).commit()) { "Unable to clear stored device credential." }
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (store.containsAlias(KEY_ALIAS)) return store.getKey(KEY_ALIAS, null) as SecretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val DATA_KEY = "encrypted_device_credential"
        const val KEY_ALIAS = "cherry.ai.cloud.probe.device.v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = 16
    }
}
