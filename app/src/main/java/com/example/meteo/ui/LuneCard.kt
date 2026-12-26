package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.Lune
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.*

/** Phase dessinée, lever, coucher et prochaines lunes. */
@Composable
fun CarteLune(ville: Ville, fuseau: String) {
    val lg = LocalLangue.current
    val zone = remember(fuseau) { runCatching { ZoneId.of(fuseau) }.getOrDefault(ZoneId.systemDefault()) }
    val maintenant = Instant.now()
    val jour = maintenant.atZone(zone).toLocalDate()
    val heure = maintenant.epochSecond / 3600
    val e = remember(heure) { Lune.etat(maintenant) }
    val (lever, coucher) = remember(jour, ville.lat, ville.lon) { Lune.leverCoucher(jour, zone, ville.lat, ville.lon) }
    val pleine = remember(heure) { Lune.prochaine(maintenant, 0.5) }
    val nouvelle = remember(heure) { Lune.prochaine(maintenant, 0.0) }
    val h = DateTimeFormatter.ofPattern("HH:mm")
    val date = DateTimeFormatter.ofPattern("EEE d MMM", lg.locale)
    fun heureDe(t: Instant?) = t?.atZone(zone)?.format(h) ?: "—"
    // 8 phases, chacune centrée sur sa valeur exacte
    val noms = listOf(R.string.l_nouvelle, R.string.l_premier_croissant, R.string.l_premier_quartier,
        R.string.l_gibbeuse_croissante, R.string.l_pleine, R.string.l_gibbeuse_decroissante,
        R.string.l_dernier_quartier, R.string.l_dernier_croissant)

    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DessinLune(e.phase, ville.lat < 0)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(lg.t(noms[(e.phase * 8).roundToInt() % 8]), fontWeight = FontWeight.Bold)
                    Text(lg.t(R.string.l_eclairee) + " : ${(e.eclairee * 100).roundToInt()} %", fontSize = 13.sp)
                    Text(lg.t(R.string.l_age) + " : " + String.format(lg.locale, "%.1f", e.phase * 29.53), fontSize = 13.sp)
                    Text("${(e.distanceKm / 1000).roundToInt()} 000 km", fontSize = 13.sp)
                }
            }
            Text(lg.t(R.string.l_lever) + " : ${heureDe(lever)}   ·   " + lg.t(R.string.l_coucher) + " : ${heureDe(coucher)}", fontSize = 14.sp)
            Text(lg.t(R.string.l_prochaine_pleine) + " : " + pleine.atZone(zone).format(date), fontSize = 13.sp)
            Text(lg.t(R.string.l_prochaine_nouvelle) + " : " + nouvelle.atZone(zone).format(date), fontSize = 13.sp)
        }
    }
}

@Composable
private fun DessinLune(phase: Double, austral: Boolean) {
    Canvas(Modifier.size(84.dp)) {
        val r = size.width / 2
        val c = Offset(r, r)
        drawCircle(Color(0xFF45516A), r, c)
        val cosinus = cos(2 * PI * phase).toFloat()
        val rx = max(abs(cosinus) * r, .5f)
        val eclaire = Path().apply {
            arcTo(Rect(c, r), -90f, 180f, false)
            arcTo(Rect(c.x - rx, 0f, c.x + rx, 2 * r), 90f, if (cosinus > 0) -180f else 180f, false)
            close()
        }
        // croissante : éclairée à droite (inversé dans l'hémisphère sud)
        val miroir = (phase > .5) != austral
        scale(if (miroir) -1f else 1f, 1f, c) { drawPath(eclaire, Color(0xFFF2EBD3)) }
    }
}
