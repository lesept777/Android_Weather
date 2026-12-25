package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.climate.AnneeCanicule
import com.example.meteo.climate.Canicules
import com.example.meteo.data.Reglages
import kotlin.math.ceil

private val Orange = Color(0xFFE4A64A)

/** Canicules locales : jours par an, ou moyennes par 5 et 10 ans. */
@Composable
fun CarteCanicules(annees: List<AnneeCanicule>, r: Reglages, station: String?) {
    val lg = LocalLangue.current
    if (annees.isEmpty()) {
        Text(lg.t(R.string.climat_insuffisant))
        return
    }
    var pas by rememberSaveable { mutableStateOf(5) }
    val barres: List<Pair<Int, Double>> =
        if (pas == 1) annees.map { it.annee to it.jours.toDouble() }
        else Canicules.parPeriodes(annees, pas).map { it.debut to it.jours }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(R.string.c_jours_an), fontWeight = FontWeight.Bold)
            Text("${r.tempTxt(Canicules.SEUIL_JOUR, 0)} / ${r.tempTxt(Canicules.SEUIL_NUIT, 0)} · ${annees.first().annee}-${annees.last().annee}", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to R.string.c_annuel, 5 to R.string.c_5ans, 10 to R.string.c_10ans).forEach { (n, nom) ->
                    FilterChip(pas == n, { pas = n }, { Text(lg.t(nom)) })
                }
            }
            Barres(barres, pas)
            Text(if (station != null) lg.t(R.string.c_station, station) else lg.t(R.string.c_estimation), fontSize = 11.sp)
        }
    }
    val record = annees.maxByOrNull { it.jours }!!
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            if (record.jours == 0) Text(lg.t(R.string.c_aucune))
            else {
                Chiffre(lg.t(R.string.c_total), "${annees.sumOf { it.jours }} / ${annees.sumOf { it.episodes }}")
                Chiffre(lg.t(R.string.c_plus_longue), "${annees.maxOf { it.plusLongue }}")
                Chiffre(lg.t(R.string.c_annee_record), "${record.annee} (${record.jours})")
                annees.mapNotNull { it.tmaxRecord }.maxOrNull()?.let { Chiffre(lg.t(R.string.c_tmax), r.tempTxt(it)) }
            }
        }
    }
    if (annees.size >= 10) {
        var a by rememberSaveable { mutableStateOf(0) }
        var b by rememberSaveable { mutableStateOf(annees.size - 10) }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(lg.t(R.string.c_comparer), fontWeight = FontWeight.Bold)
                Choix(annees, a.coerceIn(0, annees.size - 10)) { a = it }
                Choix(annees, b.coerceIn(0, annees.size - 10)) { b = it }
            }
        }
    }
}

@Composable
private fun Chiffre(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(libelle, Modifier.weight(1f), fontSize = 14.sp)
        Text(valeur, color = Orange, fontWeight = FontWeight.Bold)
    }
}

/** Une décennie glissante, déplaçable d'un an à l'autre, et sa moyenne. */
@Composable
private fun Choix(annees: List<AnneeCanicule>, i: Int, changer: (Int) -> Unit) {
    val lg = LocalLangue.current
    val g = annees.subList(i, i + 10)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton({ changer(i - 1) }, enabled = i > 0) { Text("◀") }
        Text("${g.first().annee}-${g.last().annee}", fontSize = 14.sp)
        TextButton({ changer(i + 1) }, enabled = i < annees.size - 10) { Text("▶") }
        Spacer(Modifier.weight(1f))
        Text(String.format(lg.locale, "%.1f", g.map { it.jours }.average()), color = Orange, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Barres(barres: List<Pair<Int, Double>>, pas: Int) {
    val lg = LocalLangue.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val mesure = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    // échelle : au moins 4 jours, multiple de 4 pour des graduations entières
    val haut = (ceil(barres.maxOf { it.second } / 4).toInt() * 4).coerceAtLeast(4)
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val gauche = 22.dp.toPx()
        val sommet = 14.dp.toPx()
        val base = size.height - 14.dp.toPx()
        fun y(v: Double) = (base - (base - sommet) * v / haut).toFloat()
        for (k in 0..4) {
            val v = haut * k / 4
            drawLine(gris.copy(alpha = .2f), Offset(gauche, y(v.toDouble())), Offset(size.width, y(v.toDouble())))
            val t = mesure.measure("$v", style)
            drawText(t, topLeft = Offset(0f, y(v.toDouble()) - t.size.height / 2))
        }
        val large = (size.width - gauche) / barres.size
        barres.forEachIndexed { i, (an, v) ->
            val x = gauche + i * large
            drawRect(Orange, Offset(x + large * .15f, y(v)), Size(large * .7f, base - y(v)))
            if (pas > 1 && v > 0) {
                val t = mesure.measure(String.format(lg.locale, "%.1f", v), style)
                drawText(t, topLeft = Offset(x + (large - t.size.width) / 2, y(v) - t.size.height))
            }
            if (pas > 1 || an % 10 == 0) {
                val t = mesure.measure("$an", style)
                drawText(t, topLeft = Offset((x + (large - t.size.width) / 2).coerceIn(0f, size.width - t.size.width), base + 2.dp.toPx()))
            }
        }
    }
}
