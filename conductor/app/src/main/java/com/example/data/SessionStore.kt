package com.example.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Only the ciphertext and per-write nonce leave the Android Keystore boundary. */
internal interface SessionPersistence {
    fun save(value:JSONObject?)
    fun read():JSONObject?
}
internal class SessionStore(private val storage: SharedPreferences):SessionPersistence {
    private val alias = "conductor_session_v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun cipher()=Cipher.getInstance("AES/GCM/NoPadding")
    override fun save(value:JSONObject?){
        val encrypted=value?.let {
            val c=cipher().apply { init(Cipher.ENCRYPT_MODE,key()) }
            Base64.encodeToString(c.iv + c.doFinal(it.toString().toByteArray()),Base64.NO_WRAP)
        }
        check(storage.edit().remove("session").putString("sealed_session",encrypted).commit())
    }
    override fun read():JSONObject? {
        // Require fresh authorization when upgrading from a plaintext session. Preserve the queue.
        if(storage.contains("session")) storage.edit().remove("session").commit()
        val encoded=storage.getString("sealed_session",null)?:return null
        return runCatching {
            val bytes=Base64.decode(encoded,Base64.NO_WRAP)
            val c=cipher().apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12)) }
            JSONObject(String(c.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8))
        }.getOrNull()
    }
}
