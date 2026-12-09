package com.sbmedia.museholder.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sbmedia.museholder.api.Account

/**
 * Pemilih akun (menu akun di layar daftar room): daftar semua akun yang
 * tersimpan beserta statusnya, ketuk akun lain untuk ganti akun aktif,
 * hapus per akun, dan tambah akun baru. Mengikuti AccountStatusSheet
 * di aplikasi lama.
 */
@Composable
fun AccountDialog(
    accounts: List<Account>,
    activeAccountId: String,
    maxAccounts: Int,
    onDismiss: () -> Unit,
    onSwitch: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Akun") },
        text = {
            Column {
                Text(
                    "${accounts.size}/$maxAccounts akun tersimpan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(accounts, key = { it.id }) { acc ->
                        AccountRow(
                            account = acc,
                            isActive = acc.id == activeAccountId,
                            onSwitch = { onSwitch(acc.id); onDismiss() },
                            onRemove = { onRemove(acc.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAdd,
                enabled = accounts.size < maxAccounts
            ) { Text("Tambah akun") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun AccountRow(
    account: Account,
    isActive: Boolean,
    onSwitch: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isActive, onClick = onSwitch)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    account.name.ifBlank { account.email },
                    style = MaterialTheme.typography.titleMedium
                )
                if (isActive) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (account.email.isNotBlank()) {
                Text(
                    account.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TextButton(onClick = onRemove) { Text(if (isActive) "Keluar" else "Hapus") }
    }
}
