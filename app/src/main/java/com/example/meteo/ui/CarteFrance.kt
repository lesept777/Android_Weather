package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/** Repère à placer : numéro dans la liste, position et surface brûlée. */
class Repere(val numero: Int, val lon: Double, val lat: Double, val hectares: Double)

private const val OUEST = -5.3
private const val EST = 9.7
private const val SUD = 41.2
private const val NORD = 51.2
private val K = cos(Math.toRadians(46.5))
private val Rouge = Color(0xFFE53935)
private val RougeFonce = Color(0xFF7F0000)

/** France métropolitaine simplifiée ; hors cadre (outre-mer), un repère n'est pas dessiné. */
@Composable
fun CarteFrance(reperes: List<Repere>, eau: Boolean = false, flocon: Boolean = false) {
    val contexte = LocalContext.current
    val contour = remember {
        contexte.assets.open("france.txt").bufferedReader().readLines().map { ligne ->
            ligne.split(" ").map { p -> p.split(",").let { it[0].toDouble() to it[1].toDouble() } }
        }
    }
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texte = rememberTextMeasurer()
    val style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    val ratio = ((EST - OUEST) * K / (NORD - SUD)).toFloat()

    Canvas(Modifier.fillMaxWidth().aspectRatio(ratio)) {
        fun point(lon: Double, lat: Double) = Offset(
            ((lon - OUEST) / (EST - OUEST) * size.width).toFloat(),
            ((NORD - lat) / (NORD - SUD) * size.height).toFloat()
        )
        contour.forEach { anneau ->
            val chemin = Path()
            anneau.forEachIndexed { i, (x, y) ->
                val p = point(x, y)
                if (i == 0) chemin.moveTo(p.x, p.y) else chemin.lineTo(p.x, p.y)
            }
            chemin.close()
            drawPath(chemin, gris.copy(alpha = .12f))
            drawPath(chemin, gris, style = Stroke(1.dp.toPx()))
        }
        val maximum = reperes.maxOfOrNull { it.hectares }?.coerceAtLeast(1.0) ?: return@Canvas
        fun rayon(r: Repere) = (4 + 7 * sqrt(r.hectares / maximum).toFloat()).dp.toPx()
        // du plus gros au plus petit : les petits restent devant
        val dessines = mutableListOf<Repere>()
        reperes.filter { it.lon in OUEST..EST && it.lat in SUD..NORD }.sortedByDescending { it.hectares }.forEach { r ->
            val c = point(r.lon, r.lat)
            val chevauche = dessines.any {
                val autre = point(it.lon, it.lat)
                hypot(c.x - autre.x, c.y - autre.y) < rayon(r) + rayon(it)
            }
            drawCircle(Color.White, rayon(r) + 1.dp.toPx(), c)
            drawCircle(if (eau) (if (chevauche) Color(0xFF0D3C7A) else Color(0xFF1E88E5)) else if (chevauche) RougeFonce else Rouge, rayon(r), c)
            if (flocon) {
                drawCircle(Color(0xFF1565C0), rayon(r), c)
                for (k in 0..2) {
                    val t = k * Math.PI / 3
                    val d = Offset((kotlin.math.cos(t) * rayon(r) * .75).toFloat(), (kotlin.math.sin(t) * rayon(r) * .75).toFloat())
                    drawLine(Color.White, c - d, c + d, 1.5.dp.toPx())
                }
            }
            dessines.add(r)
        }
        // numéros après les points pour rester lisibles ; alternés gauche/droite si proches
        val places = mutableListOf<Offset>()
        dessines.forEach { r ->
            val c = point(r.lon, r.lat)
            val t = texte.measure("${r.numero}", style)
            var p = Offset(c.x + rayon(r) + 2.dp.toPx(), c.y - t.size.height / 2)
            if (places.any { hypot(it.x - p.x, it.y - p.y) < 12.dp.toPx() })
                p = Offset(c.x - rayon(r) - 2.dp.toPx() - t.size.width, p.y)
            drawText(t, topLeft = p)
            places.add(p)
        }
    }
}
