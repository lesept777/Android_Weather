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
import com.example.meteo.R
import kotlin.math.pow
import kotlin.math.log10
import kotlin.math.floor

private val Orange = Color(0xFFE4A64A)

private class Annee(val an: Int, val valeurs: List<Double>)

private class Commune(val debut: Int, val fin: Int, val critere: String, val nom: String,
                      val departement: String, val hectares: Double, val mois: Int, val annee: Int)

/** Événements affichés sous les boutons de l'onglet Climat : incendies de forêt en France (BDIFF). */
@Composable
fun Evenements() {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    fun lignes(nom: String) = contexte.assets.open(nom).bufferedReader().readLines().map { it.split(";") }
    val annees = remember {
        lignes("incendies_fr.csv").map { c -> Annee(c[0].toInt(), c.drop(1).map { it.toDouble() }) }
    }
    val communes = remember {
        lignes("incendies_communes.csv").map { c ->
            Commune(c[0].toInt(), c[1].toInt(), c[2], c[3], c[4], c[5].toDouble(), c[6].toInt(), c[7].toInt())
        }
    }
    var mesure by remember { mutableStateOf(0) }
    var pas by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(false) }
    var infos by remember { mutableStateOf(false) }
    var choisi by remember(pas) { mutableStateOf(-1) }
    val groupes = annees.drop(annees.size % pas).chunked(pas)
    val valeurs = groupes.map { g ->
        val somme = g.sumOf { it.valeurs[mesure] }
        if (total && pas > 1) somme else somme / g.size
    }
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.e_incendies), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    Puces(listOf(R.string.e_nombre, R.string.e_foret, R.string.e_surface), mesure) { mesure = it }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }
    if (pas > 1) Puces(listOf(R.string.c_moyenne_an, R.string.c_total_periode), if (total) 1 else 0) { total = it == 1 }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(groupes.map { it.first().an to it.last().an }, valeurs, choisi) { choisi = it }
        }
    }
    val selection = groupes.getOrNull(choisi)
    if (selection == null) Text(lg.t(R.string.c_toucher), fontSize = 14.sp)
    else {
        val debut = selection.first().an
        val fin = selection.last().an
        val titre = if (debut == fin) "$debut" else "$debut-$fin"
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(titre, fontWeight = FontWeight.Bold)
                listOf(R.string.e_nombre, R.string.e_foret, R.string.e_surface).forEachIndexed { i, nom ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(lg.t(nom), Modifier.weight(1f))
                        Text(nombre(selection.sumOf { it.valeurs[i] }), color = Orange, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        val critere = if (mesure == 1) "f" else "t"
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lg.t(R.string.e_communes) + " · " + titre, fontWeight = FontWeight.Bold)
                communes.filter { it.debut == debut && it.fin == fin && it.critere == critere }.forEach { c ->
                    val mois = java.time.Month.of(c.mois).getDisplayName(java.time.format.TextStyle.SHORT, lg.locale)
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("${c.nom} (${c.departement})", fontSize = 14.sp)
                            Text(if (debut == fin) mois else "$mois ${c.annee}", fontSize = 12.sp)
                        }
                        Text(nombre(c.hectares) + " ha", color = Orange, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    Text(lg.t(R.string.e_source), fontSize = 12.sp)
    if (infos) AlertDialog(
        onDismissRequest = { infos = false },
        text = { Text(lg.t(R.string.e_info), Modifier.verticalScroll(rememberScrollState())) },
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
private fun Histogramme(periodes: List<Pair<Int, Int>>, valeurs: List<Double>, choisi: Int, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texte = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    val courant by rememberUpdatedState(choisi)
    val changer by rememberUpdatedState(choisir)
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)
    val maximum = valeurs.maxOfOrNull { it }?.coerceAtLeast(4.0) ?: return
    // quatre graduations « rondes »
    val brut = maximum / 4
    val unite = 10.0.pow(floor(log10(brut)))
    val pas = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * unite >= brut } * unite
    val haut = pas * 4

    Canvas(Modifier.fillMaxWidth().height(210.dp).pointerInput(periodes) {
        detectTapGestures { point ->
            val gauche = 36.dp.toPx()
            val i = ((point.x - gauche) / ((size.width - gauche) / periodes.size)).toInt()
                .coerceIn(0, periodes.size - 1)
            changer(if (courant == i) -1 else i)
        }
    }) {
        val gauche = 36.dp.toPx()
        val sommet = 6.dp.toPx()
        val base = size.height - 26.dp.toPx()
        val large = (size.width - gauche) / valeurs.size
        for (k in 0..4) {
            val y = base - (base - sommet) * k / 4
            drawLine(gris.copy(alpha = .2f), Offset(gauche, y), Offset(size.width, y))
            val t = texte.measure(nombre(pas * k), style)
            drawText(t, topLeft = Offset(0f, y - t.size.height / 2))
        }
        valeurs.forEachIndexed { i, v ->
            val x = gauche + i * large
            val (debut, fin) = periodes[i]
            if (i == choisi) drawRect(gris.copy(alpha = .18f), Offset(x, sommet), Size(large, base - sommet))
            val repere = debut != fin || debut % 5 == 0
            if (repere) drawLine(gris.copy(alpha = .2f), Offset(x + large / 2, sommet), Offset(x + large / 2, base))
            val h = ((base - sommet) * v / haut).toFloat()
            drawRect(Orange, Offset(x + large * .12f, base - h), Size(large * .76f, h))
            if (repere) listOfNotNull(debut, fin.takeIf { it != debut }).forEachIndexed { ligne, an ->
                val t = texte.measure("$an", style)
                drawText(t, topLeft = Offset((x + (large - t.size.width) / 2).coerceIn(0f, size.width - t.size.width),
                    base + 2.dp.toPx() + ligne * 11.dp.toPx()))
            }
        }
    }
}
