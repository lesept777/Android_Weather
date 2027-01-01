package com.example.meteo.climate

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class VigilanceTest {
    private val t = OffsetDateTime.parse("2027-01-01T10:00:00+00:00")

    @Test fun gardeLaPireCouleur() {
        val r = Vigilance.resumer(listOf(Creneau(1, 2, t, t.plusHours(3)), Creneau(1, 3, t.plusHours(3), t.plusHours(6)),
            Creneau(2, 1, t, t.plusHours(9))), t)!!.single()
        assertEquals(3, r.couleur)
        assertEquals(t.plusHours(3), r.debut)
    }

    @Test fun bulletinPerime() {
        assertEquals(null, Vigilance.resumer(listOf(Creneau(1, 4, t.minusHours(9), t.minusHours(1))), t))
    }
}
