package com.example.meteo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.meteo.data.Localisation
import com.example.meteo.data.Prefs
import com.example.meteo.data.Reglages
import com.example.meteo.data.Weather
import com.example.meteo.data.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Tout ce que l'écran a besoin de connaître. */
data class UiState(
    val ville: Ville,
    val favoris: List<Ville>,
    val reglages: Reglages,
    val weather: Weather? = null,
    val majMillis: Long = 0L,          // moment de la dernière mise à jour réussie
    val chargement: Boolean = false,
    val erreur: String? = null
) {
    val estFavori: Boolean get() = favoris.any { it.cle == ville.cle }
}

class WeatherViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)

    private val _state = MutableStateFlow(etatInitial())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var jobMeteo: Job? = null
    private var jobPosition: Job? = null

    private fun etatInitial(): UiState {
        val v = prefs.ville
        val cache = prefs.lireCache(v)
        return UiState(
            ville = v,
            favoris = prefs.favoris,
            reglages = prefs.reglages,
            weather = meteoDepuisCache(cache),
            majMillis = cache?.millis ?: 0L
        )
    }

    private fun meteoDepuisCache(c: Prefs.Cache?): Weather? = c?.let {
        try {
            WeatherRepository.parse(it.brut).copy(aqi = it.aqi)
        } catch (e: Exception) {
            null
        }
    }

    /** Appelée à chaque retour dans l'appli : recharge si les données ont plus de 10 minutes. */
    fun rafraichirSiBesoin() {
        val s = _state.value
        if (s.weather == null || System.currentTimeMillis() - s.majMillis > 10 * 60_000L) refresh()
    }

    /** Recharge la météo de la ville courante. */
    fun refresh() {
        if (jobMeteo?.isActive == true) return
        jobMeteo = viewModelScope.launch {
            val v = _state.value.ville
            _state.update { it.copy(chargement = true, erreur = null) }
            try {
                val brut = WeatherRepository.fetchBrut(v.lat, v.lon)
                val aqi = WeatherRepository.fetchAqi(v.lat, v.lon)
                val w = WeatherRepository.parse(brut).copy(aqi = aqi)
                val maintenant = System.currentTimeMillis()
                prefs.sauverCache(v, brut, aqi, maintenant)
                _state.update { it.copy(weather = w, majMillis = maintenant, chargement = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        chargement = false,
                        erreur = it.reglages.langue.t(
                            "Actualisation impossible : ${e.message ?: "erreur réseau"}",
                            "Refresh failed: ${e.message ?: "network error"}"
                        )
                    )
                }
            }
        }
    }

    /** Passe à une autre ville (affiche tout de suite la dernière météo connue, puis actualise). */
    fun choisirVille(v: Ville) {
        jobPosition?.cancel()
        appliquerVille(v)
    }

    private fun appliquerVille(v: Ville) {
        jobMeteo?.cancel()
        prefs.ville = v
        val cache = prefs.lireCache(v)
        _state.update {
            it.copy(
                ville = v,
                weather = meteoDepuisCache(cache),
                majMillis = cache?.millis ?: 0L,
                chargement = false,
                erreur = null
            )
        }
        refresh()
    }

    /** Utilise la position du téléphone (la permission doit déjà être accordée). */
    fun utiliserPosition() {
        jobPosition?.cancel()
        jobPosition = viewModelScope.launch {
            _state.update { it.copy(chargement = true, erreur = null) }
            val loc = Localisation.obtenir(getApplication())
            if (loc == null) {
                _state.update {
                    it.copy(
                        chargement = false,
                        erreur = it.reglages.langue.t(
                            "Position introuvable : active la localisation du téléphone.",
                            "Location not found: turn on your phone's location."
                        )
                    )
                }
                return@launch
            }
            val nom = Localisation.nomLieu(getApplication(), loc.latitude, loc.longitude) ?: "Ma position"
            appliquerVille(Ville(nom, loc.latitude, loc.longitude, "Position actuelle"))
        }
    }

    // ---- Favoris -----------------------------------------------------------------------------

    fun basculerFavori() {
        val v = _state.value.ville
        val liste = _state.value.favoris
        majFavoris(
            if (liste.any { it.cle == v.cle }) liste.filterNot { it.cle == v.cle } else liste + v
        )
    }

    fun supprimerFavori(v: Ville) = majFavoris(_state.value.favoris.filterNot { it.cle == v.cle })

    private fun majFavoris(liste: List<Ville>) {
        prefs.favoris = liste
        _state.update { it.copy(favoris = liste) }
    }

    // ---- Réglages et messages ----------------------------------------------------------------

    fun changerReglages(r: Reglages) {
        prefs.reglages = r
        _state.update { it.copy(reglages = r) }
    }

    fun signaler(message: String) {
        _state.update { it.copy(erreur = message) }
    }

    fun effacerErreur() {
        _state.update { it.copy(erreur = null) }
    }
}
