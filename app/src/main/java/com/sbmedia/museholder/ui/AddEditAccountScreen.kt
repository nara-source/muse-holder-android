package com.sbmedia.museholder.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sbmedia.museholder.api.MUSE_ACCOUNT_COLOR_NAMES
import com.sbmedia.museholder.api.MuseAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Form tambah / edit Akun Muse (agent): Nama agent + Email Gmail
 * (validasi format email) + Warna (10 pilihan) + Foto avatar opsional.
 *
 * TANPA password, TANPA login. Sesudah simpan: sync ke server, lalu
 * buka ruang kerja akun itu (diatur pemanggil).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditAccountScreen(
    account: MuseAccount?,
    busy: Boolean,
    error: String?,
    onSave: (name: String, email: String, colorIndex: Int, avatarUri: Uri?, clearPhoto: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val isEdit = account != null
    var name by remember { mutableStateOf(account?.name ?: "") }
    var email by remember { mutableStateOf(account?.email ?: "") }
    var colorIndex by remember { mutableStateOf(account?.colorIndex ?: 0) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            removePhoto = false
        }
    }

    val pickedBitmap = rememberContentBitmap(pickedUri)
    val existingPhoto = rememberFileBitmap(
        if (removePhoto) null else account?.avatarPath
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEdit) "Edit Akun Muse" else "Tambah Akun Muse") },
                navigationIcon = {
                    TextButton(onClick = onCancel) { Text("‹ Batal") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama agent (mis. Sarah)") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Gmail agent") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Warna avatar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until 5) {
                        val idx = row * 5 + i
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ColorChoiceCircle(
                                colorIndex = idx,
                                selected = colorIndex == idx,
                                onClick = { if (!busy) colorIndex = idx }
                            )
                            Text(
                                MUSE_ACCOUNT_COLOR_NAMES[idx],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                "Foto avatar (opsional)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val preview: Bitmap? = pickedBitmap ?: existingPhoto
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Foto avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                    )
                } else {
                    AvatarCircle(
                        name = name.ifBlank { "?" },
                        colorIndex = colorIndex,
                        photoBitmap = null,
                        sizeDp = 64
                    )
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    DarkButton(
                        text = "Pilih foto",
                        onClick = { pickPhoto.launch("image/*") },
                        enabled = !busy
                    )
                    if (preview != null) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                pickedUri = null
                                removePhoto = true
                            },
                            enabled = !busy
                        ) { Text("Hapus foto", color = BrandRed) }
                    }
                }
            }
            if (formError != null) {
                Text(
                    formError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (error != null) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            GradientButton(
                text = if (isEdit) "Simpan" else "Simpan & Buka",
                onClick = {
                    val n = name.trim()
                    val e = email.trim()
                    when {
                        n.isEmpty() -> formError = "Nama agent wajib diisi"
                        e.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(e).matches() ->
                            formError = "Email Gmail tidak valid"
                        else -> {
                            formError = null
                            onSave(n, e, colorIndex, pickedUri, removePhoto)
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Muat bitmap dari content Uri pilihan pengguna (pratinjau foto avatar). */
@Composable
private fun rememberContentBitmap(uri: Uri?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            if (uri == null) null
            else try {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
            } catch (_: Exception) {
                null
            }
        }
    }
    return bitmap
}
