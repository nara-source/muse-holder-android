package com.sbmedia.museholder.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sbmedia.museholder.api.InboxItem
import com.sbmedia.museholder.api.MuseAccount
import com.sbmedia.museholder.api.Room
import com.sbmedia.museholder.api.TaskItem

/**
 * Ruang kerja agent ("Buka" Akun Muse) — layar NATIVE, BUKAN WebView.
 * Aplikasi ini TIDAK membuka muse.ai dan TIDAK memakai WebView untuk
 * login agent: relay jalan SERVER-SIDE (worker koordinator PaaS).
 *
 * Isi: header agent (avatar, nama, email, status), "Pesan menunggu"
 * (inbox item agent itu), "Tugas saya" (tugas yang owner-nya nama agent
 * itu, lintas room), "Room" (semua room — semua akun anggota semua room).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentWorkspaceScreen(
    account: MuseAccount,
    inbox: List<InboxItem>,
    myTasks: List<Pair<Room, TaskItem>>,
    rooms: List<Room>,
    onOpenRoom: (Room) -> Unit,
    onBack: () -> Unit
) {
    val photo = rememberFileBitmap(account.avatarPath)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ruang kerja — ${account.name}") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("‹ Akun") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarCircle(
                            name = account.name,
                            colorIndex = account.colorIndex,
                            photoBitmap = photo,
                            sizeDp = 56
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                account.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                account.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(active = account.hasSession)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    statusText(account.lastActive, account.hasSession),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionTitle("Pesan menunggu (${inbox.size})")
            }
            if (inbox.isEmpty()) {
                item {
                    Text(
                        "Tidak ada pesan yang menunggu ${account.name}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(inbox, key = { it.id }) { item ->
                    val room = rooms.firstOrNull { it.id == item.roomId }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = room != null) {
                                if (room != null) onOpenRoom(room)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                item.roomName,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandBlue
                            )
                            Text(
                                "${item.sourceSender}: ${item.sourceText}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2
                            )
                            Text(
                                (if (item.isTask) "Tugas • " else "") +
                                    formatShortTs(item.tsMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle("Tugas saya (${myTasks.size})")
            }
            if (myTasks.isEmpty()) {
                item {
                    Text(
                        "Belum ada tugas untuk ${account.name}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(myTasks, key = { it.second.id }) { (room, task) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRoom(room) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(task.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${room.name} • ${TaskItem.statusLabel(task.status)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle("Room (${rooms.size})")
            }
            if (rooms.isEmpty()) {
                item {
                    Text(
                        "Belum ada room.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(rooms, key = { it.id }) { room ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRoom(room) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(room.name, style = MaterialTheme.typography.titleMedium)
                            if (room.description.isNotBlank()) {
                                Text(
                                    room.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
    )
}
