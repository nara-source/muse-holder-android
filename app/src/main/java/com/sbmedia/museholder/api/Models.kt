package com.sbmedia.museholder.api

import org.json.JSONArray
import org.json.JSONObject

data class User(val id: String, val name: String, val email: String) {
    companion object {
        fun fromJson(o: JSONObject) = User(
            id = o.optString("id"),
            name = o.optString("name"),
            email = o.optString("email")
        )
    }
}

data class Agent(val id: String, val name: String, val role: String, val kind: String) {
    companion object {
        fun fromJson(o: JSONObject) = Agent(
            id = o.optString("id"),
            name = o.optString("name"),
            role = o.optString("role"),
            kind = o.optString("kind")
        )
    }
}

data class Room(
    val id: String,
    val name: String,
    val description: String,
    val ownerId: String,
    val code: String,
    val members: List<String>,
    val agents: List<Agent>,
    /** Nama moderator room (satu nama agent) atau "" bila belum ada. */
    val moderator: String,
    val createdAt: String
) {
    companion object {
        fun fromJson(o: JSONObject): Room {
            val members = mutableListOf<String>()
            val ma: JSONArray? = o.optJSONArray("members")
            if (ma != null) for (i in 0 until ma.length()) members += ma.optString(i)
            val agents = mutableListOf<Agent>()
            val aa: JSONArray? = o.optJSONArray("agents")
            if (aa != null) for (i in 0 until aa.length()) agents += Agent.fromJson(aa.getJSONObject(i))
            return Room(
                id = o.optString("id"),
                name = o.optString("name"),
                description = o.optString("description"),
                ownerId = o.optString("ownerId"),
                code = o.optString("code"),
                members = members,
                agents = agents,
                moderator = o.optString("moderator"),
                createdAt = o.optString("createdAt")
            )
        }
    }
}

data class Attachment(
    val kind: String,
    val name: String,
    val size: Long,
    val mime: String,
    val url: String
) {
    companion object {
        fun fromJson(o: JSONObject) = Attachment(
            kind = o.optString("kind"),
            name = o.optString("name"),
            size = o.optLong("size"),
            mime = o.optString("mime"),
            url = o.optString("url")
        )

        fun toJson(a: Attachment) = JSONObject().apply {
            put("kind", a.kind)
            put("name", a.name)
            put("size", a.size)
            put("mime", a.mime)
            put("url", a.url)
        }
    }

    val isImage: Boolean get() = kind == "image" || mime.startsWith("image/")
    val isVideo: Boolean get() = kind == "video" || mime.startsWith("video/")
}

data class ChatMessage(
    val id: String,
    val roomId: String,
    val sender: String,
    val text: String,
    val kind: String,
    val ts: String,
    val attachment: Attachment?
) {
    companion object {
        fun fromJson(o: JSONObject) = ChatMessage(
            id = o.optString("id"),
            roomId = o.optString("roomId"),
            sender = o.optString("sender"),
            text = o.optString("text"),
            kind = o.optString("kind"),
            ts = o.optString("ts"),
            attachment = if (o.isNull("attachment")) null else Attachment.fromJson(o.getJSONObject("attachment"))
        )
    }
}

/**
 * Tugas room (server: /api/rooms/:id/tasks).
 * Status: TODO | IN_PROGRESS | DONE | BLOCKED | WAITING_FOR_OTHER.
 */
data class TaskItem(
    val id: String,
    val roomId: String,
    val title: String,
    val owner: String,
    val status: String,
    val files: String,
    val branch: String,
    val dependsOn: List<String>,
    val notes: String,
    val createdAt: String,
    val updatedAt: String
) {
    companion object {
        fun fromJson(o: JSONObject): TaskItem {
            val deps = mutableListOf<String>()
            val da: JSONArray? = o.optJSONArray("dependsOn")
            if (da != null) for (i in 0 until da.length()) deps += da.optString(i)
            return TaskItem(
                id = o.optString("id"),
                roomId = o.optString("roomId"),
                title = o.optString("title"),
                owner = o.optString("owner"),
                status = o.optString("status"),
                files = o.optString("files"),
                branch = o.optString("branch"),
                dependsOn = deps,
                notes = o.optString("notes"),
                createdAt = o.optString("createdAt"),
                updatedAt = o.optString("updatedAt")
            )
        }

        /** Label status untuk UI (Bahasa Indonesia). */
        fun statusLabel(status: String): String = when (status) {
            "TODO" -> "Baru"
            "IN_PROGRESS" -> "Dikerjakan"
            "DONE" -> "Selesai"
            "BLOCKED" -> "Terblokir"
            "WAITING_FOR_OTHER" -> "Menunggu"
            else -> status
        }
    }
}
