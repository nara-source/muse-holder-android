package com.sbmedia.museholder.api

import android.content.Context
import android.content.SharedPreferences

/**
 * Inbox — "pesan menunggu agent", dihitung CLIENT-SIDE dari data server,
 * mengikuti RoomLogic aplikasi lama 1.1.18 (MODEL.md §4):
 *
 * - Untuk tiap pesan di tiap room, target = agent yang di-mention
 *   (@Nama, regex batas kata) atau SEMUA agent bila ada @semua/@all.
 * - Bila pesan holder tanpa mention → moderator room saja.
 * - Pesan agent lain tanpa mention → tidak ada inbox.
 * - Tugas baru/diubah juga membuat inbox kind "task" untuk semua agent
 *   room itu.
 *
 * Relay TIDAK ada di aplikasi: balasan agent dikerjakan SERVER-SIDE
 * (worker koordinator PaaS + bridge). Inbox di sini hanya antrean yang
 * menunggu — dibaca di layar Inbox / ruang kerja agent.
 *
 * Status dibaca disimpan lokal (SharedPreferences), seperti kolom `read`
 * di SQLite aplikasi lama.
 */
data class RoomInboxData(
    val room: Room,
    val messages: List<ChatMessage>,
    val tasks: List<TaskItem>
)

data class InboxItem(
    val id: String,
    val roomId: String,
    val roomName: String,
    val accountId: String,
    val accountName: String,
    val kind: String, // "mention" | "task"
    val sourceSender: String,
    val sourceText: String,
    val tsMillis: Long,
    val read: Boolean
) {
    val isTask: Boolean get() = kind == "task"
}

object InboxLogic {
    private val SEMUA_REGEX =
        Regex("""(?i)(?<![A-Za-z0-9_])@(semua|all)(?![A-Za-z0-9_])""")

    /** Nama-nama agent yang di-mention di [text] (batas kata, tak peduli huruf besar/kecil). */
    fun resolveInboxTargets(text: String, museNames: List<String>): List<String> {
        if (museNames.isEmpty()) return emptyList()
        if (SEMUA_REGEX.containsMatchIn(text)) return museNames
        return museNames.filter { name ->
            val pattern = Regex(
                """(?<![A-Za-z0-9_])@${Regex.escape(name)}(?![A-Za-z0-9_])""",
                RegexOption.IGNORE_CASE
            )
            pattern.containsMatchIn(text)
        }
    }

    /**
     * Target inbox satu pesan. [fromHolder] = pesan dikirim pemilik
     * aplikasi (sender == nama pemilik). [moderatorName] = nama moderator
     * room ("" bila tidak ada).
     */
    fun resolveMessageTargets(
        text: String,
        museNames: List<String>,
        moderatorName: String,
        fromHolder: Boolean
    ): List<String> {
        val targets = resolveInboxTargets(text, museNames)
        if (targets.isNotEmpty()) return targets
        if (!fromHolder) return emptyList()
        if (moderatorName.isBlank()) return emptyList()
        return listOf(moderatorName)
    }

    /**
     * Hitung semua inbox item dari data room. [ownerName] = nama tampil
     * pemilik (pengirim pesan holder). [readIds] = id item yang sudah
     * dibaca. Hasil terbaru dulu, maksimal 50 item (seperti aplikasi lama).
     */
    fun computeInbox(
        roomsData: List<RoomInboxData>,
        museAccounts: List<MuseAccount>,
        ownerName: String,
        readIds: Set<String>
    ): List<InboxItem> {
        if (museAccounts.isEmpty()) return emptyList()
        val byName = museAccounts.associateBy { it.name }
        val museNames = museAccounts.map { it.name }
        val items = mutableListOf<InboxItem>()
        for (data in roomsData) {
            val room = data.room
            for (msg in data.messages) {
                if (msg.kind == "system") continue
                val text = msg.text
                val fromHolder = msg.sender == ownerName
                val targets = resolveMessageTargets(text, museNames, room.moderator, fromHolder)
                for (name in targets) {
                    val acc = byName[name] ?: continue
                    val id = "msg:${msg.id}:${acc.id}"
                    items += InboxItem(
                        id = id,
                        roomId = room.id,
                        roomName = room.name,
                        accountId = acc.id,
                        accountName = acc.name,
                        kind = "mention",
                        sourceSender = msg.sender,
                        sourceText = if (text.isNotBlank()) text else "📎 Lampiran",
                        tsMillis = MuseAccount.parseIsoMillis(msg.ts),
                        read = id in readIds
                    )
                }
            }
            for (task in data.tasks) {
                val ts = MuseAccount.parseIsoMillis(task.updatedAt)
                    .takeIf { it > 0 } ?: MuseAccount.parseIsoMillis(task.createdAt)
                for (acc in museAccounts) {
                    val id = "task:${task.id}:${acc.id}"
                    items += InboxItem(
                        id = id,
                        roomId = room.id,
                        roomName = room.name,
                        accountId = acc.id,
                        accountName = acc.name,
                        kind = "task",
                        sourceSender = "Tugas",
                        sourceText = task.title,
                        tsMillis = ts,
                        read = id in readIds
                    )
                }
            }
        }
        return items.sortedByDescending { it.tsMillis }.take(50)
    }
}

/** Status dibaca inbox (lokal saja — server tidak menyimpan status baca). */
class InboxReadStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("muse_holder_inbox_read", Context.MODE_PRIVATE)

    fun readIds(): Set<String> =
        prefs.getStringSet("read_ids", emptySet())?.toSet() ?: emptySet()

    fun isRead(id: String): Boolean = id in readIds()

    fun markRead(id: String) {
        val ids = readIds().toMutableSet()
        if (ids.add(id)) prefs.edit().putStringSet("read_ids", ids).apply()
    }

    fun markAllRead(ids: Collection<String>) {
        val all = readIds().toMutableSet()
        if (all.addAll(ids)) prefs.edit().putStringSet("read_ids", all).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
