package com.example.meteo.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import kotlin.math.ceil
import kotlin.math.floor

private val Orange = Color(0xFFE4A64A)
private val Bleu = Color(0xFF3C9BD6)

private class Annee(val an: Int, val valeurs: List<Double>)

private class Commune(val debut: Int, val fin: Int, val critere: String, val nom: String,
                      val departement: String, val hectares: Double, val mois: Int, val annee: Int,
                      val lon: Double?, val lat: Double?)

/** Événements affichés sous les boutons de l'onglet Climat : incendies de forêt en France (BDIFF). */
@Composable
fun Evenements(ville: com.example.meteo.Ville) {
    var type by remember { mutableStateOf(0) }
    val enFrance = estEnFrance(ville)
    Choix4(type) { type = it }
    when (type) {
        0 -> if (enFrance) Feux() else FeuxPays(ville)
        3 -> Froid(ville)
        else -> Pluies(ville, type == 1)
    }
}

@Composable
private fun Feux() {
    val un = LocalUnites.current
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    fun lignes(nom: String) = contexte.assets.open(nom).bufferedReader().readLines().map { it.split(";") }
    val annees = remember {
        lignes("incendies_fr.csv").map { c -> Annee(c[0].toInt(), c.drop(1).map { it.toDouble() }) }
    }
    val communes = remember {
        lignes("incendies_communes.csv").map { c ->
            Commune(c[0].toInt(), c[1].toInt(), c[2], c[3], c[4], c[5].toDouble(), c[6].toInt(), c[7].toInt(),
                c.getOrNull(8)?.toDoubleOrNull(), c.getOrNull(9)?.toDoubleOrNull())
        }
    }
    // nombre de feux par classe de surface : année -> (critère -> 5 effectifs)
    val classes = remember {
        lignes("incendies_classes.csv").associate { c -> (c[0].toInt() to c[1]) to c.drop(2).map { it.toInt() } }
    }
    var mesure by remember { mutableStateOf(0) }
    var foret by remember { mutableStateOf(false) }
    // colonnes du fichier : nombre, forêt (ha), total (ha), nombre d'incendies ayant touché la forêt
    val colonnes = listOf(if (foret) 3 else 0, if (foret) 1 else 2)
    var pas by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(false) }
    var infos by remember { mutableStateOf(false) }
    var choisi by remember(pas) { mutableStateOf(-1) }
    val periodes = com.example.meteo.climate.tranches(annees, pas) { it.an }
    val groupes = periodes.map { it.elements }
    val valeurs = groupes.map { g ->
        val somme = g.sumOf { it.valeurs[colonnes[mesure]] }
        val v = if (total && pas > 1) somme else somme / g.size
        if (mesure == 1) un.surface(v.toDouble()) else v.toDouble()
    }
    fun nombre(v: Double) = String.format(lg.locale, "%,.0f", v)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.e_incendies), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(foret, { foret = it })
        Text(lg.t(R.string.e_seulement_foret), fontSize = 14.sp)
    }
    Puces(listOf(R.string.e_nombre, R.string.e_surface), mesure) { mesure = it }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }
    if (pas > 1) Puces(listOf(R.string.c_moyenne_an, R.string.c_total_periode), if (total) 1 else 0) { total = it == 1 }
    Carton(teinte = 1) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(periodes.map { it.debut to it.fin }, valeurs, choisi) { choisi = it }
        }
    }
    val selection = groupes.getOrNull(choisi)
    if (selection == null) Text(lg.t(R.string.c_toucher), fontSize = 14.sp)
    else {
        val debut = selection.first().an
        val fin = selection.last().an
        val titre = if (debut == fin) "$debut" else "$debut-$fin"
        Carton(teinte = 3) {
            Column(Modifier.padding(12.dp)) {
                Text(titre, fontWeight = FontWeight.Bold)
                listOf(R.string.e_nombre, R.string.e_surface).forEachIndexed { i, nom ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(lg.t(nom), Modifier.weight(1f))
                        Text(nombre(selection.sumOf { it.valeurs[colonnes[i]] }.toDouble().let { if (i == 1) un.surface(it) else it }), color = Bleu, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        val critere = if (foret) "f" else "t"
        val effectifs = (0..4).map { k -> selection.sumOf { classes[it.an to critere]?.get(k) ?: 0 } }
        Carton(teinte = 4) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(lg.t(R.string.e_tailles) + " · " + titre, fontWeight = FontWeight.Bold)
                Camembert(effectifs)
            }
        }
        Carton(teinte = 5) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lg.t(R.string.e_communes) + " · " + titre, fontWeight = FontWeight.Bold)
                val premieres = communes.filter { it.debut == debut && it.fin == fin && it.critere == critere }
                premieres.forEachIndexed { rang, c ->
                    val mois = java.time.Month.of(c.mois).getDisplayName(java.time.format.TextStyle.SHORT, lg.locale)
                    Row(Modifier.fillMaxWidth()) {
                        Text("${rang + 1}. ${c.nom} (${c.departement}) · " + if (debut == fin) mois else "$mois ${c.annee}",
                            Modifier.weight(1f), fontSize = 14.sp)
                        Text(nombre(un.surface(c.hectares)) + " " + un.uniteSurface, color = Bleu, fontWeight = FontWeight.Bold)
                    }
                }
                CarteFrance(premieres.mapIndexedNotNull { rang, c ->
                    if (c.lon == null || c.lat == null) null else Repere(rang + 1, c.lon, c.lat, c.hectares)
                })
                Text(lg.t(R.string.e_carte), fontSize = 11.sp)
            }
        }
    }
    Text(lg.t(R.string.e_source), fontSize = 12.sp)
    if (infos) DialogueInfo(lg.t(R.string.e_info)) { infos = false }
}

