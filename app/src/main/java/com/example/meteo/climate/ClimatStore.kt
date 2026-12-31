package com.example.meteo.climate

import android.content.Context
import com.example.meteo.Ville
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.Locale

/** Statistiques d'une vue (31 jours ou année). NaN = indisponible. */
class Vue(val annees: List<Int>, val valeurs: List<Double>, val mobile: List<Double>,
          val normale: Double, val actuelle: Double, val dixAns: Double,
          val pente: Double, val marge: Double, val periodes: ClimateAnalysis.Periods)

class Bilan(val calcul: LocalDate, val fin: LocalDate, val jours: Vue, val annee: Vue,
            val canicules: List<AnneeCanicule>, val station: String?)

data class EtatClimat(val cle: String = "", val bilan: Bilan? = null, val chargement: Int? = null, val erreur: Boolean = false)

/** Calcule une fois par lieu et par jour, garde le résultat en mémoire et sur disque. */
object ClimatStore {
    val etat = MutableStateFlow(EtatClimat())

    suspend fun charger(contexte: Context, ville: Ville) {
        val dossier = File(contexte.filesDir, "climat")
        val fichier = File(dossier, String.format(Locale.US, "%.2f_%.2f_v3.json", ville.lat, ville.lon))
        var courant = etat.value.takeIf { it.cle == ville.cle }?.bilan
            ?: withContext(Dispatchers.IO) { runCatching { lire(fichier.readText()) }.getOrNull() }
        etat.value = EtatClimat(ville.cle, courant)
        // sans station, on réessaie : les fichiers ont pu être publiés entre-temps
        if (courant?.station != null && courant?.calcul == LocalDate.now()) return
        try {
            val data = ClimateDataManager(dossier).historique(ville.lat, ville.lon) {
                etat.value = EtatClimat(ville.cle, courant, it)
            }
            val station = withContext(Dispatchers.IO) {
                runCatching { Stations.proche(dossier, ville.lat, ville.lon) }.getOrNull()
            }
            courant = withContext(Dispatchers.Default) { calculer(data, station) }
            withContext(Dispatchers.IO) { runCatching { fichier.writeText(ecrire(courant!!)) } }
            etat.value = EtatClimat(ville.cle, courant)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            etat.value = EtatClimat(ville.cle, courant, erreur = courant == null)
        }
    }

    /** Températures quotidiennes de la source utilisée pour les canicules. */
    suspend fun quotidien(contexte: Context, ville: Ville, station: Boolean): Map<LocalDate, Jour> =
        withContext(Dispatchers.IO) {
            val dossier = File(contexte.filesDir, "climat")
            if (station) Stations.proche(dossier, ville.lat, ville.lon)!!.data
            else ClimateDataManager(dossier).historique(ville.lat, ville.lon) {}
        }

    private fun vue(serie: Map<Int, Double?>, dernier: Int): Vue {
        val affichee = serie.filterKeys { it <= dernier }
        val ans = affichee.keys.sorted()
        val mobile = ClimateAnalysis.movingAverage(serie)
        fun moyenne(a: IntRange) = a.mapNotNull { serie[it] }.let { if (it.isEmpty()) Double.NaN else it.average() }
        val t = ClimateAnalysis.trend(affichee)
        return Vue(ans, ans.map { serie[it] ?: Double.NaN }, ans.map { mobile[it] ?: Double.NaN },
            moyenne(1991..2020), serie[dernier] ?: Double.NaN, moyenne(dernier - 10 until dernier),
            t.slopePerDecade, t.halfWidth95, ClimateAnalysis.periods(serie, dernier))
    }

    private fun calculer(complet: Map<LocalDate, Jour>, station: Stations.Resultat?): Bilan {
        val data = complet.mapValues { it.value.tmax }
        val fin = data.keys.maxOf { it }
        return Bilan(LocalDate.now(), fin,
            vue(ClimateAnalysis.windowSeries(data, fin), fin.year),
            vue(ClimateAnalysis.annualSeries(data, fin), ClimateAnalysis.lastFullYear(fin)),
            Canicules.annuel(station?.data ?: complet), station?.libelle)
    }

    private fun JSONObject.num(k: String, v: Double) = apply { if (v.isFinite()) put(k, v) }

    private fun json(v: Vue): JSONObject {
        fun liste(l: List<Double>) = l.joinToString(";")
        val p = v.periodes
        return JSONObject().put("a", v.annees.joinToString(";")).put("v", liste(v.valeurs)).put("m", liste(v.mobile))
            .num("n", v.normale).num("c", v.actuelle).num("d", v.dixAns).num("p", v.pente).num("e", v.marge)
            .put("pv", p.verdict.name).put("pa", p.lastYear).num("po", p.oldMean).num("pn", p.newMean)
            .num("pd", p.delta).num("pe", p.halfWidth95)
    }

    private fun vue(o: JSONObject): Vue {
        fun liste(k: String) = o.getString(k).split(";").map { it.toDouble() }
        return Vue(o.getString("a").split(";").map { it.toInt() }, liste("v"), liste("m"),
            o.optDouble("n"), o.optDouble("c"), o.optDouble("d"), o.optDouble("p"), o.optDouble("e"),
            ClimateAnalysis.Periods(ClimateAnalysis.Verdict.valueOf(o.getString("pv")), o.getInt("pa"),
                o.optDouble("po"), o.optDouble("pn"), o.optDouble("pd"), o.optDouble("pe")))
    }

    private fun ecrire(b: Bilan) = JSONObject().put("calcul", b.calcul.toString()).put("fin", b.fin.toString())
        .put("can", b.canicules.joinToString(";") {
            "${it.annee},${it.jours},${it.episodes},${it.plusLongue},${it.tmaxRecord ?: ""},${it.cumul},${it.debutLongue ?: ""},${it.dateRecord ?: ""}"
        }).put("st", b.station ?: "").put("j", json(b.jours)).put("an", json(b.annee)).toString()

    private fun lire(s: String) = JSONObject(s).let {
        Bilan(LocalDate.parse(it.getString("calcul")), LocalDate.parse(it.getString("fin")),
            vue(it.getJSONObject("j")), vue(it.getJSONObject("an")),
            it.getString("can").split(";").filter { l -> l.isNotEmpty() }.map { l ->
                val c = l.split(",")
                AnneeCanicule(c[0].toInt(), c[1].toInt(), c[2].toInt(), c[3].toInt(), c[4].toDoubleOrNull(), c[5].toDouble(),
                    c.getOrNull(6)?.ifEmpty { null }?.let { d -> LocalDate.parse(d) },
                    c.getOrNull(7)?.ifEmpty { null }?.let { d -> LocalDate.parse(d) })
            }, it.optString("st").ifEmpty { null })
    }
}
