package com.example.meteo.ui

import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import androidx.compose.foundation.horizontalScroll
import kotlin.math.roundToInt
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.FilterChip
import com.example.meteo.climate.*
import kotlinx.coroutines.launch
import com.example.meteo.Ville
import com.example.meteo.data.Reglages
import com.example.meteo.data.UniteTemp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Ambre = Color(0xFFE4A64A)
private val Cyan = Color(0xFF3C9BD6)

/** Onglet 2050 : les projections de la ville. */
@Composable
fun ProjectionsScreen(ville: Ville, reglages: Reglages, fuseau: String) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(ville.nom, maxLines = 1, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            SousTitre(fuseau)
        }
        // laisse voir le fond
        androidx.compose.foundation.layout.Spacer(Modifier.height(36.dp))
        VueProjections(ville, reglages)
    }
}

/** Onglet Climat : affiche les statistiques déjà calculées par ClimatStore. */
@Composable
fun ClimatScreen(ville: Ville, reglages: Reglages, fuseau: String) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val etat by ClimatStore.etat.collectAsState()
    var vue by rememberSaveable { mutableStateOf(0) }
    var periode by rememberSaveable { mutableStateOf(0) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(ville.nom, maxLines = 1, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            SousTitre(fuseau)
        }
        // laisse voir le fond
        androidx.compose.foundation.layout.Spacer(Modifier.height(36.dp))
        if (vue > 2) vue = 0
        Onglets(vue) { vue = it }
        if (vue == 0) Puces(listOf(R.string.c_jours, R.string.c_annee, R.string.a_onglet), periode) { periode = it }
        val b = etat.bilan.takeIf { etat.cle == ville.cle }
        if (vue == 2) Evenements(ville)
        else if (vue == 0 && periode == 2) VueEcarts(ville)
        else if (b != null && vue == 1) CarteCanicules(b.canicules, reglages, b.station, ville)
        else if (b != null) Resultats(b, periode == 1, reglages)
        else if (etat.erreur) {
            Text(lg.t(R.string.climat_erreur))
            Button(onClick = { portee.launch { ClimatStore.charger(contexte, ville) } }) {
                Text(lg.t(R.string.climat_reessayer))
            }
        } else {
            CircularProgressIndicator()
            Text(lg.t(R.string.climat_chargement) + (etat.chargement?.let { " ($it)" } ?: ""))
        }
    }
}

@Composable
private fun Resultats(b: Bilan, annuel: Boolean, r: Reglages) {
    val lg = LocalLangue.current
    val v = if (annuel) b.annee else b.jours
    val f = if (r.uTemp == UniteTemp.F) 1.8 else 1.0
    val unite = if (r.uTemp == UniteTemp.F) "°F" else "°C"
    fun ecart(c: Double) = if (c.isFinite()) String.format(lg.locale, "%+.1f %s", c * f, unite) else "—"
    fun temp(c: Double) = if (c.isFinite()) r.tempTxt(c) else "—"
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", lg.locale)
    val debut = ClimateAnalysis.windowDates(b.fin.year, b.fin.monthValue, b.fin.dayOfMonth).last()

    var infos by remember { mutableStateOf(false) }
    if (infos) DialogueInfo(lg.t(R.string.t_info)) { infos = false }
    val nette = abs(v.pente) > v.marge    // faux aussi si indisponible
    Carte(lg.t(R.string.c_moyenne), info = { infos = true }, teinte = 1) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(temp(v.normale), fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text("1991-2020", fontSize = 12.sp)
            }
            if (nette) Column {
                Text(ecart(v.pente), fontSize = 24.sp, color = Ambre, fontWeight = FontWeight.Bold)
                Text(lg.t(R.string.c_decennie), fontSize = 12.sp)
            }
        }
        CourbeClimat(v, r.uTemp == UniteTemp.F)
        Text("● " + lg.t(R.string.c_valeur), color = Cyan, fontSize = 12.sp)
        Text("━ " + lg.t(R.string.c_mobile), color = Ambre, fontSize = 12.sp)
        Text("┄ " + lg.t(R.string.c_normale) + " : " + temp(v.normale), fontSize = 12.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Carte(lg.t(R.string.c_comparaison) + " " + v.annees.last(), teinte = 3) {
                Text("vs 1991-2020", fontSize = 12.sp)
                Text(ecart(v.actuelle - v.normale), fontSize = 22.sp, color = Ambre)
                Text("vs ${v.annees.last() - 10}-${v.annees.last() - 1}", fontSize = 12.sp)
                Text(ecart(v.actuelle - v.dixAns), fontSize = 22.sp, color = Cyan)
            }
        }
        if (nette) Column(Modifier.weight(1f)) {
            Carte(lg.t(R.string.c_incertitude), teinte = 3) {
                Text(if (v.marge.isFinite()) String.format(lg.locale, "± %.2f %s", v.marge * f, unite) else "—", fontSize = 22.sp)
                Text(lg.t(R.string.c_confiance), fontSize = 12.sp)
                Canvas(Modifier.fillMaxWidth().height(36.dp)) {
                    val p = Path().apply {
                        moveTo(0f, size.height)
                        cubicTo(size.width * .3f, size.height, size.width * .35f, 0f, size.width / 2, 0f)
                        cubicTo(size.width * .65f, 0f, size.width * .7f, size.height, size.width, size.height)
                    }
                    drawPath(p, Cyan.copy(alpha = .5f))
                }
            }
        }
    }
    val p = v.periodes
    if (p.verdict == ClimateAnalysis.Verdict.NETTE) Carte(lg.t(R.string.c_tendance), teinte = 4) {
        Text(ecart(p.delta), fontSize = 28.sp, color = Ambre, fontWeight = FontWeight.Bold)
        Text(lg.t(R.string.c_moyennes) + " ${p.lastYear - 59}-${p.lastYear - 30} vs ${p.lastYear - 29}-${p.lastYear}", fontSize = 13.sp)
        if (p.verdict != ClimateAnalysis.Verdict.INSUFFISANTE) Text("${temp(p.oldMean)}  →  ${temp(p.newMean)}", fontSize = 15.sp, color = Cyan, fontWeight = FontWeight.Bold)
        Text(lg.t(when (p.verdict) {
            ClimateAnalysis.Verdict.INSUFFISANTE -> R.string.climat_insuffisant
            ClimateAnalysis.Verdict.PEU_NETTE -> R.string.climat_peu_net
            ClimateAnalysis.Verdict.NETTE -> if (p.delta > 0) R.string.climat_hausse else R.string.climat_baisse
        }))
    }
    val y = v.annees.last()
    val avant = v.valeurs.getOrNull(v.annees.indexOf(y - 30)) ?: Double.NaN
    Carte(lg.t(R.string.climat_il_y_a_30_ans), teinte = 5) {
        Text(ecart(v.actuelle - avant), fontSize = 28.sp, color = Ambre, fontWeight = FontWeight.Bold)
        Text("${y - 30} : ${temp(avant)}   ·   $y : ${temp(v.actuelle)}", fontSize = 15.sp, color = Cyan, fontWeight = FontWeight.Bold)
        Text(lg.t(R.string.climat_anecdote), fontSize = 12.sp)
    }
    if (!annuel) Text(lg.t(R.string.climat_periode, debut.format(format), b.fin.format(format)), fontSize = 12.sp)
    Text(lg.t(R.string.climat_source), fontSize = 12.sp)
}

