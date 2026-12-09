package com.sbmedia.museholder.api

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * Satu AKUN MUSE (agent) — model yang BENAR dari aplikasi lama 1.1.18
 * (lihat ~/workspace/muse-holder-old-apk/MODEL.md §2.1).
 *
 * Akun Muse BUKAN akun login: tidak punya password, token, refreshToken,
 * userId, label, isActive, atau roomId. Ia hanya identitas agent:
 * nama + email Gmail (label) + warna + foto opsional + slot. "Aktif"
 * (hasSession) di arsitektur baru berarti akun sudah terdaftar /
 * tersinkron ke server (server menerimanya) — BUKAN cookie WebView,
 * karena aplikasi ini TIDAK membuka muse.ai dan TIDAK memakai WebView
 * sama sekali: relay jalan SERVER-SIDE (worker koordinator PaaS).
 *
 * Field createdAt / avatarPath / firstOpenDone HANYA lokal, tidak pernah
 * dikirim ke server (server membuangnya).
 */
data class MuseAccount(
    val id: String,
    val name: String,
    val email: String,
    val url: String,
    val colorIndex: Int,
    val createdAt: Long,
    val lastActive: Long,
    val hasSession: Boolean,
    val slot: Int,
    val firstOpenDone: Boolean,
    val avatarPath: String
) {
    /** Inisial untuk avatar lingkaran (huruf pertama nama). */
    val initial: String get() = name.trim().take(1).uppercase().ifBlank { "?" }

    /** JSON lokal (accounts.json): semua field, waktu dalam millis. */
    fun toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("email", email)
        put("url", url)
        put("colorIndex", colorIndex)
        put("createdAt", createdAt)
        put("lastActive", lastActive)
        put("hasSession", hasSession)
        put("slot", slot)
        put("firstOpenDone", firstOpenDone)
        put("avatarPath", avatarPath)
    }

    /**
     * JSON untuk POST /api/sync — HANYA field yang diterima server.
     * lastActive dikirim sebagai ISO-8601 (atau null bila 0) karena
     * server menyimpannya apa adanya ke kolom timestamptz Forgebase.
     */
    fun toSyncJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("email", email)
        put("url", url)
        put("colorIndex", colorIndex)
        put("slot", slot)
        if (lastActive > 0) put("lastActive", Instant.ofEpochMilli(lastActive).toString())
        else put("lastActive", JSONObject.NULL)
        put("hasSession", hasSession)
    }

    companion object {
        const val DEFAULT_URL = "https://muse.ai"

        fun fromJson(o: JSONObject) = MuseAccount(
            id = o.optString("id"),
            name = o.optString("name"),
            email = o.optString("email"),
            url = o.optString("url").ifBlank { DEFAULT_URL },
            colorIndex = o.optInt("colorIndex", 0).coerceIn(0, 9),
            createdAt = o.optLong("createdAt", 0L),
            lastActive = o.optLong("lastActive", 0L),
            hasSession = o.optBoolean("hasSession", false),
            slot = o.optInt("slot", 0).coerceIn(0, 9),
            firstOpenDone = o.optBoolean("firstOpenDone", false),
            avatarPath = o.optString("avatarPath")
        )

        /** Akun dari server (GET /api/accounts): waktu ISO-8601. */
        fun fromServerJson(o: JSONObject): MuseAccount {
            val lastActiveIso = o.optString("lastActive")
            val createdIso = o.optString("createdAt")
            val hasSession = o.optBoolean("hasSession", false)
            return MuseAccount(
                id = o.optString("id"),
                name = o.optString("name"),
                email = o.optString("email"),
                url = o.optString("url").ifBlank { DEFAULT_URL },
                colorIndex = o.optInt("colorIndex", 0).coerceIn(0, 9),
                createdAt = parseIsoMillis(createdIso),
                lastActive = parseIsoMillis(lastActiveIso),
                hasSession = hasSession,
                slot = o.optInt("slot", 0).coerceIn(0, 9),
                // Server tidak menyimpan field ini; samakan dengan hasSession.
                firstOpenDone = hasSession,
                avatarPath = ""
            )
        }

        fun parseIsoMillis(iso: String?): Long {
            if (iso.isNullOrBlank()) return 0L
            return try {
                Instant.parse(iso).toEpochMilli()
            } catch (_: Exception) {
                0L
            }
        }
    }
}

/** 10 warna avatar (ARGB) + nama — kontras di dark theme. */
val MUSE_ACCOUNT_COLORS = listOf(
    0xFF863BFF.toInt(), // 0 Ungu
    0xFF47BFFF.toInt(), // 1 Biru
    0xFF2BBBAD.toInt(), // 2 Teal
    0xFF4CAF50.toInt(), // 3 Hijau
    0xFFFFC107.toInt(), // 4 Kuning
    0xFFFF9800.toInt(), // 5 Oranye
    0xFFF44336.toInt(), // 6 Merah
    0xFFE91E63.toInt(), // 7 Pink
    0xFF00BCD4.toInt(), // 8 Cyan
    0xFF8BC34A.toInt()  // 9 Lime
)

