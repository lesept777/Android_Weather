package com.example.meteo.data

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.example.meteo.Ville
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class UniteTemp { C, F }
enum class UniteVent { KMH, MPH }
enum class UnitePression { HPA, INHG }
enum class ThemeChoix { SYSTEME, CLAIR, SOMBRE }

/** Jeu d'icônes météo au choix de l'utilisateur. */
enum class PackIcones { METEOCONS, ERIK_FLOWERS, REALISTE, WIDGET }

/** Accès aux textes de les fichiers textes.xml dans la langue choisie dans l'appli. */
object Textes {
    private lateinit var app: Context
    private val contextes = HashMap<Locale, Context>()

    fun init(context: Context) {
        app = context.applicationContext
        contextes.clear()
    }

    fun contexte(locale: Locale): Context = contextes.getOrPut(locale) {
        val config = Configuration(app.resources.configuration)
        config.setLocale(locale)
        app.createConfigurationContext(config)
    }
}

/** Langues de l'appli. Pour en ajouter une : une valeur ici et un fichier values-xx/textes.xml. */
enum class Langue(val locale: Locale, val nom: String) {
    FR(Locale.FRENCH, "Français"),
    EN(Locale.ENGLISH, "English"),
    ES(Locale("es"), "Español");

    fun t(@StringRes id: Int, vararg args: Any): String {
        val res = Textes.contexte(locale).resources
        return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
    }
}

/** Réglages de l'utilisateur (unités, thème, icônes, langue) + conversions pour l'affichage. */
data class Reglages(
    val uTemp: UniteTemp = UniteTemp.C,
    val uVent: UniteVent = UniteVent.KMH,
    val uPression: UnitePression = UnitePression.HPA,
    val theme: ThemeChoix = ThemeChoix.SOMBRE,          // thème sombre par défaut
    val icones: PackIcones = PackIcones.METEOCONS,
    val langue: Langue = Langue.FR                       // français par défaut
) {
    /** Convertit une température en °C vers l'unité choisie. */
    /** Changement de langue : unités impériales en anglais, SI sinon (modifiables ensuite). */
    fun avecLangue(nouvelle: Langue): Reglages {
        if (nouvelle == langue) return this
        val imperial = nouvelle == Langue.EN
        return copy(
            langue = nouvelle,
            uTemp = if (imperial) UniteTemp.F else UniteTemp.C,
            uVent = if (imperial) UniteVent.MPH else UniteVent.KMH,
            uPression = if (imperial) UnitePression.INHG else UnitePression.HPA
        )
    }

    fun temperature(c: Double): Double = if (uTemp == UniteTemp.F) c * 9.0 / 5.0 + 32.0 else c

    fun tempTxt(c: Double, decimales: Int = 1): String =
        String.format("%.${decimales}f %s", temperature(c), if (uTemp == UniteTemp.F) "°F" else "°C")

    fun ventTxt(kmh: Double): String =
        if (uVent == UniteVent.MPH) String.format("%.0f mph", kmh * 0.621371)
        else String.format("%.0f km/h", kmh)

    fun pressionTxt(hpa: Double): String =
        if (uPression == UnitePression.INHG) String.format("%.2f inHg", hpa * 0.02953)
        else String.format("%.0f hPa", hpa)
}

/** Sauvegarde locale : ville, favoris, réglages et dernière météo (pour le mode hors ligne). */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("meteo", Context.MODE_PRIVATE)

    class Cache(val brut: String, val aqi: Int?, val millis: Long)

    var ville: Ville
        get() = try {
            Ville.fromJson(JSONObject(sp.getString("ville", null)!!))
        } catch (e: Exception) {
            Ville.PAR_DEFAUT
        }
        set(v) {
            sp.edit().putString("ville", v.toJson().toString()).apply()
        }

    var favoris: List<Ville>
        get() = try {
            val a = JSONArray(sp.getString("favoris", "[]"))
            (0 until a.length()).map { Ville.fromJson(a.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
        set(l) {
            val a = JSONArray()
            l.forEach { a.put(it.toJson()) }
            sp.edit().putString("favoris", a.toString()).apply()
        }

    private inline fun <reified T : Enum<T>> lireEnum(cle: String, defaut: T): T = try {
        enumValueOf<T>(sp.getString(cle, defaut.name)!!)
    } catch (e: Exception) {
        defaut
    }

    var reglages: Reglages
        get() = Reglages(
            uTemp = lireEnum("u_temp", UniteTemp.C),
            uVent = lireEnum("u_vent", UniteVent.KMH),
            uPression = lireEnum("u_pression", UnitePression.HPA),
            theme = lireEnum("theme", ThemeChoix.SOMBRE),
            icones = lireEnum("icones", PackIcones.METEOCONS),
            langue = lireEnum("langue", Langue.FR)
        )
        set(r) {
            sp.edit()
                .putString("u_temp", r.uTemp.name)
                .putString("u_vent", r.uVent.name)
                .putString("u_pression", r.uPression.name)
                .putString("theme", r.theme.name)
                .putString("icones", r.icones.name)
                .putString("langue", r.langue.name)
                .apply()
        }

    fun sauverCache(v: Ville, brut: String, aqi: Int?, millis: Long) {
        sp.edit()
            .putString("cache_ville", v.cle)
            .putString("cache_brut", brut)
            .putInt("cache_aqi", aqi ?: -1)
            .putLong("cache_time", millis)
            .apply()
    }

    fun lireCache(v: Ville): Cache? {
        if (sp.getString("cache_ville", null) != v.cle) return null
        val brut = sp.getString("cache_brut", null) ?: return null
        val a = sp.getInt("cache_aqi", -1)
        return Cache(brut, if (a >= 0) a else null, sp.getLong("cache_time", 0L))
    }
}