@Composable
private fun Carte(titre: String, info: (() -> Unit)? = null, teinte: Int = 1, contenu: @Composable () -> Unit) {
    Carton(teinte = teinte) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(titre, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                if (info != null) androidx.compose.material3.IconButton(
                    info, Modifier.width(32.dp).height(32.dp)
                ) { Text("ⓘ", fontSize = 22.sp, color = Cyan) }
            }
            contenu()
        }
    }
}

@Composable
private fun CourbeClimat(v: Vue, fahrenheit: Boolean) {
    fun conv(c: Double) = if (fahrenheit) c * 1.8 + 32 else c
    val valeurs = v.valeurs.map(::conv)
    val normale = conv(v.normale)
    val connues = (valeurs + normale).filter { it.isFinite() }
    if (connues.isEmpty()) return
    val min = connues.minOf { it }
    val max = connues.maxOf { it }
    // pas « rond » donnant environ quatre graduations
    val pas = listOf(.5, 1.0, 2.0, 5.0, 10.0).firstOrNull { (max - min) / it <= 4 } ?: 20.0
    val bas = floor(min / pas) * pas
    val haut = maxOf(ceil(max / pas) * pas, bas + pas)
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val mesure = rememberTextMeasurer()
    val style = TextStyle(fontSize = 10.sp, color = gris)
    val langue = LocalLangue.current

    var choisi by remember(v) { mutableStateOf(-1) }
    val unite = if (fahrenheit) "°F" else "°C"
    fun texte(c: Double) = if (c.isFinite()) String.format(langue.locale, "%.1f %s", conv(c), unite) else "—"
    if (choisi in v.annees.indices) {
        Text(buildAnnotatedString {
            append("${v.annees[choisi]}   ")
            withStyle(SpanStyle(color = Cyan)) { append("● " + texte(v.valeurs[choisi])) }
            append("   ")
            withStyle(SpanStyle(color = Ambre)) { append("━ " + texte(v.mobile[choisi])) }
        }, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    } else Text(unite, fontSize = 14.sp)
    Canvas(Modifier.fillMaxWidth().height(150.dp).pointerInput(v) {
        detectTapGestures { point ->
            val gauche = 24.dp.toPx()
            val largeur = size.width - gauche - 6.dp.toPx()
            val i = ((point.x - gauche) / largeur * (v.annees.size - 1)).roundToInt()
                .coerceIn(0, v.annees.size - 1)
            choisi = if (choisi == i) -1 else i
        }
    }) {
        val gauche = 24.dp.toPx()
        val marge = 6.dp.toPx()
        val base = size.height - 16.dp.toPx()
        fun x(i: Int) = gauche + (size.width - gauche - marge) * i / (v.annees.size - 1).coerceAtLeast(1)
        fun y(t: Double) = (marge + (base - marge) * (haut - t) / (haut - bas)).toFloat()

        var t = bas
        while (t <= haut + pas / 10) {
            drawLine(gris.copy(alpha = .2f), Offset(gauche, y(t)), Offset(size.width, y(t)))
            val txt = mesure.measure(String.format(langue.locale, if (pas < 1) "%.1f" else "%.0f", t), style)
            drawText(txt, topLeft = Offset(0f, y(t) - txt.size.height / 2))
            t += pas
        }
        v.annees.forEachIndexed { i, an ->
            if (an % 10 == 0) drawLine(gris.copy(alpha = .2f), Offset(x(i), marge), Offset(x(i), base))
            if (an % 20 == 0) {
                val txt = mesure.measure(an.toString(), style)
                val gaucheTxt = (x(i) - txt.size.width / 2).coerceAtMost(size.width - txt.size.width)
                drawText(txt, topLeft = Offset(gaucheTxt, base + 2.dp.toPx()))
            }
        }
        fun courbe(l: List<Double>, c: Color, epais: Float) {
            for (i in 1 until l.size) if (l[i - 1].isFinite() && l[i].isFinite())
                drawLine(c, Offset(x(i - 1), y(l[i - 1])), Offset(x(i), y(l[i])), epais)
        }
        if (normale.isFinite()) drawLine(gris, Offset(gauche, y(normale)), Offset(x(v.annees.size - 1), y(normale)),
            1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        courbe(valeurs, Cyan, 1.dp.toPx())
        courbe(v.mobile.map(::conv), Ambre, 3.dp.toPx())
        val derniere = conv(v.actuelle)
        val mobile = v.mobile.map(::conv)
        // première année où la moyenne 10 ans dépasse la moyenne 1991-2020
        val premier = mobile.indexOfFirst { normale.isFinite() && it.isFinite() && it > normale }
        if (premier >= 0) {
            drawLine(Ambre, Offset(x(premier), y(mobile[premier])), Offset(x(premier), 0f), 1.dp.toPx())
            drawCircle(Ambre, 3.dp.toPx(), Offset(x(premier), y(mobile[premier])))
            val txt = mesure.measure(v.annees[premier].toString(), style.copy(color = Ambre, fontWeight = FontWeight.Bold))
            drawText(txt, topLeft = Offset((x(premier) - txt.size.width - 3.dp.toPx()).coerceAtLeast(gauche),
                0f))
        }
        val fin = mobile.indexOfLast { it.isFinite() }
        if (fin >= 0) {
            val txt = mesure.measure(String.format(langue.locale, "%.1f %s", mobile[fin], if (fahrenheit) "°F" else "°C"),
                style.copy(color = Ambre, fontWeight = FontWeight.Bold))
            drawText(txt, topLeft = Offset(x(fin) - txt.size.width,
                (y(mobile[fin]) - txt.size.height - 6.dp.toPx()).coerceAtLeast(0f)))
        }
        if (choisi in v.annees.indices) {
            drawLine(gris, Offset(x(choisi), marge), Offset(x(choisi), base), 1.dp.toPx())
            if (valeurs[choisi].isFinite()) drawCircle(Cyan, 5.dp.toPx(), Offset(x(choisi), y(valeurs[choisi])))
            if (mobile[choisi].isFinite()) drawCircle(Ambre, 5.dp.toPx(), Offset(x(choisi), y(mobile[choisi])))
        }
        if (derniere.isFinite()) drawCircle(Ambre, 4.dp.toPx(), Offset(x(v.annees.size - 1), y(derniere)))
    }
}

/** Onglets dont la largeur suit la longueur du titre ; le texte n'est jamais tronqué. */
@Composable
private fun Onglets(choix: Int, choisir: (Int) -> Unit) {
    val lg = LocalLangue.current
    Row(Modifier.fillMaxWidth()) {
        listOf(R.string.c_temperatures, R.string.c_canicules, R.string.e_evenements).forEachIndexed { i, nom ->
            val titre = lg.t(nom)
            var taille by remember(titre) { mutableStateOf(13f) }
            Column(Modifier.weight(titre.length + 3f).clickable { choisir(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                // réduit la police si l'écran est étroit ou le texte agrandi
                Text(titre, Modifier.padding(vertical = 12.dp), fontSize = taille.sp, maxLines = 1, softWrap = false,
                    fontWeight = FontWeight.Bold,
                    color = if (choix == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    onTextLayout = { if (it.hasVisualOverflow && taille > 8f) taille -= 0.5f })
                Box(Modifier.fillMaxWidth().height(3.dp)
                    .background(if (choix == i) MaterialTheme.colorScheme.primary else Color.Transparent))
            }
        }
    }
}
