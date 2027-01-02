package com.example.meteo.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.climate.ClimateAnalysis
import com.example.meteo.climate.Tranche
import kotlin.math.abs

/** Tendance de la courbe tracée (une valeur par période complète) ; rien si elle n’est pas nette. */
@Composable
internal fun <T> Tendance(nom: String, periodes: List<Tranche<T>>, valeurs: List<Double?>, unite: String,
                          couleur: Color = Color.Unspecified) {
    val lg = LocalLangue.current
    // les périodes incomplètes fausseraient surtout les totaux : elles sont écartées
    val points = periodes.zip(valeurs).mapNotNull { (p, v) ->
        if (p.complete && v != null) (p.debut + p.fin) / 2.0 to v else null
    }
    val (pente, marge) = ClimateAnalysis.tendanceNette(points) ?: return
    fun nombre(v: Double) = String.format(lg.locale, if (abs(v) < 0.1) "%.2f" else "%.1f", v)
    Text(lg.t(if (pente > 0) R.string.te_hausse else R.string.te_baisse, nom, nombre(abs(pente)), unite, nombre(marge)),
        color = couleur, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}
