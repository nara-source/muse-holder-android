package com.sbmedia.museholder.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Logo monogram "MH" gaya Forgebase: geometris tajam, huruf M dan H
 * menyatu dan berbagi satu stroke vertikal, dengan potongan diagonal 45°
 * di tengahnya. Digambar dari path vector (bukan font teks) supaya tetap
 * terbaca di ukuran 24dp (top bar), 64dp (header), dan ikon launcher.
 *
 * Geometri (viewBox 100×100, garis tengah huruf):
 * - M: (12,88) → (12,12) → (30,56) → (48,12) → (66,12) → (66,88)
 * - H: palang (66,50) → (88,50) + tiang kanan (88,12) → (88,88);
 *   tiang kiri H = tiang kanan M (x=66, dipakai bersama).
 * - Potongan diagonal: garis x+y=100, celah 94..106 (lebar tegak lurus
 *   ≈ 8,5 unit) — separuh atas-kanan dan bawah-kiri digambar terpisah
 *   dengan clip.
 */
private fun monogramM(): Path = Path().apply {
    moveTo(12f, 88f)
    lineTo(12f, 12f)
    lineTo(30f, 56f)
    lineTo(48f, 12f)
    lineTo(66f, 12f)
    lineTo(66f, 88f)
}

private fun monogramH(): Path = Path().apply {
    moveTo(66f, 50f)
    lineTo(88f, 50f)
    moveTo(88f, 12f)
    lineTo(88f, 88f)
}

/** Daerah di atas garis potongan (x+y <= 94). */
private fun clipUpper(): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(94f, 0f)
    lineTo(0f, 94f)
    close()
}

/** Daerah di bawah garis potongan (x+y >= 106). */
private fun clipLower(): Path = Path().apply {
    moveTo(100f, 100f)
    lineTo(100f, 6f)
    lineTo(6f, 100f)
    close()
}

@Composable
fun LogoMonogram(
    size: Dp,
    color: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        // `size` di sini merujuk ke parameter Dp di atas, bukan ke ukuran
        // kanvas — pakai this.size (DrawScope.size, dalam px) untuk skala.
        val scaleFactor = this.size.minDimension / 100f
        val stroke = Stroke(width = 13f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
            clipPath(clipUpper()) {
                drawPath(monogramM(), color = color, style = stroke)
                drawPath(monogramH(), color = color, style = stroke)
            }
            clipPath(clipLower()) {
                drawPath(monogramM(), color = color, style = stroke)
                drawPath(monogramH(), color = color, style = stroke)
            }
        }
    }
}

/** Ukuran monogram standar: kecil (top bar), sedang, besar (header/login). */
val LogoSizeSmall: Dp = 24.dp
val LogoSizeMedium: Dp = 40.dp
val LogoSizeLarge: Dp = 64.dp
