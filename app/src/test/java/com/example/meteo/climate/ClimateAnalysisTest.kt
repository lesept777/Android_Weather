package com.example.meteo.climate

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Compare le moteur Kotlin aux résultats de référence du prototype Python. */
class ClimateAnalysisTest {
    private fun lines(name: String) =
        javaClass.classLoader!!.getResourceAsStream(name)!!.bufferedReader().readLines()

    private fun tmax(city: String): Map<LocalDate, Double> =
        lines("$city.csv").drop(1).mapNotNull { line ->
            val (date, max) = line.split(",")
            max.toDoubleOrNull()?.let { LocalDate.parse(date) to it }
        }.toMap()

    @Test
    fun memesResultatsQuePython() {
        val expected = lines("climate_expected.csv").map { it.split(",") }.groupBy { it[0] to it[1] }
        for ((key, rows) in expected) {
            val (city, endText) = key
            val end = LocalDate.parse(endText)
            val all = tmax(city)
            val data = all.filterKeys { it <= end }
            val values = HashMap<String, Double>()
            fun add(name: String, series: Map<Int, Double?>, last: Int) {
                val trend = ClimateAnalysis.trend(series)
                val periods = ClimateAnalysis.periods(series, last)
                values["$name.slope"] = trend.slopePerDecade
                values["$name.half"] = trend.halfWidth95
                values["$name.clear"] = if (trend.verdict == ClimateAnalysis.Verdict.NETTE) 1.0 else 0.0
                values["$name.delta"] = periods.delta
                values["$name.deltaHalf"] = periods.halfWidth95
                values["$name.deltaClear"] = if (periods.verdict == ClimateAnalysis.Verdict.NETTE) 1.0 else 0.0
                values["$name.moving"] = ClimateAnalysis.movingAverage(series).getValue(last)!!
            }
            val windows = ClimateAnalysis.windowSeries(data, end)
            add("window", windows, end.year)
            add("annual", ClimateAnalysis.annualSeries(data, end), ClimateAnalysis.lastFullYear(end))
            values["tm30"] = ClimateAnalysis.timeMachine(windows, end, 30)!!
            values["normal"] = ClimateAnalysis.normal(all, end)!!
            for (row in rows) {
                assertEquals("$city $endText ${row[2]}", row[3].toDouble(), values.getValue(row[2]), 1e-6)
            }
        }
    }
}
