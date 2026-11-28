package com.m327.plus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedServerStore(
    context: Context,
    namespace: String = "default"
) {
    private val safeNamespace = namespace.lowercase()
        .replace(Regex("[^a-z0-9_]"), "_")

    private val prefs = context.applicationContext.getSharedPreferences(
        "m327_secure_servers_$safeNamespace",
        Context.MODE_PRIVATE
    )

    private val keyAlias = "M327_PLUS_KEY_$safeNamespace"
    private val storageKey = "encrypted_servers"
    private val transformation = "AES/GCM/NoPadding"

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let {
            return it
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setKeySize(256)
                .build()
        )

        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())

        val encrypted = cipher.doFinal(
            value.toByteArray(Charsets.UTF_8)
        )

        return Base64.encodeToString(
            cipher.iv + encrypted,
            Base64.NO_WRAP
        )
    }

    private fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)

        require(bytes.size > 12) {
            "Datos cifrados inválidos"
        }

        val cipher = Cipher.getInstance(transformation)

        cipher.init(
            Cipher.DECRYPT_MODE,
            getSecretKey(),
            GCMParameterSpec(128, bytes.copyOfRange(0, 12))
        )

        return String(
            cipher.doFinal(bytes.copyOfRange(12, bytes.size)),
            Charsets.UTF_8
        )
    }

    fun saveServers(servers: List<XtreamServer>): Boolean {
        return try {
            val array = JSONArray()

            servers.forEach { server ->
                array.put(JSONObject().apply {
                    put("id", server.id)
                    put("name", server.name)
                    put("baseUrl", server.baseUrl)
                    put("username", server.username)
                    put("password", server.password)
                })
            }

            prefs.edit()
                .putString(storageKey, encrypt(array.toString()))
                .commit()

        } catch (_: Exception) {
            false
        }
    }

    fun loadServers(): List<XtreamServer> {
        val encrypted = prefs.getString(storageKey, null)
            ?: return emptyList()

        val array = JSONArray(decrypt(encrypted))

        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                add(
                    XtreamServer(
                        id = item.getString("id"),
                        name = item.getString("name"),
                        baseUrl = item.getString("baseUrl"),
                        username = item.getString("username"),
                        password = item.getString("password")
                    )
                )
            }
        }
    }

    fun deleteServer(serverId: String): Boolean {
        return try {
            saveServers(
                loadServers().filterNot { it.id == serverId }
            )
        } catch (_: Exception) {
            false
        }
    }

    fun clearAll(): Boolean {
        return prefs.edit()
            .remove(storageKey)
            .commit()
    }

    fun hasServers(): Boolean {
        return prefs.contains(storageKey)
    }
}
