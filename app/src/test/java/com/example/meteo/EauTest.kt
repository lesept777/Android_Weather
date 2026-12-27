package com.example.meteo

import com.example.meteo.climate.Eau
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EauTest {
    @Test fun pluiesEtSecheresse() {
        // 2020 : pluie chaque jour, sauf 20 jours secs en juillet ; un orage de 60 mm
        val pluie = generateSequence(LocalDate.of(2020, 1, 1)) { it.plusDays(1) }.takeWhile { it.year == 2020 }
            .associateWith { if (it.monthValue == 7 && it.dayOfMonth <= 20) 0.0 else 2.0 } +
            (LocalDate.of(2020, 9, 1) to 60.0)
        val a = Eau.annuel(pluie, 20.0).single()
        assertEquals(1, a.joursForts)
        assertEquals(20, a.joursSecs)
        assertEquals(20, a.joursSecheresse)
        assertEquals(20, a.plusLongue)
        assertEquals(LocalDate.of(2020, 7, 1), a.debutLongue)
    }
}
