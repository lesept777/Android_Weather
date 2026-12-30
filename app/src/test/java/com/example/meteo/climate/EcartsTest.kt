package com.example.meteo.climate

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class EcartsTest {
    @Test fun periodeInterrompue() {
        val j = LocalDate.of(2026, 12, 1)
        val a = listOf(4.0, 5.0, 3.0, 1.0, 6.0, 6.0).mapIndexed { i, v -> j.plusDays(i.toLong()) to v }.toMap()
        val p = Ecarts.periodes(a, 3.0, 3).single()
        assertEquals(3, p.jours)
        assertEquals(4.0, p.ecartMoyen, 1e-9)
    }
}
