package com.sbmedia.museholder.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sbmedia.museholder.api.Account
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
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

    fun createRoom(name: String, description: String, onDone: (Room) -> Unit) {
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val room = ApiClient.createRoom(token, name, description)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomListScreen(
    vm: RoomsViewModel,
    userName: String,
    accounts: List<Account>,
    activeAccountId: String,
    onOpenRoom: (Room) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }
    var showAccounts by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Room — $userName") },
                actions = {
                    // Lingkaran inisial akun aktif — ketuk untuk buka pemilih akun.
                    val initial = userName.take(1).uppercase().ifBlank { "?" }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { showAccounts = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            initial,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when {
                vm.loading && vm.rooms.isEmpty() -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                vm.rooms.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Belum ada room", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Buat room baru atau gabung dengan kode room.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (vm.error != null) {
                            Text(vm.error!!, color = MaterialTheme.colorScheme.error)
                        }
                        Button(onClick = { showJoin = true }) { Text("Gabung dengan kode") }
                    }
                }
                else -> {
                    Column {
                        if (vm.error != null) {
                            Text(
                                vm.error!!,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = { vm.refresh() }) { Text("Muat ulang") }
                            TextButton(onClick = { showJoin = true }) { Text("Gabung kode") }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(vm.rooms, key = { it.id }) { room ->
                                RoomCard(room = room, onClick = { onOpenRoom(room) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateRoomDialog(
            busy = vm.busy,
            onDismiss = { showCreate = false },
            onCreate = { name, desc ->
                vm.createRoom(name, desc) { room ->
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
    if (showAccounts) {
        AccountDialog(
            accounts = accounts,
            activeAccountId = activeAccountId,
            maxAccounts = 10,
            onDismiss = { showAccounts = false },
            onSwitch = onSwitchAccount,
            onAdd = {
                showAccounts = false
                onAddAccount()
            },
            onRemove = onRemoveAccount
        )
    }
}

@Composable
private fun RoomCard(room: Room, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                text = if (agentNames.isNotBlank()) "Agent: $agentNames" else "Kode: ${room.code}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CreateRoomDialog(
    busy: Boolean,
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
                    "Room baru otomatis berisi 1 agent Muse sebagai koordinator.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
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
            Button(
                onClick = { onJoin(code.trim()) },
                enabled = !busy && code.isNotBlank()
            ) { Text("Gabung") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
