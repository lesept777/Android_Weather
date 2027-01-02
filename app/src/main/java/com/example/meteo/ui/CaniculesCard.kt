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
import com.example.meteo.climate.tranches
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import java.io.File
import com.example.meteo.climate.Stations
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt
import java.time.LocalDate
import com.example.meteo.climate.Jour
import com.example.meteo.climate.ClimatStore
import com.example.meteo.Ville
import androidx.compose.ui.platform.LocalContext
import com.example.meteo.climate.AnneeCanicule
import com.example.meteo.climate.Canicules
import com.example.meteo.data.Reglages
import kotlin.math.ceil

private val Orange = Color(0xFFE4A64A)
private val Bleu = Color(0xFF3C9BD6)
private val Jaune = Color(0xFFF2C12E)

/** Canicules locales : jours par an, ou moyennes par 5 et 10 ans. */
@Composable
fun CarteCanicules(defaut: List<AnneeCanicule>, r: Reglages, station: String?, ville: Ville) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    val prefs = remember { contexte.getSharedPreferences("canicules", 0) }
    var jour by remember { mutableStateOf(prefs.getInt("jour", 35)) }
    var nuit by remember { mutableStateOf(prefs.getInt("nuit", 20)) }
    var avecJour by remember { mutableStateOf(prefs.getBoolean("avecJour", true)) }
    var avecNuit by remember { mutableStateOf(prefs.getBoolean("avecNuit", true)) }
    val aucun = !avecJour && !avecNuit
    // 0 : seuil ignoré dans les fichiers nationaux
    val niveauJour = if (avecJour) jour else 0
    val niveauNuit = if (avecNuit) nuit else 0
    Carton(teinte = 1) {
        Column(Modifier.padding(12.dp)) {
            Text(lg.t(R.string.c_seuils), fontWeight = FontWeight.Bold)
            Text(lg.t(R.string.c_regle), fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(avecJour, { avecJour = it; prefs.edit().putBoolean("avecJour", it).apply() })
                Column(Modifier.weight(1f)) {
                    Seuil(R.string.c_seuil_jour, jour, 30, 40, r, Jaune) { jour = it; prefs.edit().putInt("jour", it).apply() }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(avecNuit, { avecNuit = it; prefs.edit().putBoolean("avecNuit", it).apply() })
                Column(Modifier.weight(1f)) {
                    Seuil(R.string.c_seuil_nuit, nuit, 15, 25, r, Bleu) { nuit = it; prefs.edit().putInt("nuit", it).apply() }
                }
            }
        }
    }
    val quotidien by produceState<Map<LocalDate, Jour>?>(null, ville.cle, station) {
        value = try {
            ClimatStore.quotidien(contexte, ville, station != null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val calcul by produceState<List<AnneeCanicule>?>(null, quotidien, niveauJour, niveauNuit) {
        val data = quotidien ?: return@produceState
        value = withContext(Dispatchers.Default) {
            Canicules.annuel(data, seuilJour = if (niveauJour > 0) niveauJour.toDouble() else -999.0,
                seuilNuit = if (niveauNuit > 0) niveauNuit.toDouble() else -999.0)
        }
    }
    val brut = calcul ?: if (niveauJour == 35 && niveauNuit == 20) defaut else null
    if (brut == null) {
        CircularProgressIndicator()
        return
    }
    val annees = if (!aucun) brut else brut.map {
        it.copy(jours = 0, episodes = 0, plusLongue = 0, tmaxRecord = null, cumul = 0.0,
            debutLongue = null, dateRecord = null)
    }
    if (annees.isEmpty()) {
        Text(lg.t(R.string.climat_insuffisant))
        return
    }
    var pas by rememberSaveable { mutableStateOf(5) }
    var total by rememberSaveable { mutableStateOf(false) }
    // colonne touchée ; oubliée quand on change de découpage
    var choisi by remember(pas) { mutableStateOf(-1) }
    val cumul = total && pas > 1
    // « PAYS|station » ; les anciens résultats sans pays sont français
    val pays = station?.let { if ('|' in it) it.substringBefore('|') else "FR" } ?: ""
    val nomPays = java.util.Locale("", pays).getDisplayCountry(lg.locale)
    val france by produceState<Map<Int, Double>?>(null, station, niveauJour, niveauNuit) {
        value = null
        value = if (station == null || aucun) null else withContext(Dispatchers.IO) {
            runCatching { Stations.national(File(contexte.filesDir, "climat"), pays, niveauJour, niveauNuit, "moy") }.getOrNull()
        }
    }
    val union by produceState<Map<Int, Double>?>(null, station, niveauJour, niveauNuit) {
        value = null
        value = if (station == null || aucun) null else withContext(Dispatchers.IO) {
            runCatching { Stations.national(File(contexte.filesDir, "climat"), pays, niveauJour, niveauNuit, "jours") }.getOrNull()
        }
    }
    val unSeuil by produceState<Map<Int, Double>?>(null, station, niveauJour, niveauNuit) {
        value = null
        value = if (station == null || aucun) null else withContext(Dispatchers.IO) {
            runCatching { Stations.national(File(contexte.filesDir, "climat"), pays, niveauJour, niveauNuit, "un") }.getOrNull()
        }
    }
    val periodes = tranches(annees, pas) { it.annee }
    val groupes = periodes.map { it.elements }
    val barres = groupes.mapIndexed { i, g ->
        periodes[i].debut to when {
            g.isEmpty() -> 0.0
            cumul -> g.sumOf { it.jours }.toDouble()
            else -> g.map { it.jours }.average()
        }
    }
    val nationales = groupes.map { g ->
        val v = g.mapNotNull { france?.get(it.annee) }
                if (v.isEmpty()) null else if (cumul) v.sum() else v.average()
    }

    Carton(teinte = 2) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lg.t(if (cumul) R.string.c_jours_total else R.string.c_jours_an), fontWeight = FontWeight.Bold)
            Text("${if (avecJour) r.tempTxt(jour.toDouble(), 0) else "—"} / ${if (avecNuit) r.tempTxt(nuit.toDouble(), 0) else "—"} · ${annees.first().annee}-${annees.last().annee}", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to R.string.c_annuel, 5 to R.string.c_5ans, 10 to R.string.c_10ans).forEach { (n, nom) ->
                    Puce(pas == n, { pas = n }, { Text(lg.t(nom)) }, n)
                }
            }
            var infos by rememberSaveable { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pas > 1) {
                    Puce(!total, { total = false }, { Text(lg.t(R.string.c_moyenne_an)) }, 2)
                    Puce(total, { total = true }, { Text(lg.t(R.string.c_total_periode)) }, 3)
                }
                Spacer(Modifier.weight(1f))
                IconButton({ infos = true }, Modifier.size(32.dp)) { Text("ⓘ", fontSize = 22.sp, color = Bleu) }
            }
            if (infos) DialogueInfo(lg.t(R.string.c_info_texte)) { infos = false }
            Barres(barres, periodes.map { it.fin }, nationales, pas, ville.nom, nomPays, cumul,
                choisi = if (aucun) -1 else choisi, choisir = { choisi = it })
            Incomplet(periodes)
            // en total par période, l'unité précise la durée de la période
            val jours = lg.t(R.string.p_jours) + if (cumul) " " + lg.t(R.string.te_par, pas) else ""
            if (!aucun) {
                Tendance(ville.nom, periodes, barres.map { it.second }, jours, Orange)
                Tendance(nomPays, periodes, nationales, jours, Bleu)
            }
            if (france != null) {
                Text("■ " + ville.nom, color = Orange, fontSize = 12.sp)
                Text("■ " + nomPays, color = Bleu, fontSize = 12.sp)
                val communes = annees.filter { france?.containsKey(it.annee) == true }
                if (communes.size >= 20) {
                    // hausse entre les 10 premières et les 10 dernières années, en jours par an
                    fun hausse(f: (AnneeCanicule) -> Double) =
                        communes.takeLast(10).map(f).average() - communes.take(10).map(f).average()
                    val local = hausse { it.jours.toDouble() }
                    val national = hausse { france?.get(it.annee) ?: 0.0 }
                    Text(String.format(lg.locale, "%s : %+.1f · %s : %+.1f", ville.nom, local, nomPays, national), fontSize = 13.sp)
                    Text(
                        lg.t(R.string.c_hausse_ref, communes.takeLast(10).first().annee, communes.last().annee,
                            communes.first().annee, communes.take(10).last().annee),
                        fontSize = 11.sp
                    )
                    Text(lg.t(when {
                        local - national > 1 -> R.string.c_plus
                        national - local > 1 -> R.string.c_moins
                        else -> R.string.c_proche
                    }), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Text(lg.t(R.string.c_methode_pond), fontSize = 11.sp)
            } else if (station != null && !aucun) Text(lg.t(R.string.c_france_absente), fontSize = 11.sp)
            Text(if (station != null) lg.t(if (pays == "FR") R.string.c_station else R.string.c_station_ghcn, station.substringAfter('|')) else lg.t(R.string.c_estimation), fontSize = 11.sp)
        }
    }
    Records("${annees.first().annee}-${annees.last().annee}", annees, r, aucun, ville.nom)
    val selection = periodes.getOrNull(choisi)
    if (selection != null) {
        Records(selection.libelle, selection.elements, r, aucun, ville.nom, 4)
    } else {
        Carton(teinte = 4) {
            Column(Modifier.padding(12.dp)) {
                Text(ville.nom + " · " + lg.t(R.string.c_records), fontWeight = FontWeight.Bold)
                Text(lg.t(R.string.c_toucher), fontSize = 14.sp)
            }
        }
    }
    Comparaison(ville.nom, annees, aucun)
    (union ?: if (aucun && station != null) emptyMap() else null)?.let { u ->
        val simple = !(avecJour && avecNuit)
        val legende = lg.t(if (simple) R.string.c_choisi else R.string.c_deux)
        val valeurs = groupes.mapIndexed { i, g ->
            val v = g.mapNotNull { u[it.annee] }
            periodes[i].debut to if (v.isEmpty()) 0.0 else if (cumul) v.sum() else v.average()
        }
        Carton(teinte = 6) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("$nomPays · " + lg.t(if (cumul) R.string.c_jours_total else R.string.c_jours_an), fontWeight = FontWeight.Bold)
                val auMoinsUn = groupes.map { g ->
                    val v = g.mapNotNull { unSeuil?.get(it.annee) }
                    if (simple || v.isEmpty()) null else if (cumul) v.sum() else v.average()
                }
                Text("■ " + legende, color = Orange, fontSize = 12.sp)
                if (unSeuil != null && !simple) Text("■ " + lg.t(R.string.c_un), color = Bleu, fontSize = 12.sp)
                Barres(valeurs, periodes.map { it.fin }, auMoinsUn, pas,
                    legende, lg.t(R.string.c_un), cumul, Orange,
                    choisi = if (aucun) -1 else choisi, choisir = { choisi = it })
                val jours = lg.t(R.string.p_jours) + if (cumul) " " + lg.t(R.string.te_par, pas) else ""
                if (!aucun) {
                    Tendance(legende, periodes, valeurs.map { it.second }, jours, Orange)
                    Tendance(lg.t(R.string.c_un), periodes, auMoinsUn, jours, Bleu)
                }
                Text(lg.t(R.string.c_methode), fontSize = 11.sp)
            }
        }
    }
    // bloc équivalent pour le pays, sur les mêmes années
    val bloc by produceState<List<AnneeCanicule>?>(null, station, niveauJour, niveauNuit) {
        value = null
        value = if (station == null) null else withContext(Dispatchers.IO) {
            runCatching {
                // sans aucun seuil : mêmes années, chiffres masqués
                Stations.blocNational(File(contexte.filesDir, "climat"), pays,
                    if (aucun) 35 else niveauJour, if (aucun) 20 else niveauNuit)
            }.getOrNull()
        }
    }
    bloc?.let { liste ->
        val dePays = liste.filter { p -> annees.any { it.annee == p.annee } }
        if (dePays.isNotEmpty()) {
            Records("${dePays.first().annee}-${dePays.last().annee}", dePays, r, aucun, nomPays, 7)
            periodes.getOrNull(choisi)?.let { p ->
                val choix = dePays.filter { it.annee in p.debut..p.fin }
                Records(p.libelle, choix, r, aucun, nomPays, 8)
            }
            Comparaison(nomPays, dePays, aucun)
        }
    }

}

