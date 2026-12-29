package com.example.meteo.climate

import kotlin.math.cos
import kotlin.math.hypot

/** La position est-elle en France métropolitaine ? D'après le contour de assets/france.txt. */
object France {
    /** Une ligne par polygone : « lon,lat lon,lat … ». */
    fun contient(lignes: List<String>, lat: Double, lon: Double): Boolean {
        val k = cos(Math.toRadians(lat)) * 111.0    // km par degré de longitude
        return lignes.filter { it.isNotBlank() }.any { ligne ->
            val p = ligne.trim().split(" ").map { s ->
                val c = s.split(",")
                (c[0].toDouble() - lon) * k to (c[1].toDouble() - lat) * 111.0
            }
            var dedans = false
            var proche = false
            for (i in p.indices) {
                val (ax, ay) = p[i]
                val (bx, by) = p[(i + 1) % p.size]
                if ((ay > 0) != (by > 0) && 0 < (bx - ax) * -ay / (by - ay) + ax) dedans = !dedans
                // 500 m de tolérance pour les villes posées sur la côte
                val dx = bx - ax
                val dy = by - ay
                val t = if (dx == 0.0 && dy == 0.0) 0.0 else (-(ax * dx + ay * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
                if (hypot(ax + t * dx, ay + t * dy) < 0.5) proche = true
            }
            dedans || proche
        }
    }
}
