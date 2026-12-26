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
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val evenements = remember(jour, ville.lat, ville.lon) {
        (-1L..2L).map { Lune.leverCoucher(jour.plusDays(it), zone, ville.lat, ville.lon) }
    }
    val levers = evenements.mapNotNull { it.first }.sorted()
    val couchers = evenements.mapNotNull { it.second }.sorted()
    val prochainCoucher = couchers.firstOrNull { it.isAfter(maintenant) }
    val dernierLever = levers.lastOrNull { !it.isAfter(maintenant) }
    // levée : le dernier lever est plus récent que le dernier coucher
    val levee = dernierLever != null &&
        couchers.none { it.isAfter(dernierLever) && !it.isAfter(maintenant) }
    val lever = if (levee) dernierLever else levers.firstOrNull { it.isAfter(maintenant) }
    val coucher = if (levee) prochainCoucher else couchers.firstOrNull { lever != null && it.isAfter(lever) }
    val part = if (levee && lever != null && coucher != null)
        (maintenant.epochSecond - lever.epochSecond).toFloat() / (coucher.epochSecond - lever.epochSecond) else null
    val pleine = remember(heure) { Lune.prochaine(maintenant, 0.5) }
    val nouvelle = remember(heure) { Lune.prochaine(maintenant, 0.0) }
    val h = DateTimeFormatter.ofPattern("HH:mm")
    val date = DateTimeFormatter.ofPattern("EEE d MMM", lg.locale)
    // le jour est précisé quand l'événement n'est pas aujourd'hui
    val court = DateTimeFormatter.ofPattern("EEE HH:mm", lg.locale)
    fun heureDe(t: Instant?): String {
        val z = t?.atZone(zone) ?: return "—"
        return z.format(if (z.toLocalDate() == jour) h else court)
    }
    // 8 phases, chacune centrée sur sa valeur exacte
    val noms = listOf(R.string.l_nouvelle, R.string.l_premier_croissant, R.string.l_premier_quartier,
        R.string.l_gibbeuse_croissante, R.string.l_pleine, R.string.l_gibbeuse_decroissante,
        R.string.l_dernier_quartier, R.string.l_dernier_croissant)

    // même transparence que les autres blocs en thème clair
    val clair = MaterialTheme.colorScheme.background.red > .5f
    Card(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = if (clair) CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = .55f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Texte(lg.t(noms[(e.phase * 8).roundToInt() % 8]), FontWeight.Medium)
                    Texte(lg.t(R.string.l_eclairee) + " : ${(e.eclairee * 100).roundToInt()} %")
                    Texte(lg.t(R.string.l_age) + " : " + String.format(lg.locale, "%.1f", e.phase * 29.53))
                    Texte(lg.t(R.string.l_distance) + " : ${(e.distanceKm / 1000).roundToInt()} 000 km")
                }
                DessinLune(e.phase, ville.lat < 0)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Column {
                    Texte(lg.t(R.string.l_lever))
                    Texte(heureDe(lever))
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                        val marge = 6.dp.toPx()
                        val haut = size.height - marge
                        val arc = Path().apply {
                            moveTo(0f, size.height)
                            quadraticBezierTo(size.width / 2, marge - haut, size.width, size.height)
                        }
                        drawPath(arc, CouleurArc, style = Stroke(2.dp.toPx()))
                        if (part != null && part in 0f..1f) {
                            val y = size.height - 4 * part * (1 - part) * haut
                            drawCircle(CouleurArc, marge, Offset(part * size.width, y))
                        }
                    }
                    if (lever != null && coucher != null) {
                        val minutes = (coucher.epochSecond - lever.epochSecond) / 60
                        Texte("%d h %02d".format(minutes / 60, minutes % 60))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Texte(lg.t(R.string.l_coucher))
                    Texte(heureDe(coucher))
                }
            }
            Texte(lg.t(R.string.l_prochaine_pleine) + " : " + pleine.atZone(zone).format(date))
            Texte(lg.t(R.string.l_prochaine_nouvelle) + " : " + nouvelle.atZone(zone).format(date))
        }
    }
}

private val CouleurArc = Color(0xFF9DB4D8)

/** Une seule taille pour tous les textes du bloc. */
@Composable
private fun Texte(t: String, graisse: FontWeight = FontWeight.Normal) =
    Text(t, fontSize = 14.sp, fontWeight = graisse)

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
