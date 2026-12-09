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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sbmedia.museholder.api.MuseAccount

/**
 * BERANDA — daftar Akun Muse (agent), seperti screenshot 1.1.18:
 * header kartu gradient + logo monogram + "Muse Holder", baris
 * "Masuk sebagai: <email>" + tombol "?", tombol "+ Tambah Akun" +
 * "Refresh", teks "n/10 akun", banner inbox, daftar kartu akun.
 *
 * SATU pemilik aplikasi; tiap kartu = satu Akun Muse (bukan akun login).
 * Ketuk kartu = Buka (ruang kerja agent).
 */
@Composable
fun AccountsScreen(
    accounts: List<MuseAccount>,
    unreadCount: Int,
    ownerEmail: String,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (MuseAccount) -> Unit,
    onEdit: (MuseAccount) -> Unit,
    onDelete: (MuseAccount) -> Unit,
    onLogoutSession: (MuseAccount) -> Unit,
    onOpenInbox: () -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MuseAccount?>(null) }
    var logoutTarget by remember { mutableStateOf<MuseAccount?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            // Header gradient + logo + nama aplikasi.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(brandGradient())
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoMonogram(size = LogoSizeLarge)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "Muse Holder",
                        style = MaterialTheme.typography.headlineMedium,
                        color = androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Masuk sebagai: $ownerEmail",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showInfo = true }) { Text("?") }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientButton(
                    text = "+ Tambah Akun",
                    onClick = onAdd,
                    enabled = accounts.size < 10,
                    modifier = Modifier.weight(1f)
                )
                DarkButton(
                    text = "Refresh",
                    onClick = onRefresh,
                    enabled = !refreshing
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${accounts.size}/10 akun",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (refreshing) {
                    Spacer(Modifier.width(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
        }
        if (unreadCount > 0) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkSurface2)
                        .clickable(onClick = onOpenInbox)
                        .padding(16.dp)
                ) {
                    Text(
                        "$unreadCount pesan menunggu agent — ketuk untuk buka ruang kerja",
                        style = MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
        }
        if (accounts.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Belum ada Akun Muse", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tambah Akun Muse (agent) — isi nama + email Gmail + warna. " +
                            "Akun Muse bukan akun login; relay-nya jalan di server.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(accounts, key = { it.id }) { account ->
                AccountCard(
                    account = account,
                    onOpen = { onOpen(account) },
                    onEdit = { onEdit(account) },
                    onDelete = { deleteTarget = account },
                    onLogoutSession = { logoutTarget = account }
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Tentang Akun Muse") },
            text = {
                Text(
                    "Akun Muse adalah agent yang bekerja untukmu di room. " +
                        "Satu akun = satu agent (mis. Sarah, Nara). Tambah akun " +
                        "cukup isi nama + email Gmail + warna — tanpa password, " +
                        "tanpa login. Semua Akun Muse otomatis jadi anggota " +
                        "semua room. Balasan agent dikerjakan relay di server, " +
                        "bukan di HP ini.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) { Text("Tutup") }
            }
        )
    }

    deleteTarget?.let { account ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus akun \"${account.name}\"?") },
            text = {
                Text(
                    "Akun dihapus dari daftar dan dari server. Slot-nya bebas " +
                        "dipakai akun baru. Tugas yang sedang dikerjakan agent " +
                        "ini di room tidak ikut terhapus.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    onDelete(account)
                }) { Text("Hapus", color = BrandRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }

    logoutTarget?.let { account ->
        AlertDialog(
            onDismissRequest = { logoutTarget = null },
            title = { Text("Keluar sesi \"${account.name}\"?") },
            text = {
                Text(
                    "Sesi akun ini dibersihkan (status jadi Belum login). " +
                        "Akun tetap ada di daftar — sinkronkan lagi untuk " +
                        "mengaktifkannya.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    logoutTarget = null
                    onLogoutSession(account)
                }) { Text("Keluar sesi") }
            },
            dismissButton = {
                TextButton(onClick = { logoutTarget = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun AccountCard(
    account: MuseAccount,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLogoutSession: () -> Unit
) {
    val photo = rememberFileBitmap(account.avatarPath)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(
                    name = account.name,
                    colorIndex = account.colorIndex,
                    photoBitmap = photo,
                    sizeDp = 52
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.titleMedium,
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
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(text = "Buka", onClick = onOpen)
                DarkButton(text = "Edit", onClick = onEdit)
                DarkButton(text = "Hapus", onClick = onDelete, textColor = BrandRed)
                if (account.hasSession) {
                    DarkButton(text = "Keluar sesi", onClick = onLogoutSession)
                }
            }
        }
    }
}
