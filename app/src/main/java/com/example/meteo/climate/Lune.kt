package com.example.meteo.climate

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

/** Position et phase de la Lune, formules approchées (précision de quelques minutes). */
object Lune {
    private const val RAD = PI / 180
    private const val E = RAD * 23.4397

    class Etat(val phase: Double, val eclairee: Double, val distanceKm: Double)

    private fun jours(t: Instant) = t.toEpochMilli() / 86_400_000.0 - 0.5 + 2440588 - 2451545

    private class Coord(val ra: Double, val dec: Double, val dist: Double)

    private fun coord(l: Double, b: Double, dist: Double) = Coord(
        atan2(sin(l) * cos(E) - tan(b) * sin(E), cos(l)),
        asin(sin(b) * cos(E) + cos(b) * sin(E) * sin(l)), dist
    )

    private fun lune(d: Double): Coord {
        val m = RAD * (134.963 + 13.064993 * d)
        return coord(RAD * (218.316 + 13.176396 * d) + RAD * 6.289 * sin(m),
            RAD * 5.128 * sin(RAD * (93.272 + 13.229350 * d)), 385001 - 20905 * cos(m))
    }

    fun etat(t: Instant): Etat {
        val d = jours(t)
        val m = RAD * (357.5291 + 0.98560028 * d)
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m))
        val s = coord(m + c + RAD * 102.9372 + PI, 0.0, 149598000.0)
        val l = lune(d)
        val phi = acos(sin(s.dec) * sin(l.dec) + cos(s.dec) * cos(l.dec) * cos(s.ra - l.ra))
        val inc = atan2(s.dist * sin(phi), l.dist - s.dist * cos(phi))
        val angle = atan2(cos(s.dec) * sin(s.ra - l.ra),
            sin(s.dec) * cos(l.dec) - cos(s.dec) * sin(l.dec) * cos(s.ra - l.ra))
        return Etat(0.5 + 0.5 * inc * (if (angle < 0) -1 else 1) / PI, (1 + cos(inc)) / 2, l.dist)
    }

    private fun hauteur(t: Instant, lat: Double, lon: Double): Double {
        val d = jours(t)
        val c = lune(d)
        val h = RAD * (280.16 + 360.9856235 * d) + RAD * lon - c.ra
        var a = asin(sin(RAD * lat) * sin(c.dec) + cos(RAD * lat) * cos(c.dec) * cos(h))
        val r = max(a, 0.0)
        a += 0.0002967 / tan(r + 0.00312536 / (r + 0.08901179))
        return a - 0.133 * RAD
    }

    /** Lever et coucher pendant la journée locale ; null si l'événement n'a pas lieu ce jour-là. */
    fun leverCoucher(jour: LocalDate, zone: ZoneId, lat: Double, lon: Double): Pair<Instant?, Instant?> {
        var t = jour.atStartOfDay(zone).toInstant()
        val fin = jour.plusDays(1).atStartOfDay(zone).toInstant()
        var avant = hauteur(t, lat, lon)
        var lever: Instant? = null
        var coucher: Instant? = null
        while (t.isBefore(fin)) {
            val suivant = t.plusSeconds(600)
            val apres = hauteur(suivant, lat, lon)
            if (avant < 0 != apres < 0) {
                val x = t.plusSeconds((600 * avant / (avant - apres)).toLong())
                if (x.isBefore(fin)) if (avant < 0) lever = x else coucher = x
            }
            avant = apres
            t = suivant
        }
        return lever to coucher
    }

    /** Prochaine pleine lune (cible 0,5) ou nouvelle lune (cible 0). */
    fun prochaine(depuis: Instant, cible: Double): Instant {
        var t = depuis
        var avant = (etat(t).phase - cible + 1) % 1
        repeat(32 * 24) {
            t = t.plusSeconds(3600)
            val apres = (etat(t).phase - cible + 1) % 1
            if (apres < avant - 0.5) return t
            avant = apres
        }
        return t
    }
}
