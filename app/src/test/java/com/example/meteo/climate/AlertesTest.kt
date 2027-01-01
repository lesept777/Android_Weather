package com.example.meteo.climate

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AlertesTest {
    private fun jour(i: Long, tmax: Double = 20.0, rafales: Double = 20.0) =
        JourPrevu(LocalDate.of(2026, 7, 1).plusDays(i), 0, tmax, 15.0, 0.0, 0.0, rafales)

    @Test fun chaleurGroupeeEtTempete() {
        val a = Alertes.chercher(listOf(jour(0, 36.0), jour(1, 37.0), jour(2, 38.0), jour(3, rafales = 110.0)))
        assertEquals(2, a.size)
        assertEquals(3, a[0].jours)
        assertEquals(38.0, a[0].valeur, 0.0)
        assertEquals(TypeAlerte.TEMPETE, a[1].type)
    }
}
