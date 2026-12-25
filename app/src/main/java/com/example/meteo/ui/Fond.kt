package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.meteo.R
import com.example.meteo.Ville
import kotlin.math.abs

/** Décor : Paris (jour en thème clair, nuit en sombre), dégradé selon le ciel ailleurs, globe pour Climat. */
@Composable
fun Fond(ville: Ville, code: Int, climat: Boolean) {
    val fond = MaterialTheme.colorScheme.background
    val sombre = fond.luminance() < .5f
    val haut = Color(when {
        code >= 51 -> if (sombre) 0xFF1D2A3D else 0xFFA9BCD0
        code >= 2 -> if (sombre) 0xFF1B3050 else 0xFFBDD6EE
        else -> if (sombre) 0xFF12336A else 0xFF8EC5F7
    })
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(haut, fond, fond)))) {
        if (climat) Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width, size.width * .55f)
            val r = size.width * .5f
            drawCircle(Brush.radialGradient(listOf(Color(0x8869B9E9), Color.Transparent), c, r * 1.25f), r * 1.25f, c)
            drawCircle(Brush.linearGradient(listOf(Color(0xFF69B9E9), Color(0xFF173B60)),
                Offset(c.x - r, c.y - r), c), r, c)
        } else if (abs(ville.lat - 48.8566) < .2 && abs(ville.lon - 2.3522) < .3) {
            Box(Modifier.fillMaxWidth().aspectRatio(907f / 864f)) {
                Image(painterResource(if (sombre) R.drawable.paris_nuit else R.drawable.paris_jour), null,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to fond.copy(alpha = .75f), .3f to Color.Transparent, .75f to Color.Transparent, 1f to fond)))
            }
        }
    }
}
