package com.m327.plus.data

data class UserProfile(
    val id: String,
    val name: String,
    val avatar: String = "👤",
    val isKids: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = ""
)
