@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meteo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.data.DayPoint
import com.example.meteo.data.Langue
import com.example.meteo.data.Reglages
import com.example.meteo.data.periodeNeige
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.ceil
import kotlin.math.floor

internal val CouleurMax = Color(0xFFEF5350)    // rouge
internal val CouleurMin = Color(0xFF42A5F5)    // bleu
internal val CouleurPluie = Color(0xFF5C6BC0)  // indigo
internal val CouleurNeige = Color(0xFF4DD0E1)  // cyan

/** Étiquettes courtes de l'axe horizontal : « Auj. », puis lun., mar., … */
private fun etiquettesJours(previsions: List<DayPoint>, lg: Langue): List<String> =
    previsions.mapIndexed { i, p ->
        if (i == 0) lg.t("Auj.", "Today")
        else LocalDate.parse(p.dateIso).dayOfWeek.getDisplayName(TextStyle.SHORT, lg.locale)
    }

/** Nom complet du jour pour le texte affiché au toucher, ex. « Lundi 21 ». */
private fun nomJourLong(p: DayPoint, lg: Langue): String {
    val d = LocalDate.parse(p.dateIso)
    val nom = d.dayOfWeek.getDisplayName(TextStyle.FULL, lg.locale).replaceFirstChar { it.uppercase() }
    return "$nom ${d.dayOfMonth}"
}

/** Graphique 1 : courbes des températures min et max (toucher pour les valeurs exactes). */
@Composable
fun GraphiqueTemperatures(previsions: List<DayPoint>, r: Reglages) {
    val lg = LocalLangue.current
    val mins = previsions.map { r.temperature(it.tMin) }
    val maxs = previsions.map { r.temperature(it.tMax) }
    val bas = floor(mins.min()) - 1
    var haut = ceil(maxs.max()) + 1
    if ((haut - bas).toInt() % 2 != 0) haut += 1   // milieu de l'axe = nombre entier

    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                lg.t("Températures sur 7 jours", "7-day temperatures"),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Legende(listOf("Max" to CouleurMax, "Min" to CouleurMin))
            Graphique(
                labelsX = etiquettesJours(previsions, lg),
                courbes = listOf(Serie(maxs, CouleurMax), Serie(mins, CouleurMin)),
                yMin = bas,
                yMax = haut,
                formatY = { "%.0f°".format(it) },
                texteSelection = { i ->
                    "${nomJourLong(previsions[i], lg)} : max ${r.tempTxt(previsions[i].tMax)} · " +
                        "min ${r.tempTxt(previsions[i].tMin)}"
                }
            )
        }
    }
}

/** Graphique 2 : courbe de pluie ; bâtons de neige entre le 1er novembre et le 30 avril. */
@Composable
fun GraphiquePrecipitations(previsions: List<DayPoint>) {
    val lg = LocalLangue.current
    val neige = periodeNeige()

    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (neige) lg.t("Pluie et neige sur 7 jours", "7-day rain and snow")
                else lg.t("Pluie sur 7 jours", "7-day rain"),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Legende(
                buildList {
                    add(lg.t("Probabilité de pluie", "Rain probability") to CouleurPluie)
                    if (neige) add(lg.t("Probabilité de neige", "Snow probability") to CouleurNeige)
                }
            )
            Graphique(
                labelsX = etiquettesJours(previsions, lg),
                courbes = listOf(Serie(previsions.map { it.pluiePct.toDouble() }, CouleurPluie)),
                barres = if (neige) Serie(previsions.map { it.neigePct.toDouble() }, CouleurNeige) else null,
                yMin = 0.0,
                yMax = 100.0,
                formatY = { "%.0f %%".format(it) },
                texteSelection = { i ->
                    val p = previsions[i]
                    nomJourLong(p, lg) + lg.t(" : pluie ", " : rain ") + "${p.pluiePct} %" +
                        if (neige) lg.t(" · neige ", " · snow ") + "${p.neigePct} %" else ""
                }
            )
        }
    }
}

/** Une série de valeurs (une par jour) et sa couleur. */
data class Serie(val valeurs: List<Double>, val couleur: Color)

