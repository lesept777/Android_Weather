package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.meteo.R

private val Orange = Color(0xFFE4A64A)

private class Annee(val an: Int, val valeurs: List<Double>)

/** Bouton et fenêtre des événements. Pour l'instant : incendies de forêt en France (BDIFF). */
@Composable
fun BoutonEvenements() {
    val lg = LocalLangue.current
    var ouvert by remember { mutableStateOf(false) }
    OutlinedButton({ ouvert = true }) { Text(lg.t(R.string.e_evenements)) }
    if (ouvert) Dialog({ ouvert = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { Incendies { ouvert = false } }
    }
}

@Composable
private fun Incendies(fermer: () -> Unit) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    val annees = remember {
        contexte.assets.open("incendies_fr.csv").bufferedReader().readLines()
            .map { it.split(";") }
            .map { c -> Annee(c[0].toInt(), c.drop(1).map { it.toDouble() }) }
    }
    var mesure by remember { mutableStateOf(0) }
    var pas by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(false) }
    var infos by remember { mutableStateOf(false) }
    val groupes = annees.drop(annees.size % pas).chunked(pas)
    val valeurs = groupes.map { g ->
        val somme = g.sumOf { it.valeurs[mesure] }
        if (total) somme else somme / g.size
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lg.t(R.string.e_incendies), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
            IconButton(fermer) { Text("✕", fontSize = 20.sp) }
        }
        Puces(listOf(R.string.e_nombre, R.string.e_foret, R.string.e_surface), mesure) { mesure = it }
        Puces(listOf(R.string.c_annuel, R.string.c_5ans, R.string.c_10ans), listOf(1, 5, 10).indexOf(pas)) {
            pas = listOf(1, 5, 10)[it]
        }
        if (pas > 1) Puces(listOf(R.string.c_moyenne_an, R.string.c_total_periode), if (total) 1 else 0) { total = it == 1 }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) { Histogramme(groupes.map { it.first().an to it.last().an }, valeurs) }
        }
        Text(lg.t(R.string.e_source), fontSize = 12.sp)
    }
    if (infos) AlertDialog(
        onDismissRequest = { infos = false },
        text = { Text(lg.t(R.string.e_info)) },
        confirmButton = { TextButton({ infos = false }) { Text(lg.t(R.string.c_fermer)) } }
    )
}

@Composable
private fun Puces(noms: List<Int>, choix: Int, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        noms.forEachIndexed { i, nom -> FilterChip(choix == i, { choisir(i) }, { Text(lg.t(nom)) }) }
    }
}

@Composable
private fun Histogramme(periodes: List<Pair<Int, Int>>, valeurs: List<Double>) {
    val lg = LocalLangue.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texte = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    var choisi by remember(periodes, valeurs) { mutableStateOf(-1) }
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)
    val haut = valeurs.maxOfOrNull { it }?.coerceAtLeast(1.0) ?: return

    val p = periodes.getOrNull(choisi)
    Text(
        if (p == null) " " else (if (p.first == p.second) "${p.first}" else "${p.first}-${p.second}") +
            " : " + nombre(valeurs[choisi]),
        color = Orange, fontWeight = FontWeight.Bold
    )
    Text(nombre(haut), fontSize = 10.sp)
    Canvas(Modifier.fillMaxWidth().height(200.dp).pointerInput(periodes, valeurs) {
        detectTapGestures { point ->
            val i = (point.x / (size.width.toFloat() / valeurs.size)).toInt().coerceIn(0, valeurs.size - 1)
            choisi = if (choisi == i) -1 else i
        }
    }) {
        val base = size.height - 26.dp.toPx()
        val large = size.width / valeurs.size
        drawLine(gris.copy(alpha = .3f), Offset(0f, 0f), Offset(size.width, 0f))
        drawLine(gris, Offset(0f, base), Offset(size.width, base))
        valeurs.forEachIndexed { i, v ->
            val h = (base * v / haut).toFloat()
            drawRect(Orange.copy(alpha = if (choisi < 0 || choisi == i) 1f else .5f),
                Offset(i * large + large * .12f, base - h), Size(large * .76f, h))
            val (debut, fin) = periodes[i]
            listOfNotNull(debut, fin.takeIf { it != debut }).forEachIndexed { ligne, an ->
                val t = texte.measure("$an", style)
                drawText(t, topLeft = Offset(i * large + (large - t.size.width) / 2,
                    base + 2.dp.toPx() + ligne * 11.dp.toPx()))
            }
        }
    }
}
