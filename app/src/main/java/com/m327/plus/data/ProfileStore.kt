package com.m327.plus.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.util.UUID

class ProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "m327_profiles_v1", Context.MODE_PRIVATE
    )

    fun loadProfiles(): List<UserProfile> {
        val raw = prefs.getString("profiles", null) ?: return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(
                    UserProfile(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        avatar = item.optString("avatar", "👤"),
                        isKids = item.optBoolean("isKids", false),
                        pinHash = item.optString("pinHash"),
                        pinSalt = item.optString("pinSalt")
                    )
                )
            }
        }
    }

    fun createProfile(
        name: String,
        avatar: String,
        isKids: Boolean,
        pin: String
    ): UserProfile {
        require(name.isNotBlank()) { "Escribe un nombre para el perfil." }
        require(pin.isEmpty() || (pin.length in 4..8 && pin.all { it.isDigit() })) {
            "El PIN debe contener entre 4 y 8 dígitos."
        }

        val salt = if (pin.isEmpty()) "" else ByteArray(16).also {
            SecureRandom().nextBytes(it)
        }.joinToString("") { "%02x".format(it) }

        val profile = UserProfile(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            avatar = avatar,
            isKids = isKids,
            pinHash = if (pin.isEmpty()) "" else hashPin(pin, salt),
            pinSalt = salt
        )

        val updated = loadProfiles() + profile
        check(saveProfiles(updated)) { "No se pudo guardar el perfil." }
        return profile
    }

    fun saveProfiles(profiles: List<UserProfile>): Boolean = try {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(JSONObject().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("avatar", profile.avatar)
                put("isKids", profile.isKids)
                put("pinHash", profile.pinHash)
                put("pinSalt", profile.pinSalt)
            })
        }
        prefs.edit().putString("profiles", array.toString()).commit()
    } catch (_: Exception) {
        false
    }

    fun deleteProfile(profileId: String): Boolean =
        saveProfiles(loadProfiles().filterNot { it.id == profileId })

    fun verifyPin(profile: UserProfile, pin: String): Boolean {
        if (profile.pinHash.isEmpty()) return pin.isEmpty()
        if (profile.pinSalt.isEmpty()) return false
        return MessageDigest.isEqual(
            profile.pinHash.toByteArray(Charsets.UTF_8),
            hashPin(pin, profile.pinSalt).toByteArray(Charsets.UTF_8)
        )
    }

    private fun hashPin(pin: String, saltHex: String): String {
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }
}
