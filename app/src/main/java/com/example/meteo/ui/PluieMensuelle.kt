package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.climate.Eau
import java.time.LocalDate
import java.time.Month
import kotlin.math.ceil

private val Jaune = Color(0xFFF2C12E)
private val BleuNormale = Color(0xFF3C9BD6)

/** Pluie de chaque mois d'une année (barres) face à la normale 1991-2010 (courbe). */
@Composable
fun PluieMensuelle(pluie: Map<LocalDate, Double>, selection: List<Int>?) {
    val lg = LocalLangue.current
    val mensuel = remember(pluie) { Eau.mensuel(pluie) }
    val normale = remember(mensuel) { Eau.normale(mensuel) }
    val annees = mensuel.keys.filter { a -> mensuel.getValue(a).any { it != null } }
    if (annees.isEmpty()) return
    // sans barre touchée : la dernière année disponible
    val choix = selection ?: listOf(annees.last())
    val periode = if (choix.size == 1) "${choix.first()}" else "${choix.first()}-${choix.last()}"
    val valeurs = (0..11).map { m ->
        val v = choix.mapNotNull { mensuel[it]?.get(m) }
        if (v.isEmpty()) null else v.average()
    }
    var choisi by remember(periode) { mutableStateOf(-1) }
    val un = LocalUnites.current
    fun nombre(v: Double?) = if (v == null) "—" else String.format(lg.locale, if (un.imperial) "%.1f in" else "%.0f mm", un.pluie(v))
    fun ecart(v: Double, n: Double) = if (n > 0) String.format(lg.locale, "%+.0f %%", 100 * (v - n) / n) else "—"
    val maximum = (valeurs + normale).filterNotNull().maxOrNull() ?: return
    val petit = un.pluie(maximum) <= 5
    val intervalles = if (petit) ceil(un.pluie(maximum)).toInt().coerceAtLeast(1) else 4
    val pas = if (petit) 1.0 else if (un.imperial) ceil(un.pluie(maximum) / 4).coerceAtLeast(1.0) else ceil(maximum / 4 / 10).coerceAtLeast(1.0) * 10

    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texte = rememberTextMeasurer()
    val style = TextStyle(fontSize = 9.sp, color = gris)
    Carton(teinte = 5) {
        Column(Modifier.padding(12.dp)) {
            Text(lg.t(R.string.w_mensuel), fontWeight = FontWeight.Bold)
            Text("■ $periode", color = Jaune, fontSize = 12.sp)
            Text("● " + lg.t(R.string.w_normale), color = BleuNormale, fontSize = 12.sp)
            if (choisi >= 0) {
                val v = valeurs[choisi]
                val n = normale[choisi]
                val nom = Month.of(choisi + 1).getDisplayName(java.time.format.TextStyle.FULL, lg.locale)
                Text(
                    "$nom : ${nombre(v)} / ${nombre(n)}" + if (v != null && n != null) "  (${ecart(v, n)})" else "",
                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
            Canvas(Modifier.fillMaxWidth().height(180.dp).pointerInput(periode) {
                detectTapGestures { p ->
                    val gauche = 28.dp.toPx()
                    val i = ((p.x - gauche) / ((size.width - gauche) / 12)).toInt().coerceIn(0, 11)
                    choisi = if (choisi == i) -1 else i
                }
            }) {
                val gauche = 28.dp.toPx()
                val sommet = 6.dp.toPx()
                val base = size.height - 14.dp.toPx()
                val large = (size.width - gauche) / 12
                fun y(v: Double) = (base - (base - sommet) * v / (pas * intervalles)).toFloat()
                for (k in 0..intervalles) {
                    drawLine(gris.copy(alpha = .2f), Offset(gauche, y(pas * k)), Offset(size.width, y(pas * k)))
                    val t = texte.measure("${(pas * k).toInt()}", style)
                    drawText(t, topLeft = Offset(0f, y(pas * k) - t.size.height / 2))
                }
                for (m in 0..11) {
                    val x = gauche + m * large
                    if (m == choisi) drawRect(gris.copy(alpha = .18f), Offset(x, sommet), Size(large, base - sommet))
                    valeurs[m]?.let { drawRect(Jaune, Offset(x + large * .15f, y(un.pluie(it))), Size(large * .7f, base - y(un.pluie(it)))) }
                    val t = texte.measure(Month.of(m + 1).getDisplayName(java.time.format.TextStyle.NARROW, lg.locale), style)
                    drawText(t, topLeft = Offset(x + (large - t.size.width) / 2, base + 2.dp.toPx()))
                }
                for (m in 0..11) {
                    val n = normale[m] ?: continue
                    val point = Offset(gauche + (m + .5f) * large, y(un.pluie(n)))
                    drawCircle(BleuNormale, 3.dp.toPx(), point)
                    normale.getOrNull(m + 1)?.let {
                        drawLine(BleuNormale, point, Offset(point.x + large, y(un.pluie(it))), 2.dp.toPx())
                    }
                }
            }
            // total comparé sur les seuls mois disponibles
            val communs = (0..11).filter { valeurs[it] != null && normale[it] != null }
            if (communs.isNotEmpty()) {
                val total = communs.sumOf { valeurs[it]!! }
                val attendu = communs.sumOf { normale[it]!! }
                Text(
                    lg.t(R.string.w_ecart, communs.size) + " : ${nombre(total)} / ${nombre(attendu)}  (${ecart(total, attendu)})",
                    fontSize = 13.sp
                )
            } else Text(lg.t(R.string.w_sans_normale), fontSize = 12.sp)
        }
    }
}