@Composable
internal fun estEnFrance(ville: com.example.meteo.Ville): Boolean {
    val contexte = LocalContext.current
    return remember(ville.cle) {
        com.example.meteo.climate.France.contient(
            contexte.assets.open("france.txt").bufferedReader().readLines(), ville.lat, ville.lon)
    }
}

/** Remplace un bloc dont les données ne couvrent que la France. */
@Composable
internal fun FranceSeulement() {
    Text(LocalLangue.current.t(R.string.f_seulement), fontSize = 13.sp)
}

/** Les quatre évènements sur une seule ligne, avec les mêmes puces que les autres choix. */
@Composable
private fun Choix4(choix: Int, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(R.string.w_incendies, R.string.w_secheresse, R.string.w_pluies, R.string.g_froid).forEachIndexed { i, nom ->
            val titre = lg.t(nom)
            var taille by remember(titre) { mutableStateOf(12f) }
            Puce(choix == i, { choisir(i) }, {
                // la police se réduit si l'écran est étroit : le libellé n'est jamais coupé
                Text(titre, Modifier.fillMaxWidth(), fontSize = taille.sp, maxLines = 1, softWrap = false,
                    textAlign = TextAlign.Center,
                    onTextLayout = { if (it.hasVisualOverflow && taille > 7f) taille -= 0.5f })
            }, i + 4, Modifier.weight(titre.length + 3f))
        }
    }
}

@Composable
internal fun Puces(noms: List<Int>, choix: Int, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        noms.forEachIndexed { i, nom -> Puce(choix == i, { choisir(i) }, { Text(lg.t(nom)) }, i + noms.size) }
    }
}

