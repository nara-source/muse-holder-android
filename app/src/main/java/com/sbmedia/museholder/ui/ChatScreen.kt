package com.sbmedia.museholder.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sbmedia.museholder.api.Agent
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
import com.sbmedia.museholder.api.Attachment
import com.sbmedia.museholder.api.ChatMessage
import com.sbmedia.museholder.api.Room
import com.sbmedia.museholder.api.TaskItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024L
/** Polling pesan server tiap 10 detik (seperti aplikasi lama 1.1.18). Tanpa SSE. */
private const val POLL_INTERVAL_MS = 10_000L

class ChatViewModel(
    private val token: String,
    private val room: Room,
    private val userName: String
) : ViewModel() {
    var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var sending by mutableStateOf(false)
        private set
    var uploading by mutableStateOf(false)
        private set
    var viewerImageUrl by mutableStateOf<String?>(null)

    // ---- Tugas room (kerja bareng) ----
    var tasks by mutableStateOf<List<TaskItem>>(emptyList())
        private set
    var tasksLoading by mutableStateOf(false)
        private set
    var taskError by mutableStateOf<String?>(null)
        private set

    // ---- Room + anggota (dialog Anggota) ----
    var roomState by mutableStateOf(room)
        private set
    var membersBusy by mutableStateOf(false)
        private set
    var membersError by mutableStateOf<String?>(null)
        private set

    private var pollJob: Job? = null

    init {
        refresh()
        refreshTasks()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                refreshQuiet()
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }

    fun showError(message: String) {
        error = message
    }

    /** Muat ulang data room (agents + moderator) sesudah diubah. */
    fun refreshRoom() {
        viewModelScope.launch {
            try {
                roomState = ApiClient.getRoom(token, room.id)
            } catch (_: Exception) {
                // Abaikan — data lama tetap tampil.
            }
        }
    }

    /** Tambah agent ke room pakai NAMA (bukan lewat login). */
    fun addAgent(name: String, role: String, kind: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch {
            membersBusy = true
            membersError = null
            try {
                ApiClient.addRoomAgent(token, room.id, n, role.trim(), kind)
                refreshRoom()
            } catch (e: ApiException) {
                membersError = e.message ?: "Gagal menambah agent"
            } catch (_: Exception) {
                membersError = "Tidak bisa terhubung ke server"
            } finally {
                membersBusy = false
            }
        }
    }

    /** Hapus agent room (409 bila masih punya tugas IN_PROGRESS). */
    fun removeAgent(agent: Agent) {
        viewModelScope.launch {
            membersBusy = true
            membersError = null
            try {
                ApiClient.deleteRoomAgent(token, room.id, agent.id)
                refreshRoom()
            } catch (e: ApiException) {
                membersError = e.message ?: "Gagal menghapus agent"
            } catch (_: Exception) {
                membersError = "Tidak bisa terhubung ke server"
            } finally {
                membersBusy = false
            }
        }
    }

    /** Pilih moderator room (nama agent) atau kosongkan (null). */
    fun setModerator(name: String?) {
        viewModelScope.launch {
            membersBusy = true
            membersError = null
            try {
                ApiClient.setModerator(token, room.id, name)
                refreshRoom()
            } catch (e: ApiException) {
                membersError = e.message ?: "Gagal mengubah moderator"
            } catch (_: Exception) {
                membersError = "Tidak bisa terhubung ke server"
            } finally {
                membersBusy = false
            }
        }
    }

    /** Hapus room ini (hanya pemilik). */
    fun deleteRoom(onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                ApiClient.deleteRoom(token, room.id)
                onDone()
            } catch (e: ApiException) {
                error = e.message ?: "Gagal menghapus room"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                messages = ApiClient.listMessages(token, room.id)
            } catch (e: ApiException) {
                error = e.message ?: "Gagal memuat pesan"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                loading = false
            }
        }
    }

    /** Poll berkala: gagal diam-diam, pesan lama tetap tampil. */
    private fun refreshQuiet() {
        viewModelScope.launch {
            try {
                messages = ApiClient.listMessages(token, room.id)
            } catch (_: Exception) {
                // Abaikan — polling berikutnya mencoba lagi.
            }
            try {
                tasks = ApiClient.listTasks(token, room.id)
            } catch (_: Exception) {
                // Abaikan — polling berikutnya mencoba lagi.
            }
        }
    }

    fun refreshTasks() {
        viewModelScope.launch {
            tasksLoading = true
            taskError = null
            try {
                tasks = ApiClient.listTasks(token, room.id)
            } catch (e: ApiException) {
                taskError = e.message ?: "Gagal memuat tugas"
            } catch (_: Exception) {
                taskError = "Tidak bisa terhubung ke server"
            } finally {
                tasksLoading = false
            }
        }
    }

    /** Buat tugas baru di room ini (status awal TODO, tanpa pemilik). */
    fun createTask(title: String) {
        val t = title.trim()
        if (t.isEmpty()) return
        viewModelScope.launch {
            taskError = null
            try {
                val created = ApiClient.createTask(token, room.id, t)
                tasks = tasks + created
            } catch (e: ApiException) {
                taskError = e.message ?: "Gagal membuat tugas"
            } catch (_: Exception) {
                taskError = "Tidak bisa terhubung ke server"
            }
        }
    }

    /** Klaim tugas atas nama akun aktif (nama user login). */
    fun claimTask(task: TaskItem) {
        viewModelScope.launch {
            taskError = null
            try {
                val updated = ApiClient.claimTask(token, room.id, task.id, userName)
                tasks = tasks.map { if (it.id == task.id) updated else it }
            } catch (e: ApiException) {
                taskError = e.message ?: "Gagal mengklaim tugas"
            } catch (_: Exception) {
                taskError = "Tidak bisa terhubung ke server"
            }
        }
    }

    /** Ubah status tugas (TODO / IN_PROGRESS / DONE / BLOCKED / WAITING_FOR_OTHER). */
    fun updateTaskStatus(task: TaskItem, status: String) {
        viewModelScope.launch {
            taskError = null
            try {
                val updated = ApiClient.updateTask(token, room.id, task.id, status = status)
                tasks = tasks.map { if (it.id == task.id) updated else it }
            } catch (e: ApiException) {
                taskError = e.message ?: "Gagal mengubah status"
            } catch (_: Exception) {
                taskError = "Tidak bisa terhubung ke server"
            }
        }
    }

    fun sendText(text: String) {
        val t = text.trim()
        if (t.isEmpty() || sending) return
        viewModelScope.launch {
            sending = true
            error = null
            try {
                ApiClient.sendMessage(token, room.id, userName, t, null)
                refreshQuiet()
            } catch (e: ApiException) {
                error = e.message ?: "Gagal mengirim pesan"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                sending = false
            }
        }
    }

    fun sendAttachment(bytes: ByteArray, filename: String, mime: String) {
        if (uploading) return
        viewModelScope.launch {
            uploading = true
            error = null
            try {
                val att = ApiClient.uploadAttachment(token, room.id, bytes, filename, mime)
                ApiClient.sendMessage(token, room.id, userName, "", att)
                refreshQuiet()
            } catch (e: ApiException) {
                error = e.message ?: "Gagal mengunggah lampiran"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                uploading = false
            }
        }
    }
}