val MUSE_ACCOUNT_COLOR_NAMES = listOf(
    "Ungu", "Biru", "Teal", "Hijau", "Kuning",
    "Oranye", "Merah", "Pink", "Cyan", "Lime"
)

/**
 * Penyimpanan lokal Akun Muse — file `accounts.json` di filesDir
 * (tulis atomik via .tmp + rename), seperti aplikasi lama 1.1.18.
 * Maksimal 10 akun (slot 0–9).
 */
class MuseAccountStore(context: Context) {
    private val filesDir: File = context.filesDir
    private val file = File(filesDir, "accounts.json")

    val maxAccounts: Int = 10

    fun loadAll(): List<MuseAccount> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val list = mutableListOf<MuseAccount>()
            for (i in 0 until arr.length()) {
                val a = MuseAccount.fromJson(arr.getJSONObject(i))
                if (a.id.isNotBlank()) list += a
            }
            list.sortedBy { it.slot }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(list: List<MuseAccount>) {
        val arr = JSONArray()
        for (a in list) arr.put(a.toJson())
        val tmp = File(filesDir, "accounts.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private fun firstFreeSlot(list: List<MuseAccount>): Int {
        val used = list.map { it.slot }.toSet()
        for (s in 0 until maxAccounts) if (s !in used) return s
        return -1
    }

    /**
     * Tambah akun baru. Mengembalikan null bila slot sudah penuh (10 akun).
     * hasSession=false sampai sync ke server sukses (pemanggil yang
     * menandainya lewat [setHasSession]).
     */
    fun add(name: String, email: String, colorIndex: Int, avatarPath: String = ""): MuseAccount? {
        val list = loadAll().toMutableList()
        val slot = firstFreeSlot(list)
        if (slot < 0) return null
        val account = MuseAccount(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            email = email.trim(),
            url = MuseAccount.DEFAULT_URL,
            colorIndex = colorIndex.coerceIn(0, 9),
            createdAt = System.currentTimeMillis(),
            lastActive = 0L,
            hasSession = false,
            slot = slot,
            firstOpenDone = false,
            avatarPath = avatarPath
        )
        list += account
        saveAll(list)
        return account
    }

    /** Perbarui akun (nama/email/warna/foto boleh berubah; id/slot/createdAt tidak). */
    fun update(account: MuseAccount) {
        val list = loadAll().toMutableList()
        val idx = list.indexOfFirst { it.id == account.id }
        if (idx < 0) return
        val old = list[idx]
        list[idx] = account.copy(
            url = MuseAccount.DEFAULT_URL,
            slot = old.slot,
            createdAt = old.createdAt
        )
        saveAll(list)
    }

    /** Hapus akun + file avatarnya. Slot bebas dipakai akun baru. */
    fun delete(id: String) {
        val list = loadAll()
        val acc = list.firstOrNull { it.id == id } ?: return
        deleteAvatarFile(acc.avatarPath)
        saveAll(list.filter { it.id != id })
    }

    /** "Keluar sesi": hasSession=false + lastActive=0 + firstOpenDone=false. Akun TETAP ada. */
    fun clearSessionFlags(id: String) {
        val list = loadAll().toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = list[idx]
        list[idx] = old.copy(hasSession = false, lastActive = 0L, firstOpenDone = false)
        saveAll(list)
    }

    fun setHasSession(id: String, value: Boolean) {
        val list = loadAll().toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        list[idx] = list[idx].copy(hasSession = value)
        saveAll(list)
    }

    /** Dipanggil saat ruang kerja akun dibuka: perbarui lastActive. */
    fun touchOpened(id: String) {
        val list = loadAll().toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = list[idx]
        list[idx] = old.copy(lastActive = System.currentTimeMillis(), firstOpenDone = true)
        saveAll(list)
    }

    /** Hapus semua akun + file avatarnya (dipakai "Hapus semua data"). */
    fun clearAll() {
        for (a in loadAll()) deleteAvatarFile(a.avatarPath)
        if (file.exists()) file.delete()
        File(filesDir, "accounts.json.tmp").delete()
    }

    private fun deleteAvatarFile(path: String) {
        if (path.isBlank()) return
        try {
            val f = File(path)
            if (f.exists() && f.parentFile == filesDir) f.delete()
        } catch (_: Exception) {
            // Abaikan — file avatar yang tertinggal tidak fatal.
        }
    }

    companion object {
        /**
         * Salin foto avatar pilihan pengguna ke filesDir.
         * Mengembalikan path absolut file, atau null bila gagal.
         */
        fun saveAvatarFile(context: Context, uri: Uri, accountId: String): String? {
            return try {
                val target = File(context.filesDir, "avatar_$accountId.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { out -> input.copyTo(out) }
                } ?: return null
                target.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }
}