@Composable
internal fun Histogramme(periodes: List<Pair<Int, Int>>, valeurs: List<Double>, choisi: Int, pasAnnees: Int = 10,
                         choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texte = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    val courant by rememberUpdatedState(choisi)
    val changer by rememberUpdatedState(choisir)
    fun nombre(v: Double) = String.format(lg.locale, if (v < 100 && v % 1.0 != 0.0) "%,.1f" else "%,.0f", v)
    val maximum = valeurs.maxOfOrNull { it }?.coerceAtLeast(4.0) ?: return
    // quatre graduations « rondes »
    val brut = maximum / 4
    val unite = 10.0.pow(floor(log10(brut)))
    val petit = maximum <= 5   // jusqu’à 5 : un trait par unité
    val pas = if (petit) 1.0 else listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * unite >= brut } * unite
    val intervalles = if (petit) ceil(maximum).toInt() else 4
    val haut = pas * intervalles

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
        for (k in 0..intervalles) {
            val y = base - (base - sommet) * k / intervalles
            drawLine(gris.copy(alpha = .2f), Offset(gauche, y), Offset(size.width, y))
            val t = texte.measure(nombre(pas * k), style)
            drawText(t, topLeft = Offset(0f, y - t.size.height / 2))
        }
        val annuel = periodes.all { it.first == it.second }
        valeurs.forEachIndexed { i, v ->
            val x = gauche + i * large
            val (debut, fin) = periodes[i]
            if (i == choisi) drawRect(gris.copy(alpha = .18f), Offset(x, sommet), Size(large, base - sommet))
            // axe lisible : une année sur dix, ou une période de 5 ans sur deux, quand les barres sont nombreuses
            val repere = if (annuel) debut % (if (periodes.size > 20) 10 else 5) == 0
                else periodes.size <= 8 || (periodes.size - 1 - i) % 2 == 0
            if (repere) drawLine(gris.copy(alpha = .2f), Offset(x + large / 2, sommet), Offset(x + large / 2, base))
            val h = ((base - sommet) * v / haut).toFloat()
            drawRect(Orange, Offset(x + large * .12f, base - h), Size(large * .76f, h))
            if (repere && (!annuel || debut % pasAnnees == 0)) listOfNotNull(debut, fin.takeIf { it != debut }).forEachIndexed { ligne, an ->
                val t = texte.measure("$an", style)
                drawText(t, topLeft = Offset((x + (large - t.size.width) / 2).coerceIn(0f, size.width - t.size.width),
                    base + 2.dp.toPx() + ligne * 11.dp.toPx()))
            }
        }
    }
}

private val TEINTES = listOf(
    Color(0xFFF6D39A), Color(0xFFE4A64A), Color(0xFF9FD0F0), Color(0xFF3C9BD6), Color(0xFF1F5A8A)
)
private val CLASSES = listOf("< 1 ha", "1 – 10 ha", "10 – 100 ha", "100 – 1000 ha", "≥ 1000 ha")
// mêmes classes, bornes converties
private val CLASSES_ACRES = listOf("< 2.5 ac", "2.5 – 25 ac", "25 – 250 ac", "250 – 2500 ac", "≥ 2500 ac")

/** Répartition des feux par surface brûlée ; la légende garde les parts trop fines pour être vues. */
@Composable
private fun Camembert(effectifs: List<Int>) {
    val libelles = if (LocalUnites.current.imperial) CLASSES_ACRES else CLASSES
    val lg = LocalLangue.current
    val somme = effectifs.sum()
    if (somme == 0) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(110.dp)) {
            var depart = -90f
            effectifs.forEachIndexed { i, n ->
                val angle = 360f * n / somme
                drawArc(TEINTES[i], depart, angle, useCenter = true)
                depart += angle
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            effectifs.forEachIndexed { i, n ->
                val part = 100.0 * n / somme
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(10.dp)) { drawRect(TEINTES[i]) }
                    Text(libelles[i], Modifier.weight(1f).padding(start = 4.dp), fontSize = 11.sp, maxLines = 1)
                    Text(String.format(lg.locale, "%,d", n), fontSize = 11.sp, maxLines = 1)
                    Text(
                        String.format(lg.locale, if (part in 0.0001..1.0) "%.1f %%" else "%.0f %%", part),
                        Modifier.width(44.dp), color = Bleu, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1
                    )
                }
            }
        }
    }
}