/** Légende : petits carrés de couleur + noms. */
@Composable
fun Legende(items: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { (nom, couleur) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(couleur))
                Spacer(Modifier.width(6.dp))
                Text(nom, fontSize = 13.sp)
            }
        }
    }
}

/**
 * Graphique générique dessiné avec un Canvas : des bâtons (optionnels) et des courbes lissées.
 * Un point (ou un bâton) par étiquette de l'axe horizontal. Un toucher sélectionne un jour
 * et affiche ses valeurs exactes au-dessus du graphique.
 */
@Composable
fun Graphique(
    labelsX: List<String>,
    courbes: List<Serie>,
    barres: Serie? = null,
    yMin: Double,
    yMax: Double,
    formatY: (Double) -> String,
    texteSelection: (Int) -> String
) {
    val lg = LocalLangue.current
    var selection by remember { mutableStateOf<Int?>(null) }
    val grille = MaterialTheme.colorScheme.outlineVariant
    val couleurSelection = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val n = labelsX.size

    Column {
        val sel = selection
        Text(
            if (sel != null && sel < n) texteSelection(sel)
            else lg.t("Touchez le graphique pour voir les valeurs", "Tap the chart to see the values"),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Row(Modifier.fillMaxWidth().height(180.dp)) {
            // Axe vertical : valeurs max, milieu, min
            Column(
                Modifier.width(44.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(formatY(yMax), fontSize = 11.sp, lineHeight = 16.sp)
                Text(formatY((yMin + yMax) / 2), fontSize = 11.sp, lineHeight = 16.sp)
                Text(formatY(yMin), fontSize = 11.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(4.dp))

            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(n) {
                        detectTapGestures { offset ->
                            if (n > 0) {
                                selection = (offset.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1)
                            }
                        }
                    }
            ) {
                if (n == 0) return@Canvas
                val padV = 8.dp.toPx()
                val hauteurUtile = size.height - 2 * padV
                val plage = if (yMax - yMin == 0.0) 1.0 else yMax - yMin
                val largeurCase = size.width / n
                val choisi = selection

                fun yPos(v: Double): Float {
                    val ratio = ((v.coerceIn(yMin, yMax) - yMin) / plage).toFloat()
                    return padV + hauteurUtile * (1f - ratio)
                }
                fun xPos(i: Int): Float = (i + 0.5f) * largeurCase

                // Lignes de grille (max, milieu, min)
                for (v in listOf(yMin, (yMin + yMax) / 2, yMax)) {
                    drawLine(grille, Offset(0f, yPos(v)), Offset(size.width, yPos(v)), 1.dp.toPx())
                }

                // Repère vertical du jour sélectionné
                if (choisi != null && choisi < n) {
                    drawLine(
                        couleurSelection,
                        Offset(xPos(choisi), yPos(yMax)),
                        Offset(xPos(choisi), yPos(yMin)),
                        2.dp.toPx()
                    )
                }

                // Bâtons
                barres?.let { b ->
                    val largeurBaton = largeurCase * 0.5f
                    val base = yPos(yMin)
                    b.valeurs.forEachIndexed { i, v ->
                        val haut = yPos(v)
                        drawRect(
                            color = b.couleur,
                            topLeft = Offset(xPos(i) - largeurBaton / 2, haut),
                            size = Size(largeurBaton, base - haut)
                        )
                    }
                }

                // Courbes lissées + points
                courbes.forEach { c ->
                    val chemin = Path()
                    c.valeurs.forEachIndexed { i, v ->
                        val x = xPos(i)
                        val y = yPos(v)
                        if (i == 0) {
                            chemin.moveTo(x, y)
                        } else {
                            val xm = (xPos(i - 1) + x) / 2f
                            chemin.cubicTo(xm, yPos(c.valeurs[i - 1]), xm, y, x, y)
                        }
                    }
                    drawPath(
                        chemin,
                        c.couleur,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    c.valeurs.forEachIndexed { i, v ->
                        val rayon = if (i == choisi) 7.dp.toPx() else 4.dp.toPx()
                        drawCircle(c.couleur, rayon, Offset(xPos(i), yPos(v)))
                    }
                }
            }
        }

        // Axe horizontal : jours
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(48.dp))
            Row(Modifier.weight(1f)) {
                labelsX.forEach {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
