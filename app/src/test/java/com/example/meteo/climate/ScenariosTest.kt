package com.example.meteo.climate

import org.junit.Assert.assertEquals
import org.junit.Test

class ScenariosTest {
    @Test fun mailleLaPlusProche() {
        val v = (1..12).joinToString(";")
        val lignes = listOf("48.875;2.375;ssp245;A;$v", "48.875;2.375;ssp585;A;$v", "43.125;5.375;ssp245;A;$v")
        assertEquals(1, Scenarios.lire(lignes, 48.85, 2.35, "ssp245").size)
        assertEquals(0, Scenarios.lire(lignes, 51.5, -0.1, "ssp245").size)
    }
}
