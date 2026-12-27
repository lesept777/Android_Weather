package com.example.meteo

import com.example.meteo.climate.Eau
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EauTest {
    @Test fun normaleMensuelle() {
        val pluie = generateSequence(LocalDate.of(1991, 1, 1)) { it.plusDays(1) }.takeWhile { it.year <= 2012 }
            .associateWith { if (it.year <= 2010) 1.0 else 5.0 }
        val m = Eau.mensuel(pluie)
        assertEquals(31, Eau.normale(m)[0]!!.toInt())
        assertEquals(155, m.getValue(2012)[0]!!.toInt())
    }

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
