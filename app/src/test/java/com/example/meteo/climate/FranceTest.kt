package com.example.meteo.climate

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FranceTest {
    private val contour = File("src/main/assets/france.txt").readLines()

    @Test fun villesFrancaises() {
        listOf(48.86 to 2.35, 41.92 to 8.74, 43.77 to 7.50, 50.95 to 1.85).forEach {
            assertTrue("$it", France.contient(contour, it.first, it.second))
        }
    }

    @Test fun villesEtrangeres() {
        listOf(46.20 to 6.14, 47.56 to 7.59, 51.50 to -0.13, 48.57 to 7.82, 49.61 to 6.13).forEach {
            assertFalse("$it", France.contient(contour, it.first, it.second))
        }
    }
}
