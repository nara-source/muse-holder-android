package com.sbmedia.museholder.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sbmedia.museholder.api.MUSE_ACCOUNT_COLORS
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tombol utama: gradient horizontal ungu → biru, teks putih. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            // brandGradient() = Brush, DarkSurface2 = Color — tidak bisa
            // dicampur dalam satu if (tidak ada overload background yang cocok).
            .then(if (enabled) Modifier.background(brandGradient()) else Modifier.background(DarkSurface2))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Tombol sekunder gelap (#2A2A2A). */
@Composable
fun DarkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = Color.White
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = DarkSurface2,
            contentColor = textColor,
            disabledContainerColor = DarkSurface2,
            disabledContentColor = GreyText
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Text(text, color = textColor)
    }
}

/** Avatar lingkaran: foto bila ada, sonst lingkaran warna + inisial putih tebal. */
@Composable
fun AvatarCircle(
    name: String,
    colorIndex: Int,
    photoBitmap: Bitmap?,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val color = Color(MUSE_ACCOUNT_COLORS[colorIndex.coerceIn(0, 9)])
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape)
            )
        } else {
            Text(
                name.trim().take(1).uppercase().ifBlank { "?" },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.42).sp
            )
        }
    }
}

/** Titik status kecil: hijau bila aktif, abu-abu bila tidak. */
@Composable
fun StatusDot(active: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (active) BrandGreen else GreyText)
    )
}

/**
 * Teks status akun seperti aplikasi lama: "Aktif — terakhir 05/12 11:01"
 * bila pernah aktif, "Belum login" bila belum pernah.
 */
fun statusText(lastActive: Long, hasSession: Boolean): String {
    if (lastActive > 0) {
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        return "Aktif — terakhir ${fmt.format(Date(lastActive))}"
    }
    if (hasSession) return "Sesi tersimpan"
    return "Belum login"
}

/** Format jam "dd/MM HH:mm" untuk kutipan inbox. */
fun formatShortTs(millis: Long): String {
    if (millis <= 0) return ""
    return SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(millis))
}

/** Lingkaran warna pemilih warna (dipakai form tambah/edit akun). */
@Composable
fun ColorChoiceCircle(
    colorIndex: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(MUSE_ACCOUNT_COLORS[colorIndex.coerceIn(0, 9)]))
            .then(
                if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                else Modifier.border(1.dp, GreyText, CircleShape)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
