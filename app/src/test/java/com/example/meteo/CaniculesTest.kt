package com.example.meteo

import com.example.meteo.climate.Canicules
import com.example.meteo.climate.Jour
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CaniculesTest {
    private val debut = LocalDate.of(2020, 7, 1)
    private fun serie(vararg j: Pair<Double, Double>) =
        j.mapIndexed { i, (x, n) -> debut.plusDays(i.toLong()) to Jour(x, n) }.toMap()

    @Test fun seuilExact() =
        assertEquals(3, Canicules.joursCaniculaires(serie(35.0 to 20.0, 35.0 to 20.0, 35.0 to 20.0)).size)

    @Test fun nuitsFraiches() =
        assertEquals(0, Canicules.joursCaniculaires(serie(38.0 to 18.0, 38.0 to 18.0, 38.0 to 18.0)).size)

    @Test fun chaqueJourSepare() =
        assertEquals(1, Canicules.joursCaniculaires(serie(34.0 to 21.0, 37.0 to 19.0, 36.0 to 20.0)).size)

    @Test fun jourManquant() {
        val s = serie(36.0 to 22.0, 36.0 to 22.0, 36.0 to 22.0) - debut.plusDays(1)
        assertEquals(2, Canicules.joursCaniculaires(s).size)
    }

    @Test fun annuelEtPeriodes() {
        val data = generateSequence(LocalDate.of(2011, 1, 1)) { it.plusDays(1) }
            .takeWhile { it.year <= 2021 }
            .associateWith { if (it.monthValue == 7 && it.dayOfMonth <= 4) Jour(36.0, 21.0) else Jour(20.0, 10.0) }
        val a = Canicules.annuel(data - LocalDate.of(2021, 12, 11), 50)
        assertEquals(11, a.size)
        assertEquals(1, a.first().episodes)
        assertEquals(a.first().jours, a.first().plusLongue)
        assertEquals(LocalDate.of(2011, 7, 1), a.first().debutLongue)
        assertEquals(LocalDate.of(2011, 7, 1), a.first().dateRecord)
        assertEquals(2, Canicules.parPeriodes(a, 5).size)
        assertEquals(2012, Canicules.parPeriodes(a, 5).first().debut)
    }
}