/** Deux décennies au choix, en jours de canicule par an. */
@Composable
private fun Comparaison(lieu: String, annees: List<AnneeCanicule>, vide: Boolean) {
    // nombre de décennies civiles glissantes possibles
    val nombre = if (annees.isEmpty()) 0 else annees.last().annee - annees.first().annee - 8
    if (nombre < 1) return
    val lg = LocalLangue.current
    var a by rememberSaveable { mutableStateOf(0) }
    var b by rememberSaveable { mutableStateOf(nombre - 1) }
    Carton(teinte = 5) {
        Column(Modifier.padding(12.dp)) {
            Text(lieu + " · " + lg.t(R.string.c_comparer), fontWeight = FontWeight.Bold)
            Choix(annees, a.coerceIn(0, nombre - 1), vide) { a = it }
            Choix(annees, b.coerceIn(0, nombre - 1), vide) { b = it }
        }
    }
}

/** Jours, épisodes et records des années données. */
@Composable
private fun Records(periode: String, annees: List<AnneeCanicule>, r: Reglages, vide: Boolean, lieu: String, teinte: Int = 3) {
    val lg = LocalLangue.current
    val record = annees.maxByOrNull { it.jours } ?: return
    Carton(teinte = teinte) {
        Column(Modifier.padding(12.dp)) {
            Text(lieu + " · " + lg.t(R.string.c_records) + " · " + periode, fontWeight = FontWeight.Bold)
            if (vide) {
                listOf(R.string.c_total, R.string.c_plus_longue, R.string.c_annee_record, R.string.c_tmax)
                    .forEach { Chiffre(lg.t(it), "—", Orange) }
            } else if (record.jours == 0) Text(lg.t(R.string.c_aucune))
            else {
                Chiffre(lg.t(R.string.c_total), "${annees.sumOf { it.jours }}", Orange,
                    "${annees.sumOf { it.episodes }}")
                val jourMois = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
                val longue = annees.maxByOrNull { it.plusLongue }!!
                Chiffre(lg.t(R.string.c_plus_longue), "${longue.plusLongue}", Bleu)
                longue.debutLongue?.let { debut ->
                    val fin = debut.plusDays(longue.plusLongue - 1L)
                    Text(
                        if (fin == debut) debut.format(jourMois)
                        else "${debut.format(jourMois)} – ${fin.format(jourMois)}",
                        fontSize = 12.sp
                    )
                }
                Chiffre(lg.t(R.string.c_annee_record), "${record.annee} (${record.jours})", Orange)
                annees.filter { it.tmaxRecord != null }.maxByOrNull { it.tmaxRecord!! }?.let { a ->
                    Chiffre(lg.t(R.string.c_tmax), r.tempTxt(a.tmaxRecord!!), Bleu)
                    a.dateRecord?.let { Text(it.format(jourMois), fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun Seuil(nom: Int, valeur: Int, min: Int, max: Int, r: Reglages, couleur: Color, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    Curseur({ "${lg.t(nom)} : ${r.tempTxt(it.toDouble(), 0)}" }, valeur, min, max, couleur, choisir)
}

/** Curseur fin : ligne et petit bouton, avec son libellé au-dessus. */
@Composable
internal fun Curseur(texte: (Int) -> String, valeur: Int, min: Int, max: Int, couleur: Color, choisir: (Int) -> Unit) {
    var position by remember { mutableStateOf(valeur.toFloat()) }
    val valider by rememberUpdatedState(choisir)
    val rail = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .3f)
    Text(texte(position.roundToInt()), fontSize = 13.sp)
    Canvas(
        Modifier.fillMaxWidth().height(28.dp)
            .pointerInput(min, max) {
                detectTapGestures { p ->
                    position = (min + (max - min) * p.x / size.width).coerceIn(min.toFloat(), max.toFloat())
                    valider(position.roundToInt())
                }
            }
            .pointerInput(min, max) {
                detectHorizontalDragGestures(onDragEnd = { valider(position.roundToInt()) }) { change, _ ->
                    position = (min + (max - min) * change.position.x / size.width)
                        .coerceIn(min.toFloat(), max.toFloat())
                }
            }
    ) {
        val rayon = 7.dp.toPx()
        val milieu = size.height / 2
        val x = rayon + (size.width - 2 * rayon) * (position.roundToInt() - min) / (max - min)
        drawLine(rail, Offset(rayon, milieu), Offset(size.width - rayon, milieu), 3.dp.toPx())
        drawLine(couleur, Offset(rayon, milieu), Offset(x, milieu), 3.dp.toPx())
        drawCircle(couleur, rayon, Offset(x, milieu))
    }
}

@Composable
private fun Chiffre(libelle: String, valeur: String, couleur: Color, seconde: String? = null) {
    Row(Modifier.fillMaxWidth()) {
        Text(libelle, Modifier.weight(1f), fontSize = 14.sp)
        Text(valeur, color = couleur, fontWeight = FontWeight.Bold)
        if (seconde != null) {
            Text(" / ")
            Text(seconde, color = Bleu, fontWeight = FontWeight.Bold)
        }
    }
}

/** Une décennie glissante, déplaçable d'un an à l'autre, et sa moyenne. */
@Composable
private fun Choix(annees: List<AnneeCanicule>, i: Int, vide: Boolean, changer: (Int) -> Unit) {
    val lg = LocalLangue.current
    val debut = annees.first().annee + i
    val g = annees.filter { it.annee in debut..debut + 9 }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton({ changer(i - 1) }, enabled = i > 0) { Text("◀") }
        Text("$debut-${debut + 9}" + if (g.size < 10) " (${g.size}/10)" else "", fontSize = 14.sp)
        TextButton({ changer(i + 1) }, enabled = i < annees.last().annee - annees.first().annee - 9) { Text("▶") }
        Spacer(Modifier.weight(1f))
        Text(if (vide || g.isEmpty()) "—" else String.format(lg.locale, "%.1f", g.map { it.jours }.average()), color = Orange, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Barres(
    barres: List<Pair<Int, Double>>, fins: List<Int>, france: List<Double?>, pas: Int, nom: String, nomPays: String, cumul: Boolean,
    couleur: Color = Orange,
    choisi: Int, choisir: (Int) -> Unit,
) {
    val lg = LocalLangue.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val mesure = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    // graduations rondes (5, 10, 20, puis 50, 100…) selon la valeur maximale : 5 intervalles au plus
    val maximum = maxOf(barres.maxOf { it.second }, france.maxOfOrNull { it ?: 0.0 } ?: 0.0)
    val graduation = listOf(1, 5, 10, 20, 50, 100, 200, 500).firstOrNull { maximum <= it * 5 } ?: 1000
    val haut = (ceil(maximum / graduation).toInt() * graduation).coerceAtLeast(graduation)
    // le détecteur de toucher doit lire la sélection à jour
    val courant by rememberUpdatedState(choisi)
    val changer by rememberUpdatedState(choisir)
    if (choisi in barres.indices) {
        val (an, v) = barres[choisi]
        val periode = if (pas == 1) "$an" else "$an-${fins[choisi]}"
        val format = if (pas == 1 || cumul) "%.0f" else "%.1f"
        Text("$periode · $nom : ${String.format(lg.locale, format, v)}", color = couleur,
            fontSize = 14.sp, fontWeight = FontWeight.Bold)
        france.getOrNull(choisi)?.let {
            Text("$periode · $nomPays : ${String.format(lg.locale, if (cumul) "%.0f" else "%.1f", it)}", color = Bleu,
                fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(182.dp).pointerInput(barres) {
        detectTapGestures { p ->
            val gauche = 22.dp.toPx()
            val i = ((p.x - gauche) / ((size.width - gauche) / barres.size)).toInt()
                .coerceIn(0, barres.size - 1)
            changer(if (courant == i) -1 else i)
        }
    }) {
        val gauche = 22.dp.toPx()
        val sommet = 14.dp.toPx()
        val base = size.height - (if (pas > 1) 26 else 14).dp.toPx()
        fun y(v: Double) = (base - (base - sommet) * v / haut).toFloat()
        for (v in 0..haut step graduation) {
            drawLine(gris.copy(alpha = .2f), Offset(gauche, y(v.toDouble())), Offset(size.width, y(v.toDouble())))
            val t = mesure.measure("$v", style)
            drawText(t, topLeft = Offset(0f, y(v.toDouble()) - t.size.height / 2))
        }
        val large = (size.width - gauche) / barres.size
        barres.forEachIndexed { i, (an, v) ->
            val x = gauche + i * large
            // colonne touchée mise en évidence
            if (i == choisi) drawRect(gris.copy(alpha = .18f), Offset(x, sommet), Size(large, base - sommet))
            val pays = france.getOrNull(i)
            val epaisseur = if (pays == null) .7f else .38f
            drawRect(couleur, Offset(x + large * .1f, y(v)), Size(large * epaisseur, base - y(v)))
            if (pays != null) drawRect(Bleu, Offset(x + large * .52f, y(pays)), Size(large * .38f, base - y(pays)))
            if (pas > 1 && v > 0 && pays == null) {
                val t = mesure.measure(String.format(lg.locale, if (cumul) "%.0f" else "%.1f", v), style)
                drawText(t, topLeft = Offset(x + (large - t.size.width) / 2, y(v) - t.size.height))
            }
            // beaucoup de périodes : une date sur deux, pour qu'elles restent lisibles
            val dater = pas == 1 || barres.size <= 10 || (barres.size - 1 - i) % 2 == 0
            if (if (pas == 1) an % 10 == 0 else dater) {
                val t = mesure.measure("$an", style)
                drawText(t, topLeft = Offset((x + (large - t.size.width) / 2).coerceIn(0f, size.width - t.size.width), base + 2.dp.toPx()))
            }
            if (pas > 1 && dater) {
                val f = mesure.measure("${fins[i]}", style)
                drawText(f, topLeft = Offset((x + (large - f.size.width) / 2).coerceIn(0f, size.width - f.size.width),
                    base + 13.dp.toPx()))
            }
        }
    }
}
