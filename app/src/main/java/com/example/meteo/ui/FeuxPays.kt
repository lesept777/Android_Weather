package com.example.meteo.ui

import android.location.Geocoder
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.Ville
import com.example.meteo.climate.Brulis
import com.example.meteo.climate.SurfacesBrulees
import com.example.meteo.climate.tranches
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Pays(val code: String, val annees: List<Brulis>)

/** Hors de France : surface brûlée du pays, par an. */
@Composable
fun FeuxPays(ville: Ville) {
    val lg = LocalLangue.current
    val un = LocalUnites.current
    val contexte = LocalContext.current
    var essai by remember { mutableStateOf(0) }
    var erreur by remember { mutableStateOf(false) }
    var infos by remember { mutableStateOf(false) }
    var foret by remember { mutableStateOf(false) }
    var pas by remember { mutableStateOf(1) }
    var choisi by remember(pas, ville.cle) { mutableStateOf(-1) }
    val pays by produceState<Pays?>(null, ville.cle, essai) {
        value = null
        erreur = false
        try {
            value = withContext(Dispatchers.IO) {
                // le nom du pays termine le détail ; pour une position GPS, on interroge Android
                @Suppress("DEPRECATION")
                val code = SurfacesBrulees.codePays(ville.detail.substringAfterLast(','))
                    ?: Geocoder(contexte).getFromLocation(ville.lat, ville.lon, 1)?.firstOrNull()?.countryCode
                    ?: error("pays inconnu")
                Pays(code, SurfacesBrulees.charger(File(contexte.filesDir, "climat"), Locale("", code).isO3Country))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erreur = true
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lg.t(R.string.b_titre), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton({ infos = true }) { Text("ⓘ", fontSize = 22.sp) }
    }
    if (infos) DialogueInfo(lg.t(R.string.b_info)) { infos = false }
    val p = pays
    if (p == null) {
        if (erreur) {
            Text(lg.t(R.string.b_erreur))
            Button({ essai++ }) { Text(lg.t(R.string.climat_reessayer)) }
        } else CircularProgressIndicator()
        return
    }
    if (p.annees.isEmpty()) {
        Text(lg.t(R.string.b_erreur))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(foret, { foret = it })
        Text(lg.t(R.string.e_seulement_foret), fontSize = 14.sp)
    }
    Puces(listOf(R.string.c_annuel, R.string.c_5ans), if (pas == 1) 0 else 1) { pas = if (it == 0) 1 else 5 }
    fun surface(b: Brulis) = un.surface(if (foret) b.foret else b.total)
    val periodes = tranches(p.annees, pas) { it.an }
    Carton(teinte = 1) {
        Column(Modifier.padding(12.dp)) {
            Histogramme(periodes.map { it.debut to it.fin },
                periodes.map { g -> if (g.elements.isEmpty()) 0.0 else g.elements.sumOf { surface(it) } / g.elements.size },
                choisi) { choisi = it }
            Incomplet(periodes)
        }
    }
    val liste = periodes.getOrNull(choisi)?.elements?.ifEmpty { null } ?: p.annees
    fun texte(v: Double) = String.format(lg.locale, "%,.0f %s", v, un.uniteSurface)
    val record = liste.maxByOrNull { surface(it) }!!
    val periode = if (liste.size == 1) "${liste.first().an}" else "${liste.first().an}-${liste.last().an}"
    Carton(teinte = 3) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Locale("", p.code).getDisplayCountry(lg.locale) + " · " + periode, fontWeight = FontWeight.Bold)
            Text(lg.t(R.string.b_moyenne, texte(liste.sumOf { surface(it) } / liste.size)), fontSize = 14.sp)
            Text(lg.t(R.string.b_record, record.an, texte(surface(record))), fontSize = 14.sp)
        }
    }
}
