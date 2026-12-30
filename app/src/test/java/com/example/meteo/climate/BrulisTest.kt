package com.example.meteo.climate

import org.junit.Assert.assertEquals
import org.junit.Test

class BrulisTest {
    @Test fun lectureAvecVirguleDansLeNom() {
        val b = SurfacesBrulees.lire(listOf("KOR,Korea, Rep.,Asia,2002,100,40,1,2,3,4"), "KOR").single()
        assertEquals(2002, b.an)
        assertEquals(100.0, b.total, 0.0)
        assertEquals(40.0, b.foret, 0.0)
    }

    @Test fun paysParNom() {
        assertEquals("ES", SurfacesBrulees.codePays(" Espagne"))
        assertEquals("ES", SurfacesBrulees.codePays("España"))
    }
}
