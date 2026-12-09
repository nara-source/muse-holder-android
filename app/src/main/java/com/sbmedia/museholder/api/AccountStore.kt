package com.sbmedia.museholder.api

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Satu akun login: sesi JWT + profil user. */
data class Account(
    val id: String,
    val name: String,
    val email: String,
    val token: String
) {
    fun toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("email", email)
        put("token", token)
    }

    companion object {
        fun fromJson(o: JSONObject) = Account(
            id = o.optString("id"),
            name = o.optString("name"),
            email = o.optString("email"),
            token = o.optString("token")
        )
    }
}

/**
 * Penyimpanan multi-akun (maksimal 10 akun, mengikuti slot Acc0..Acc9 di
 * aplikasi lama). Tiap akun menyimpan token JWT + profilnya sendiri dan
 * tersimpan persisten di SharedPreferences. Satu akun aktif dipakai untuk
 * semua request API; akun lain tetap tersimpan dan bisa diganti kapan saja
 * dari layar daftar room.
 *
 * Migrasi dari v1.1.19: bila belum ada akun tersimpan, sesi tunggal lama
 * (SharedPreferences "muse_holder_prefs" milik SessionStore lama) diimpor
 * menjadi akun pertama, lalu data lama dihapus.
 */
class AccountStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("muse_holder_accounts", Context.MODE_PRIVATE)

    /** Batas slot akun (Acc0..Acc9, sama seperti aplikasi lama). */
    val maxAccounts: Int = 10

    val accounts: List<Account>
        get() = readState().first

    val active: Account?
        get() {
            val (list, activeId) = readState()
            if (list.isEmpty()) return null
            return list.firstOrNull { it.id == activeId } ?: list.first()
        }

    init {
        migrateLegacyIfNeeded(context)
    }

    /**
     * Tambah akun baru atau perbarui akun yang sudah ada (dicocokkan id user).
     * Akun yang ditambahkan langsung jadi akun aktif.
     * Mengembalikan null bila slot sudah penuh (10 akun) dan ini akun baru.
     */
    fun addOrUpdate(result: AuthResult): Account? {
        val (list, _) = readState()
        val incoming = Account(result.user.id, result.user.name, result.user.email, result.token)
        val mutable = list.toMutableList()
        val idx = mutable.indexOfFirst { it.id == incoming.id }
        if (idx >= 0) {
            mutable[idx] = incoming
        } else {
            if (mutable.size >= maxAccounts) return null
            mutable += incoming
        }
        writeState(mutable, incoming.id)
        return incoming
    }

    /** Ganti akun aktif. Mengembalikan false bila id tidak ditemukan. */
    fun switchTo(id: String): Boolean {
        val (list, _) = readState()
        if (list.none { it.id == id }) return false
        writeState(list, id)
        return true
    }

    /** Perbarui nama/email akun (sesudah /auth/me berhasil). */
    fun updateProfile(id: String, name: String, email: String) {
        val (list, activeId) = readState()
        val mutable = list.toMutableList()
        val idx = mutable.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = mutable[idx]
        mutable[idx] = old.copy(name = name, email = email)
        writeState(mutable, activeId)
    }

    /** Hapus satu akun. Bila itu akun aktif, akun lain (bila ada) jadi aktif. */
    fun remove(id: String) {
        val (list, activeId) = readState()
        val mutable = list.filter { it.id != id }
        val nextActive = if (activeId == id) mutable.firstOrNull()?.id else activeId
        writeState(mutable, nextActive)
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun readState(): Pair<List<Account>, String?> {
        val raw = prefs.getString("data", null) ?: return emptyList<Account>() to null
        return try {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("accounts")
            val list = mutableListOf<Account>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val a = Account.fromJson(arr.getJSONObject(i))
                    if (a.id.isNotBlank() && a.token.isNotBlank()) list += a
                }
            }
            val activeId = o.optString("activeId").ifBlank { null }
            list to activeId
        } catch (_: Exception) {
            emptyList<Account>() to null
        }
    }

    private fun writeState(list: List<Account>, activeId: String?) {
        val o = JSONObject().apply {
            put("accounts", JSONArray().apply {
                for (a in list) put(a.toJson())
            })
            put("activeId", activeId ?: "")
        }
        prefs.edit().putString("data", o.toString()).apply()
    }

    private fun migrateLegacyIfNeeded(context: Context) {
        if (prefs.contains("data")) return
        val legacy = context.getSharedPreferences("muse_holder_prefs", Context.MODE_PRIVATE)
        val token = legacy.getString("token", null)
        val userId = legacy.getString("user_id", null)
        if (token.isNullOrBlank() || userId.isNullOrBlank()) return
        val account = Account(
            id = userId,
            name = legacy.getString("user_name", "") ?: "",
            email = legacy.getString("user_email", "") ?: "",
            token = token
        )
        writeState(listOf(account), account.id)
        legacy.edit().clear().apply()
    }
}
