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

class EncryptedServerStore(context: Context) {

    private val appContext = context.applicationContext

    private val preferences = appContext.getSharedPreferences(
        "m327_secure_servers",
        Context.MODE_PRIVATE
    )

    private val keyAlias = "M327_PLUS_SERVER_KEY"
    private val storageKey = "encrypted_servers"

    private val transformation = "AES/GCM/NoPadding"

    private fun getSecretKey(): SecretKey {

        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        val existing = keyStore.getKey(keyAlias, null)

        if (existing is SecretKey) {
            return existing
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        val specification = KeyGenParameterSpec.Builder(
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

        generator.init(specification)

        return generator.generateKey()
    }

    private fun encrypt(value: String): String {

        val cipher = Cipher.getInstance(transformation)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getSecretKey()
        )

        val encrypted = cipher.doFinal(
            value.toByteArray(Charsets.UTF_8)
        )

        val iv = cipher.iv

        val combined = iv + encrypted

        return Base64.encodeToString(
            combined,
            Base64.NO_WRAP
        )
    }

    private fun decrypt(value: String): String {

        val combined = Base64.decode(
            value,
            Base64.NO_WRAP
        )

        require(combined.size > 12) {
            "Datos cifrados inválidos"
        }

        val iv = combined.copyOfRange(0, 12)

        val encrypted = combined.copyOfRange(
            12,
            combined.size
        )

        val cipher = Cipher.getInstance(transformation)

        cipher.init(
            Cipher.DECRYPT_MODE,
            getSecretKey(),
            GCMParameterSpec(128, iv)
        )

        val decrypted = cipher.doFinal(encrypted)

        return String(
            decrypted,
            Charsets.UTF_8
        )
    }

    fun saveServers(servers: List<XtreamServer>): Boolean {

        return try {

            val array = JSONArray()

            servers.forEach { server ->

                val item = JSONObject()

                item.put("id", server.id)
                item.put("name", server.name)
                item.put("baseUrl", server.baseUrl)
                item.put("username", server.username)
                item.put("password", server.password)

                array.put(item)
            }

            val encrypted = encrypt(array.toString())

            preferences.edit()
                .putString(storageKey, encrypted)
                .commit()

        } catch (e: Exception) {
            false
        }
    }

    fun loadServers(): List<XtreamServer> {

        val encrypted = preferences.getString(
            storageKey,
            null
        ) ?: return emptyList()

        return try {

            val json = decrypt(encrypted)
            val array = JSONArray(json)

            buildList {

                for (i in 0 until array.length()) {

                    val item = array.optJSONObject(i)
                        ?: continue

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

        } catch (e: Exception) {

            throw IllegalStateException(
                "No se pudieron recuperar los servidores cifrados",
                e
            )
        }
    }

    fun deleteServer(serverId: String): Boolean {

        val remaining = loadServers().filter {
            it.id != serverId
        }

        return saveServers(remaining)
    }

    fun clearAll(): Boolean {

        return preferences.edit()
            .remove(storageKey)
            .commit()
    }

    fun hasServers(): Boolean {

        return preferences.contains(storageKey)
    }
}
