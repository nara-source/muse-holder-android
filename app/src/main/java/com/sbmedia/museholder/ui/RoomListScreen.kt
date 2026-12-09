package com.sbmedia.museholder.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sbmedia.museholder.api.AgentDraft
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
import com.sbmedia.museholder.api.MuseAccount
import com.sbmedia.museholder.api.Room
import kotlinx.coroutines.launch

class RoomsViewModel(private val token: String) : ViewModel() {
    var rooms by mutableStateOf<List<Room>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                rooms = ApiClient.listRooms(token)
            } catch (e: ApiException) {
                error = e.message ?: "Gagal memuat room"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                loading = false
            }
        }
    }

    /**
     * Buat room — SEMUA Akun Muse otomatis jadi agent room ini
     * (name, kind "custom", role "Agent Muse"), seperti syncMembers
     * aplikasi lama. Tidak ada alur undang anggota lewat login.
     */
    fun createRoom(
        name: String,
        description: String,
        museAccounts: List<MuseAccount>,
        onDone: (Room) -> Unit
    ) {
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val agents = museAccounts.map {
                    AgentDraft(name = it.name, kind = "custom", role = "Agent Muse")
                }
                val room = ApiClient.createRoom(token, name, description, agents)
                rooms = rooms + room
                onDone(room)
            } catch (e: ApiException) {
                error = e.message ?: "Gagal membuat room"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                busy = false
            }
        }
    }

    fun joinRoom(code: String, onDone: (Room) -> Unit) {
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val room = ApiClient.joinRoom(token, code.trim())
                if (rooms.none { it.id == room.id }) rooms = rooms + room
                onDone(room)
            } catch (e: ApiException) {
                error = e.message ?: "Gagal gabung room"
            } catch (_: Exception) {
                error = "Tidak bisa terhubung ke server"
            } finally {
                busy = false
            }
        }
    }
}

/**
 * Daftar room — KONTEN saja (TopAppBar + BottomNavigation disediakan
 * MainActivity, tetap di tempat; hanya daftar ini yang scroll).
 */
@Composable
fun RoomListScreen(
    vm: RoomsViewModel,
    museAccounts: List<MuseAccount>,
    onOpenRoom: (Room) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GradientButton(
                text = "+ Buat room",
                onClick = { showCreate = true },
                enabled = !vm.busy,
                modifier = Modifier.weight(1f)
            )
            DarkButton(
                text = "Gabung kode",
                onClick = { showJoin = true },
                enabled = !vm.busy
            )
        }
        Spacer(Modifier.height(12.dp))
        if (vm.error != null) {
            Text(
                vm.error!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        when {
            vm.loading && vm.rooms.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            vm.rooms.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Belum ada room", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Buat room baru atau gabung dengan kode room.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(vm.rooms, key = { it.id }) { room ->
                        RoomCard(room = room, onClick = { onOpenRoom(room) })
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }

    if (showCreate) {
        CreateRoomDialog(
            busy = vm.busy,
            museCount = museAccounts.size,
            onDismiss = { showCreate = false },
            onCreate = { name, desc ->
                vm.createRoom(name, desc, museAccounts) { room ->
                    showCreate = false
                    onOpenRoom(room)
                }
            }
        )
    }
    if (showJoin) {
        JoinRoomDialog(
            busy = vm.busy,
            onDismiss = { showJoin = false },
            onJoin = { code ->
                vm.joinRoom(code) { room ->
                    showJoin = false
                    onOpenRoom(room)
                }
            }
        )
    }
}

@Composable
private fun RoomCard(room: Room, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(room.name, style = MaterialTheme.typography.titleMedium)
            if (room.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    room.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            val agentNames = room.agents.joinToString(", ") { it.name }
            Text(
                text = when {
                    agentNames.isNotBlank() -> "Agent: $agentNames"
                    else -> "Kode: ${room.code}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (room.moderator.isNotBlank()) {
                Text(
                    "Moderator: ${room.moderator}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandBlue
                )
            }
        }
    }
}

@Composable
private fun CreateRoomDialog(
    busy: Boolean,
    museCount: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat room baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama room") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi (opsional)") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (museCount > 0) {
                        "Semua $museCount Akun Muse otomatis jadi agent room ini."
                    } else {
                        "Belum ada Akun Muse — room dibuat dengan agent Muse " +
                            "bawaan server. Tambah Akun Muse dulu dari tab Akun " +
                            "supaya agent-mu ikut di room."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim(), desc.trim()) },
                enabled = !busy && name.isNotBlank()
            ) { Text("Buat") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun JoinRoomDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (code: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung room") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Kode room (XXXX-XXXX)") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onJoin(code.trim()) },
                enabled = !busy && code.isNotBlank()
            ) { Text("Gabung") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
