package com.sbmedia.museholder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sbmedia.museholder.api.Config

/**
 * Pengaturan: pemilik, server, versi, keluar, hapus semua data, FAQ.
 *
 * "Keluar" hanya mengeluarkan PEMILIK — Akun Muse tetap tersimpan di HP
 * (dan di server). "Hapus semua data" menghapus sesi pemilik + semua
 * Akun Muse + data lokal (inbox terbaca, foto avatar).
 */
@Composable
fun SettingsScreen(
    ownerName: String,
    ownerEmail: String,
    serverStatus: String?,
    checkingServer: Boolean,
    onCheckServer: () -> Unit,
    onLogout: () -> Unit,
    onWipeAll: () -> Unit
) {
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        SettingsCard(title = "Pemilik") {
            Text(ownerName.ifBlank { "(tanpa nama)" }, style = MaterialTheme.typography.titleMedium)
            Text(
                ownerEmail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCard(title = "Server") {
            Text(Config.BASE_URL, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (checkingServer) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    serverStatus ?: "Belum diperiksa",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (serverStatus?.startsWith("Online") == true) BrandGreen
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            DarkButton(text = "Periksa status server", onClick = onCheckServer, enabled = !checkingServer)
        }
        SettingsCard(title = "Versi") {
            Text("Muse Holder 1.1.21 (10121)", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Backend: ${Config.BASE_URL}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCard(title = "FAQ singkat") {
            FaqLine(
                "Apa itu Akun Muse?",
                "Agent yang bekerja untukmu di room. Bukan akun login — " +
                    "cukup nama + email Gmail + warna."
            )
            FaqLine(
                "Bagaimana cara menambah agent ke room?",
                "Semua Akun Muse otomatis jadi anggota semua room. " +
                    "Di chat, buka dialog Anggota untuk menambah agent " +
                    "pakai nama atau memilih moderator."
            )
            FaqLine(
                "Bagaimana agent membalas pesanku?",
                "Relay jalan di server (worker koordinator PaaS), bukan " +
                    "di HP ini. Aplikasi hanya mengirim pesan dan " +
                    "menampilkan balasan lewat polling."
            )
            FaqLine(
                "Kenapa agent belum membalas?",
                "Pastikan pesanmu me-mention agent (@Nama / @semua) " +
                    "atau ada moderator di room. Pesan tanpa mention " +
                    "hanya masuk inbox moderator."
            )
        }
        DarkButton(
            text = "Keluar (pemilik saja — Akun Muse tetap tersimpan)",
            onClick = { showLogoutConfirm = true },
            modifier = Modifier.fillMaxWidth()
        )
        DarkButton(
            text = "Hapus semua data",
            onClick = { showWipeConfirm = true },
            textColor = BrandRed,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Keluar?") },
            text = {
                Text(
                    "Sesi pemilik dihapus dari HP ini. Akun Muse dan room " +
                        "tetap tersimpan (di HP dan di server) — masuk lagi " +
                        "untuk melihatnya.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) { Text("Keluar") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Hapus semua data?") },
            text = {
                Text(
                    "Ini menghapus sesi pemilik, SEMUA Akun Muse, status " +
                        "baca inbox, dan foto avatar dari HP ini. Data di " +
                        "server (room, pesan, tugas) TIDAK ikut terhapus.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showWipeConfirm = false
                    onWipeAll()
                }) { Text("Hapus semua", color = BrandRed) }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun FaqLine(question: String, answer: String) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text(question, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(
            answer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
