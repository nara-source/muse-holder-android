package com.sbmedia.museholder.api

import android.content.Context
import android.content.SharedPreferences

/** Token sesi + profil user, disimpan lokal (SharedPreferences). */
class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("muse_holder_prefs", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit().putString("token", v).apply()

    var userId: String
        get() = prefs.getString("user_id", "") ?: ""
        set(v) = prefs.edit().putString("user_id", v).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(v) = prefs.edit().putString("user_name", v).apply()

    var userEmail: String
        get() = prefs.getString("user_email", "") ?: ""
        set(v) = prefs.edit().putString("user_email", v).apply()

    val isLoggedIn: Boolean get() = !token.isNullOrBlank()

    fun saveAuth(result: AuthResult) {
        token = result.token
        userId = result.user.id
        userName = result.user.name
        userEmail = result.user.email
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
