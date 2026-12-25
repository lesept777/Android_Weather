package com.example.meteo.ui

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

/** Onglet Climat : affiche les statistiques déjà calculées par ClimatStore. */
@Composable
fun ClimatScreen(ville: Ville, reglages: Reglages) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val etat by ClimatStore.etat.collectAsState()
    var annuel by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(lg.t(R.string.climat_onglet_climat), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(ville.nom)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!annuel, { annuel = false }, { Text(lg.t(R.string.c_jours)) })
            FilterChip(annuel, { annuel = true }, { Text(lg.t(R.string.c_annee)) })
        }
        val b = etat.bilan.takeIf { etat.cle == ville.cle }
        if (b != null) Resultats(b, annuel, reglages)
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
    val debut = ClimateAnalysis.windowDates(b.fin.year, b.fin.monthValue, b.fin.dayOfMonth).first()

    Carte(lg.t(R.string.c_moyenne)) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(temp(v.normale), fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text("1991-2020", fontSize = 12.sp)
            }
            Column {
                Text(ecart(v.pente), fontSize = 24.sp, color = Ambre, fontWeight = FontWeight.Bold)
                Text(lg.t(R.string.c_decennie), fontSize = 12.sp)
            }
        }
        CourbeClimat(v, ::temp)
        Text("● " + lg.t(R.string.c_valeur), color = Cyan, fontSize = 12.sp)
        Text("━ " + lg.t(R.string.c_mobile), color = Ambre, fontSize = 12.sp)
        Text("┄ " + lg.t(R.string.c_normale), fontSize = 12.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Carte(lg.t(R.string.c_comparaison)) {
                Text("vs 1991-2020", fontSize = 12.sp)
                Text(ecart(v.actuelle - v.normale), fontSize = 22.sp, color = Ambre)
                Text(lg.t(R.string.c_dix), fontSize = 12.sp)
                Text(ecart(v.actuelle - v.dixAns), fontSize = 22.sp, color = Cyan)
            }
        }
        Column(Modifier.weight(1f)) {
            Carte(lg.t(R.string.c_incertitude)) {
                Text(if (v.marge.isFinite()) String.format(lg.locale, "± %.1f %s", v.marge * f, unite) else "—", fontSize = 22.sp)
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
    Carte(lg.t(R.string.c_tendance)) {
        Text(ecart(p.delta), fontSize = 28.sp)
        Text("${p.lastYear - 59}-${p.lastYear - 30} → ${p.lastYear - 29}-${p.lastYear}", fontSize = 12.sp)
        Text(lg.t(when (p.verdict) {
            ClimateAnalysis.Verdict.INSUFFISANTE -> R.string.climat_insuffisant
            ClimateAnalysis.Verdict.PEU_NETTE -> R.string.climat_peu_net
            ClimateAnalysis.Verdict.NETTE -> if (p.delta > 0) R.string.climat_hausse else R.string.climat_baisse
        }))
    }
    val y = v.annees.last()
    val avant = v.valeurs.getOrNull(v.annees.indexOf(y - 30)) ?: Double.NaN
    Carte(lg.t(R.string.climat_il_y_a_30_ans)) {
        Text(ecart(v.actuelle - avant), fontSize = 28.sp)
        Text("${y - 30} : ${temp(avant)}   ·   $y : ${temp(v.actuelle)}", fontSize = 13.sp)
        Text(lg.t(R.string.climat_anecdote), fontSize = 12.sp)
    }
    if (!annuel) Text(lg.t(R.string.climat_periode, debut.format(format), b.fin.format(format)), fontSize = 12.sp)
    Text(lg.t(R.string.climat_source), fontSize = 12.sp)
}

@Composable
private fun Carte(titre: String, contenu: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(titre, fontWeight = FontWeight.Bold)
            contenu()
        }
    }
}

@Composable
private fun CourbeClimat(v: Vue, temp: (Double) -> String) {
    val connues = (v.valeurs + v.normale).filter { it.isFinite() }
    if (connues.isEmpty()) return
    val bas = connues.minOf { it }
    val haut = connues.maxOf { it }
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Text(temp(haut), fontSize = 11.sp)
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        fun x(i: Int) = size.width * i / (v.annees.size - 1).coerceAtLeast(1)
        fun y(t: Double) = (size.height * (1 - (t - bas) / (haut - bas).coerceAtLeast(.1))).toFloat()
        fun courbe(l: List<Double>, c: Color, epais: Float) {
            for (i in 1 until l.size) if (l[i - 1].isFinite() && l[i].isFinite())
                drawLine(c, Offset(x(i - 1), y(l[i - 1])), Offset(x(i), y(l[i])), epais)
        }
        if (v.normale.isFinite()) drawLine(gris, Offset(0f, y(v.normale)), Offset(size.width, y(v.normale)),
            1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        courbe(v.valeurs, Cyan, 1.dp.toPx())
        courbe(v.mobile, Ambre, 3.dp.toPx())
        if (v.actuelle.isFinite()) drawCircle(Ambre, 5.dp.toPx(), Offset(size.width, y(v.actuelle)))
    }
    Row {
        Text(temp(bas) + "  " + v.annees.first(), Modifier.weight(1f), fontSize = 11.sp)
        Text("${v.annees.last()}", fontSize = 11.sp)
    }
}