private fun Context.uriFileName(uri: Uri): String {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                val name = c.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "lampiran"
}

private fun guessMime(context: Context, uri: Uri, filename: String): String {
    context.contentResolver.getType(uri)?.let { return it }
    return when (filename.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        else -> "application/octet-stream"
    }
}

private fun formatTs(ts: String): String =
    ts.replace("T", " ").take(16)

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    room: Room,
    userName: String,
    isOwner: Boolean,
    onBack: () -> Unit,
    onDeleteRoom: () -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var showMembers by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val currentRoom = vm.roomState
    val agentNames = remember(currentRoom) { currentRoom.agents.map { it.name }.toSet() }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) handlePickedFile(context, vm, uri)
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) handlePickedFile(context, vm, uri)
    }

    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) listState.animateScrollToItem(0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(currentRoom.name, style = MaterialTheme.typography.titleMedium)
                        val agents = currentRoom.agents.joinToString(", ") { it.name }
                        if (agents.isNotBlank()) {
                            Text(
                                "Agent: $agents",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("‹ Room") }
                },
                actions = {
                    TextButton(onClick = { showMembers = true }) { Text("Anggota") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Chat") })
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("Tugas (${vm.tasks.size})") }
                )
            }
            if (tab == 0) {
                if (vm.loading && vm.messages.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(vm.messages.reversed(), key = { it.id }) { msg ->
                            MessageBubble(
                                msg = msg,
                                isMine = msg.sender == userName,
                                isAgent = msg.sender in agentNames,
                                onImageClick = { vm.viewerImageUrl = it },
                                onVideoClick = { url ->
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(Uri.parse(url), "video/*")
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        vm.viewerImageUrl = null
                                    }
                                }
                            )
                        }
                    }
                }

                if (vm.error != null) {
                    Text(
                        vm.error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                if (vm.uploading) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Mengunggah lampiran…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { pickImage.launch("image/*") },
                        enabled = !vm.uploading && !vm.sending
                    ) { Text("Gambar") }
                    TextButton(
                        onClick = { pickVideo.launch("video/*") },
                        enabled = !vm.uploading && !vm.sending
                    ) { Text("Video") }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Tulis pesan…") },
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    GradientButton(
                        text = "Kirim",
                        onClick = {
                            vm.sendText(input)
                            input = ""
                        },
                        enabled = !vm.sending && !vm.uploading && input.isNotBlank()
                    )
                }
            } else {
                TasksTab(vm = vm, userName = userName)
            }
        }
    }

    if (showMembers) {
        MembersDialog(
            vm = vm,
            room = currentRoom,
            userName = userName,
            isOwner = isOwner,
            onDismiss = { showMembers = false },
            onDeleteRoom = {
                showMembers = false
                vm.deleteRoom(onDeleteRoom)
            }
        )
    }

    vm.viewerImageUrl?.let { url ->
        FullImageDialog(url = url, onDismiss = { vm.viewerImageUrl = null })
    }
}

