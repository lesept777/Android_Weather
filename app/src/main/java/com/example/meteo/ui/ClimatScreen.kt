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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.ClimateAnalysis
import com.example.meteo.climate.ClimateDataManager
import com.example.meteo.data.Reglages
import com.example.meteo.data.UniteTemp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private class Bilan(
    val debut: LocalDate, val fin: LocalDate,
    val avant: Double?, val maintenant: Double?,
    val quinzaine: ClimateAnalysis.Periods,
    val annee: ClimateAnalysis.Periods,
)

private sealed interface Etat {
    data class Chargement(val annee: Int?) : Etat
    class Pret(val bilan: Bilan) : Etat
    object Erreur : Etat
}

private fun calculer(data: Map<LocalDate, Double>): Bilan {
    val fin = data.keys.maxOf { it }
    val fenetres = ClimateAnalysis.windowSeries(data, fin)
    val annees = ClimateAnalysis.annualSeries(data, fin)
    return Bilan(
        ClimateAnalysis.windowDates(fin.year, fin.monthValue, fin.dayOfMonth).last(), fin,
        fenetres[fin.year - 30], fenetres[fin.year],
        ClimateAnalysis.periods(fenetres, fin.year),
        ClimateAnalysis.periods(annees, ClimateAnalysis.lastFullYear(fin)),
    )
}

/** Onglet Climat, premier écran : « Il y a 30 ans ». */
@Composable
fun ClimatScreen(ville: Ville, reglages: Reglages) {
    val lg = LocalLangue.current
    val contexte = LocalContext.current
    var essai by remember { mutableIntStateOf(0) }
    val etat by produceState<Etat>(Etat.Chargement(null), ville.cle, essai) {
        value = Etat.Chargement(null)
        value = try {
            val data = ClimateDataManager(File(contexte.filesDir, "climat"))
                .historique(ville.lat, ville.lon) { value = Etat.Chargement(it) }
            if (data.isEmpty()) Etat.Erreur
            else Etat.Pret(withContext(Dispatchers.Default) { calculer(data) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Etat.Erreur
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(ville.nom, style = MaterialTheme.typography.headlineMedium)
            Text(lg.t(R.string.climat_il_y_a_30_ans), style = MaterialTheme.typography.titleLarge)
            when (val e = etat) {
                is Etat.Chargement -> {
                    CircularProgressIndicator()
                    Text(lg.t(R.string.climat_chargement) + (e.annee?.let { " ($it)" } ?: ""))
                }
                Etat.Erreur -> {
                    Text(lg.t(R.string.climat_erreur))
                    Button(onClick = { essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
                }
                is Etat.Pret -> Resultats(e.bilan, reglages)
            }
        }
    }
}

@Composable
private fun Resultats(b: Bilan, r: Reglages) {
    val lg = LocalLangue.current
    val format = DateTimeFormatter.ofPattern("d MMM", lg.locale)
    // un écart en °F ne prend pas le décalage de 32
    fun ecart(c: Double) = String.format(
        lg.locale, "%+.1f %s",
        if (r.uTemp == UniteTemp.F) c * 1.8 else c,
        if (r.uTemp == UniteTemp.F) "°F" else "°C"
    )
    Text(lg.t(R.string.climat_periode, b.debut.format(format), b.fin.format(format)))

    val y = b.fin.year
    if (b.avant != null && b.maintenant != null) {
        Ligne(
            lg.t(R.string.climat_deux_annees, y - 30, y), ecart(b.maintenant - b.avant),
            "${y - 30} : ${r.tempTxt(b.avant)}   ·   $y : ${r.tempTxt(b.maintenant)}",
            lg.t(R.string.climat_anecdote)
        )
    }
    @Composable
    fun periodes(titre: Int, p: ClimateAnalysis.Periods) {
        val insuffisant = p.verdict == ClimateAnalysis.Verdict.INSUFFISANTE
        Ligne(
            lg.t(titre),
            if (insuffisant) "—" else ecart(p.delta),
            "${p.lastYear - 59}-${p.lastYear - 30} → ${p.lastYear - 29}-${p.lastYear}",
            lg.t(
                when (p.verdict) {
                    ClimateAnalysis.Verdict.INSUFFISANTE -> R.string.climat_insuffisant
                    ClimateAnalysis.Verdict.PEU_NETTE -> R.string.climat_peu_net
                    ClimateAnalysis.Verdict.NETTE ->
                        if (p.delta > 0) R.string.climat_hausse else R.string.climat_baisse
                }
            )
        )
    }
    periodes(R.string.climat_periode_30, b.quinzaine)
    periodes(R.string.climat_annee_30, b.annee)
    Text(lg.t(R.string.climat_source), fontSize = 12.sp)
}

@Composable
private fun Ligne(titre: String, valeur: String, detail: String, lecture: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(titre, fontWeight = FontWeight.Bold)
            Text(valeur, fontSize = 34.sp)
            Text(detail, fontSize = 13.sp)
            Text(lecture)
        }
    }
}
