package com.example.meteo.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.climate.ClimateAnalysis
import kotlin.math.abs

/** Tendance d’une série annuelle, même calcul que pour les températures ; rien sous 30 années. */
@Composable
internal fun Tendance(nom: String, serie: Map<Int, Double>, unite: String, couleur: Color = Color.Unspecified) {
    val lg = LocalLangue.current
    val t = remember(serie) { ClimateAnalysis.trend(serie) }
    if (t.verdict == ClimateAnalysis.Verdict.INSUFFISANTE) return
    val texte = lg.t(R.string.te_tendance, nom, String.format(lg.locale, "%+.1f", t.slopePerDecade), unite,
        String.format(lg.locale, "%.1f", t.halfWidth95), serie.keys.minOf { it }, serie.keys.maxOf { it })
    val nette = abs(t.slopePerDecade) > t.halfWidth95
    Text(if (nette) texte else texte + " · " + lg.t(R.string.te_pas_nette),
        color = couleur, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}
