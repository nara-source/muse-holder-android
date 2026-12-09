package com.sbmedia.museholder.api

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Sesi PEMILIK tunggal (satu login email + password ke server, JWT).
 *
 * Ini pengganti AccountStore 1.1.20 yang SALAH (multi-login akun pengguna).
 * Muse Holder hanya punya SATU pemilik aplikasi; Akun Muse (agent) bukan
 * akun login — lihat [MuseAccountStore].
 *
 * Migrasi satu kali dari 1.1.20: bila belum ada sesi di sini, token akun
 * aktif 1.1.20 (SharedPreferences "muse_holder_accounts") diimpor supaya
 * pengguna 1.1.20 tidak perlu login ulang.
 */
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

    init {
        migrateFromV120IfNeeded(context)
    }

    fun saveAuth(result: AuthResult) {
        token = result.token
        userId = result.user.id
        userName = result.user.name
        userEmail = result.user.email
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun migrateFromV120IfNeeded(context: Context) {
        if (prefs.contains("token")) return
        val legacy = context.getSharedPreferences("muse_holder_accounts", Context.MODE_PRIVATE)
        val raw = legacy.getString("data", null) ?: return
        try {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("accounts") ?: return
            if (arr.length() == 0) return
            val activeId = o.optString("activeId").ifBlank { null }
            var picked: JSONObject? = null
            for (i in 0 until arr.length()) {
                val a = arr.getJSONObject(i)
                if (a.optString("id") == activeId) {
                    picked = a
                    break
                }
            }
            if (picked == null) picked = arr.getJSONObject(0)
            val t = picked.optString("token")
            if (t.isBlank()) return
            token = t
            userId = picked.optString("id")
            userName = picked.optString("name")
            userEmail = picked.optString("email")
        } catch (_: Exception) {
            // Migrasi gagal = pengguna login ulang; bukan kondisi fatal.
        }
    }
}
