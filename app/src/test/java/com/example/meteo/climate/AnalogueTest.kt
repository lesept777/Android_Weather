package com.example.meteo.climate

import org.junit.Assert.assertEquals
import org.junit.Test

class AnalogueTest {
    @Test fun plusProcheHorsVoisinage() {
        val villes = listOf("Ici;48.0;2.0;28;3;700", "Loin;44.0;0.0;28;3;700", "Chaud;37.0;-6.0;36;7;500")
        assertEquals("Loin", Analogues.chercher(villes, 48.0, 2.0, 28.0, 3.0, 700.0)!!.nom)
    }
}
