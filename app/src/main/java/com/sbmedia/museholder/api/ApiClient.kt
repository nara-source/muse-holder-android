package com.sbmedia.museholder.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Error HTTP dari API. [status] kode HTTP, message = field `error` server. */
class ApiException(val status: Int, message: String) : Exception(message)

data class AuthResult(val token: String, val user: User)

/**
 * Klien HTTP API Muse Holder (stdlib Android: HttpURLConnection + org.json,
 * tanpa dependensi jaringan tambahan).
 */
object ApiClient {
    private const val TIMEOUT_MS = 20_000

    private fun readAll(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var n: Int
        while (input.read(buf).also { n = it } != -1) out.write(buf, 0, n)
        return out.toByteArray()
    }

    private fun open(path: String, method: String, token: String?): HttpURLConnection {
        val c = URL(Config.BASE_URL + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.setRequestProperty("Accept", "application/json")
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun parseResponse(c: HttpURLConnection): JSONObject {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val body = if (stream != null) String(readAll(stream), Charsets.UTF_8) else ""
        if (code !in 200..299) {
            val msg = try {
                JSONObject(body).optString("error", body)
            } catch (_: Exception) {
                body
            }
            throw ApiException(code, msg.ifBlank { "HTTP $code" })
        }
        return JSONObject(body)
    }

    suspend fun get(path: String, token: String?): JSONObject = withContext(Dispatchers.IO) {
        val c = open(path, "GET", token)
        try {
            parseResponse(c)
        } finally {
            c.disconnect()
        }
    }

    suspend fun postJson(path: String, body: JSONObject, token: String?): JSONObject =
        withContext(Dispatchers.IO) {
            val c = open(path, "POST", token)
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            try {
                parseResponse(c)
            } finally {
                c.disconnect()
            }
        }

    /** PATCH dengan body JSON (untuk ubah tugas). */
    suspend fun patchJson(path: String, body: JSONObject, token: String?): JSONObject =
        withContext(Dispatchers.IO) {
            val c = open(path, "PATCH", token)
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            try {
                parseResponse(c)
            } finally {
                c.disconnect()
            }
        }

    /** POST body mentah (untuk upload lampiran). */
    suspend fun postRaw(
        path: String,
        bytes: ByteArray,
        filename: String,
        mime: String,
        token: String?
    ): JSONObject = withContext(Dispatchers.IO) {
        val c = open(path, "POST", token)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/octet-stream")
        c.setRequestProperty("X-Filename", filename)
        c.setRequestProperty("X-Mime-Type", mime)
        c.setFixedLengthStreamingMode(bytes.size)
        c.outputStream.use { it.write(bytes) }
        try {
            parseResponse(c)
        } finally {
            c.disconnect()
        }
    }

    // ---- Auth ----

    suspend fun register(name: String, email: String, password: String): AuthResult {
        val r = postJson(
            "/api/auth/register",
            JSONObject().apply {
                put("name", name)
                put("email", email)
                put("password", password)
            },
            null
        )
        return AuthResult(r.getString("token"), User.fromJson(r.getJSONObject("user")))
    }

    suspend fun login(email: String, password: String): AuthResult {
        val r = postJson(
            "/api/auth/login",
            JSONObject().apply {
                put("email", email)
                put("password", password)
            },
            null
        )
        return AuthResult(r.getString("token"), User.fromJson(r.getJSONObject("user")))
    }

    suspend fun me(token: String): User {
        val r = get("/auth/me", token)
        return User.fromJson(r.getJSONObject("user"))
    }

    suspend fun logout(token: String) {
        try {
            postJson("/api/auth/logout", JSONObject(), token)
        } catch (_: Exception) {
            // Logout best-effort; token lokal tetap dihapus pemanggil.
        }
    }

    // ---- Rooms ----

    suspend fun listRooms(token: String): List<Room> {
        val r = get("/api/rooms", token)
        val arr = r.getJSONArray("rooms")
        return List(arr.length()) { Room.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun createRoom(token: String, name: String, description: String): Room {
        val r = postJson(
            "/api/rooms",
            JSONObject().apply {
                put("name", name)
                put("description", description)
            },
            token
        )
        return Room.fromJson(r.getJSONObject("room"))
    }

    suspend fun joinRoom(token: String, code: String): Room {
        val r = postJson(
            "/api/rooms/join",
            JSONObject().apply { put("code", code) },
            token
        )
        return Room.fromJson(r.getJSONObject("room"))
    }

    suspend fun getRoom(token: String, roomId: String): Room {
        val r = get("/api/rooms/$roomId", token)
        return Room.fromJson(r.getJSONObject("room"))
    }

    // ---- Messages ----

    suspend fun listMessages(token: String, roomId: String, limit: Int = 200): List<ChatMessage> {
        val r = get("/api/rooms/$roomId/messages?limit=$limit", token)
        val arr = r.getJSONArray("messages")
        return List(arr.length()) { ChatMessage.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun sendMessage(
        token: String,
        roomId: String,
        sender: String,
        text: String,
        attachment: Attachment?
    ): ChatMessage {
        val body = JSONObject().apply {
            put("sender", sender)
            put("text", text)
            if (attachment != null) put("attachment", Attachment.toJson(attachment))
        }
        val r = postJson("/api/rooms/$roomId/messages", body, token)
        return ChatMessage.fromJson(r.getJSONObject("message"))
    }

    /**
     * Upload lampiran (gambar/video, maks 10 MB di server).
     * Mengembalikan metadata lampiran beserta URL permanennya.
     */
    suspend fun uploadAttachment(
        token: String,
        roomId: String,
        bytes: ByteArray,
        filename: String,
        mime: String
    ): Attachment {
        val r = postRaw("/api/rooms/$roomId/attachments", bytes, filename, mime, token)
        return Attachment(
            kind = r.optString("kind"),
            name = r.optString("name"),
            size = r.optLong("size"),
            mime = r.optString("mime"),
            url = r.optString("url")
        )
    }

    // ---- Tasks (kerja bareng di room) ----

    suspend fun listTasks(token: String, roomId: String): List<TaskItem> {
        val r = get("/api/rooms/$roomId/tasks", token)
        val arr = r.getJSONArray("tasks")
        return List(arr.length()) { TaskItem.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun createTask(token: String, roomId: String, title: String): TaskItem {
        val r = postJson(
            "/api/rooms/$roomId/tasks",
            JSONObject().apply { put("title", title) },
            token
        )
        return TaskItem.fromJson(r.getJSONObject("task"))
    }

    /** Klaim tugas sebagai [owner] (nama akun login atau nama agent di room). */
    suspend fun claimTask(token: String, roomId: String, taskId: String, owner: String): TaskItem {
        val r = postJson(
            "/api/rooms/$roomId/tasks/$taskId/claim",
            JSONObject().apply { put("owner", owner) },
            token
        )
        return TaskItem.fromJson(r.getJSONObject("task"))
    }

    /** Ubah tugas (status / pemilik / judul / catatan). Hanya field yang diisi yang dikirim. */
    suspend fun updateTask(
        token: String,
        roomId: String,
        taskId: String,
        status: String? = null,
        owner: String? = null,
        title: String? = null,
        notes: String? = null
    ): TaskItem {
        val body = JSONObject()
        if (status != null) body.put("status", status)
        if (owner != null) body.put("owner", owner)
        if (title != null) body.put("title", title)
        if (notes != null) body.put("notes", notes)
        val r = patchJson("/api/rooms/$roomId/tasks/$taskId", body, token)
        return TaskItem.fromJson(r.getJSONObject("task"))
    }
}
