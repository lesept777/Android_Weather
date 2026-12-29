package com.example.meteo.climate

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DecodeurTest {
    @Test fun arrondiAvantDifference() {
        // 10,26 et 6,94 s'affichent 10,3 et 6,9 : l'écart doit être 3,4 et non 3,3
        assertEquals(3.4, Analyse(10.26, 6.94, 0, 0, 0).ecart, 1e-9)
    }

    @Test fun biaisEtEcart() {
        val jour = LocalDate.of(2026, 6, 15)
        val era = generateSequence(LocalDate.of(1950, 1, 1)) { it.plusDays(1) }
            .takeWhile { it < jour.minusDays(5) }.associateWith { 20.0 }
        // le modèle lit 1,5 °C de plus qu'ERA5-Land ; aujourd'hui : +6 °C réels
        val recentes = (0L..92L).associate { jour.minusDays(it) to 21.5 } + (jour to 27.5)
        val a = Decodeur.analyser(era, recentes, jour)!!
        assertEquals(6.0, a.ecart, 1e-6)
        assertEquals(100, a.rangChaud)
    }
}