private fun handlePickedFile(context: Context, vm: ChatViewModel, uri: Uri) {
    val filename = context.uriFileName(uri)
    val mime = guessMime(context, uri, filename)
    val bytes = try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (_: Exception) {
        null
    }
    if (bytes == null || bytes.isEmpty()) return
    if (bytes.size > MAX_ATTACHMENT_BYTES) {
        vm.showError("File terlalu besar — maks 10 MB")
        return
    }
    vm.sendAttachment(bytes, filename, mime)
}

@Composable
private fun MessageBubble(
    msg: ChatMessage,
    isMine: Boolean,
    isAgent: Boolean,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit
) {
    if (msg.kind == "system") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                msg.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        return
    }
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val align = if (isMine) Alignment.End else Alignment.Start
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                msg.sender,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isAgent) {
                Spacer(Modifier.width(4.dp))
                Text(
                    "agent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                formatTs(msg.ts),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(bubbleColor)
                .padding(10.dp)
        ) {
            Column {
                msg.attachment?.let { att ->
                    AttachmentView(att = att, onImageClick = onImageClick, onVideoClick = onVideoClick)
                    if (msg.text.isNotBlank()) Spacer(Modifier.height(6.dp))
                }
                if (msg.text.isNotBlank()) {
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun AttachmentView(
    att: Attachment,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit
) {
    if (att.isImage) {
        val bitmap = rememberBitmap(att.url)
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = att.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onImageClick(att.url) }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text("Memuat gambar…", style = MaterialTheme.typography.bodySmall)
            }
        }
    } else if (att.isVideo) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { onVideoClick(att.url) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("▶", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(att.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Video • ${formatSize(att.size)} — ketuk untuk memutar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Text(
            "Lampiran: ${att.name} (${formatSize(att.size)})",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun FullImageDialog(url: String, onDismiss: () -> Unit) {
    val bitmap: Bitmap? = rememberBitmap(url)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.9f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator()
            }
        }
    }
}

/** Tab daftar tugas room: buat tugas, klaim, tandai selesai, ubah status. */
@Composable
private fun TasksTab(vm: ChatViewModel, userName: String) {
    var newTitle by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                placeholder = { Text("Judul tugas baru…") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    vm.createTask(newTitle)
                    newTitle = ""
                },
                enabled = newTitle.isNotBlank()
            ) { Text("Buat") }
        }
        Spacer(Modifier.height(8.dp))
        if (vm.taskError != null) {
            Text(
                vm.taskError!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { vm.refreshTasks() }) { Text("Muat ulang") }
            Text(
                "${vm.tasks.size} tugas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (vm.tasksLoading && vm.tasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (vm.tasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Belum ada tugas di room ini.\nBuat tugas dari kolom di atas,\natau kirim /task <judul> di chat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(vm.tasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        userName = userName,
                        onClaim = { vm.claimTask(task) },
                        onStatus = { vm.updateTaskStatus(task, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: TaskItem,
    userName: String,
    onClaim: () -> Unit,
    onStatus: (String) -> Unit
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    TaskItem.statusLabel(task.status),
                    style = MaterialTheme.typography.labelMedium,
                    color = when (task.status) {
                        "DONE" -> MaterialTheme.colorScheme.primary
                        "BLOCKED" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (task.owner.isNotBlank()) {
                        "Pemilik: ${task.owner}" + if (task.owner == userName) " (kamu)" else ""
                    } else {
                        "Belum ada pemilik"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (task.notes.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(task.notes, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "ID: ${task.id}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (task.status == "TODO" || task.status == "WAITING_FOR_OTHER" || task.owner.isBlank()) {
                    Button(onClick = onClaim) { Text("Klaim") }
                }
                if (task.status == "IN_PROGRESS") {
                    Button(onClick = { onStatus("DONE") }) { Text("Selesai") }
                }
                Box {
                    TextButton(onClick = { showStatusMenu = true }) { Text("Status ▾") }
                    DropdownMenu(
                        expanded = showStatusMenu,
                        onDismissRequest = { showStatusMenu = false }
                    ) {
                        listOf("TODO", "IN_PROGRESS", "DONE", "BLOCKED", "WAITING_FOR_OTHER")
                            .forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(TaskItem.statusLabel(st)) },
                                    onClick = {
                                        showStatusMenu = false
                                        onStatus(st)
                                    }
                                )
                            }
                    }
                }
            }
        }
    }
}

/** Dialog Anggota room: daftar agent, tambah agent pakai nama, hapus agent, pilih moderator, salin kode room, hapus room. */
@Composable
private fun MembersDialog(
    vm: ChatViewModel,
    room: Room,
    userName: String,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onDeleteRoom: () -> Unit
) {
    val context = LocalContext.current
    var newName by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("") }
    var newKind by remember { mutableStateOf("custom") }
    var showKindMenu by remember { mutableStateOf(false) }
    var showModeratorMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var codeCopied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Anggota room") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Kamu masuk sebagai $userName",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (room.moderator.isNotBlank()) {
                    Text(
                        "Moderator: ${room.moderator}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandBlue
                    )
                }
                Text("Agent di room ini:", style = MaterialTheme.typography.titleSmall)
                if (room.agents.isEmpty()) {
                    Text(
                        "Belum ada agent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                room.agents.forEach { agent ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "• ${agent.name}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (agent.role.isNotBlank()) {
                                Text(
                                    "  ${agent.role} (${agent.kind})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (room.agents.size > 1) {
                            TextButton(
                                onClick = { vm.removeAgent(agent) },
                                enabled = !vm.membersBusy
                            ) { Text("Hapus", color = BrandRed) }
                        }
                    }
                }

                Text("Tambah agent (pakai nama):", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nama agent") },
                    singleLine = true,
                    enabled = !vm.membersBusy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newRole,
                    onValueChange = { newRole = it },
                    label = { Text("Peran (opsional)") },
                    singleLine = true,
                    enabled = !vm.membersBusy,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Kind: ",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Box {
                        TextButton(onClick = { showKindMenu = true }) {
                            Text(
                                when (newKind) {
                                    "muse" -> "Muse"
                                    "human" -> "Manusia"
                                    else -> "Custom"
                                } + " ▾"
                            )
                        }
                        DropdownMenu(
                            expanded = showKindMenu,
                            onDismissRequest = { showKindMenu = false }
                        ) {
                            listOf("custom" to "Custom", "muse" to "Muse", "human" to "Manusia")
                                .forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            newKind = value
                                            showKindMenu = false
                                        }
                                    )
                                }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            vm.addAgent(newName, newRole, newKind)
                            newName = ""
                            newRole = ""
                        },
                        enabled = !vm.membersBusy && newName.isNotBlank()
                    ) { Text("Tambah") }
                }

                Text("Moderator room:", style = MaterialTheme.typography.titleSmall)
                Box {
                    TextButton(onClick = { showModeratorMenu = true }) {
                        Text((room.moderator.ifBlank { "— Belum ada —" }) + " ▾")
                    }
                    DropdownMenu(
                        expanded = showModeratorMenu,
                        onDismissRequest = { showModeratorMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("— Kosongkan —") },
                            onClick = {
                                showModeratorMenu = false
                                vm.setModerator(null)
                            }
                        )
                        room.agents.forEach { agent ->
                            DropdownMenuItem(
                                text = { Text(agent.name) },
                                onClick = {
                                    showModeratorMenu = false
                                    vm.setModerator(agent.name)
                                }
                            )
                        }
                    }
                }
                Text(
                    "Pesan holder tanpa @mention masuk ke inbox moderator.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (vm.membersError != null) {
                    Text(
                        vm.membersError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Kode room: ${room.code}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("Kode room", room.code)
                            )
                            codeCopied = true
                        }
                    ) { Text(if (codeCopied) "Disalin ✓" else "Salin kode") }
                }
                if (isOwner) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Text("Hapus room ini", color = BrandRed)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus room \"${room.name}\"?") },
            text = {
                Text(
                    "Room beserta semua pesan, tugas, dan lampirannya " +
                        "dihapus dari server. Tidak bisa dibatalkan.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteRoom()
                }) { Text("Hapus", color = BrandRed) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}
