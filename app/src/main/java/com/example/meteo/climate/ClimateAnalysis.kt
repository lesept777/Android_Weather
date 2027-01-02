package com.example.meteo.climate

import java.time.LocalDate
import java.time.Year
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Calculs climatiques de GEOMIA, sans dépendance à Android.
 * Mêmes règles que le prototype skypulse_climat.py ; l'entrée est la
 * température maximale par jour (°C), ERA5-Land.
 */
object ClimateAnalysis {
    const val FIRST_YEAR = 1950
    const val WINDOW = 31          // fenêtre glissante, en jours
    const val NORMAL_DAYS = 15     // normale du jour : ±7 jours
    const val MOVING_YEARS = 10
    private const val LAG = 3      // Newey-West
    private const val Z95 = 1.96

    enum class Verdict { NETTE, PEU_NETTE, INSUFFISANTE }

    /** y = intercept + slopePerDecade / 10 * (année - meanYear) */
    data class Trend(
        val verdict: Verdict, val years: Int,
        val slopePerDecade: Double = Double.NaN, val halfWidth95: Double = Double.NaN,
        val intercept: Double = Double.NaN, val meanYear: Double = Double.NaN,
    )

    data class Periods(
        val verdict: Verdict, val lastYear: Int,
        val oldMean: Double = Double.NaN, val newMean: Double = Double.NaN,
        val delta: Double = Double.NaN, val halfWidth95: Double = Double.NaN,
    )

    /** `length` jours finissant à `monthDayOf` (reporté sur `year`), 29 février ignoré. */
    fun windowDates(year: Int, month: Int, day: Int, length: Int = WINDOW): List<LocalDate> {
        var d = LocalDate.of(year, month, if (month == 2 && day == 29) 28 else day)
        val days = ArrayList<LocalDate>(length)
        while (days.size < length) {
            if (!(d.monthValue == 2 && d.dayOfMonth == 29)) days.add(d)
            d = d.minusDays(1)
        }
        return days
    }

    private fun meanOf(tmax: Map<LocalDate, Double>, days: List<LocalDate>, maxMissing: Int = 0): Double? {
        val values = days.mapNotNull { tmax[it] }
        return if (values.isEmpty() || days.size - values.size > maxMissing) null else values.average()
    }

    /** Une valeur par année (année de fin de fenêtre) ; null si la fenêtre est incomplète. */
    fun windowSeries(tmax: Map<LocalDate, Double>, end: LocalDate): Map<Int, Double?> {
        val series = LinkedHashMap<Int, Double?>()
        for (year in FIRST_YEAR..end.year) {
            val days = windowDates(year, end.monthValue, end.dayOfMonth)
            // la première fenêtre peut commencer avant le début des données
            if (year == FIRST_YEAR && days.last().year < FIRST_YEAR) continue
            series[year] = meanOf(tmax, days)
        }
        return series
    }

    fun lastFullYear(end: LocalDate): Int =
        if (end.monthValue == 12 && end.dayOfMonth == 31) end.year else end.year - 1

    /** Années civiles complètes (7 jours manquants au plus). */
    fun annualSeries(tmax: Map<LocalDate, Double>, end: LocalDate): Map<Int, Double?> =
        (FIRST_YEAR..lastFullYear(end)).associateWith { year ->
            val days = (1..Year.of(year).length()).map { LocalDate.ofYearDay(year, it) }
            meanOf(tmax, days, maxMissing = 7)
        }

    /** Année courante et les neuf précédentes. */
    fun movingAverage(series: Map<Int, Double?>): Map<Int, Double?> =
        series.keys.associateWith { year ->
            val values = (year - MOVING_YEARS + 1..year).mapNotNull { series[it] }
            if (values.size == MOVING_YEARS) values.average() else null
        }

    private class Fit(val intercept: Double, val slope: Double, val slopeError: Double)

    /** Moindres carrés, erreur-type de la pente selon Newey-West (poids de Bartlett). */
    private fun olsHac(x: DoubleArray, y: DoubleArray): Fit {
        val n = x.size
        val mx = x.average()
        val my = y.average()
        var sxx = 0.0
        var sxy = 0.0
        for (i in 0 until n) {
            sxx += (x[i] - mx) * (x[i] - mx)
            sxy += (x[i] - mx) * (y[i] - my)
        }
        val slope = sxy / sxx
        val intercept = my - slope * mx
        val u = DoubleArray(n) { (x[it] - mx) * (y[it] - intercept - slope * x[it]) }
        var meat = u.sumOf { it * it }
        for (lag in 1..LAG) {
            var g = 0.0
            for (i in lag until n) g += u[i] * u[i - lag]
            meat += (1.0 - lag.toDouble() / (LAG + 1)) * 2 * g
        }
        return Fit(intercept, slope, sqrt(meat) / sxx)
    }

    private fun verdict(estimate: Double, half: Double) =
        if (abs(estimate) > half) Verdict.NETTE else Verdict.PEU_NETTE

    /**
     * Pente par décennie et demi-largeur à 95 % d’une courbe tracée (année, valeur) ;
     * null sous 5 points ou si la tendance n’est pas nette.
     */
    fun tendanceNette(points: List<Pair<Double, Double>>): Pair<Double, Double>? {
        val n = points.size
        if (n < 5) return null
        val x = DoubleArray(n) { points[it].first }
        val y = DoubleArray(n) { points[it].second }
        val mx = x.average()
        val centre = DoubleArray(n) { x[it] - mx }
        val pente: Double
        val demi: Double
        if (n >= 30) {    // même méthode que les températures
            val fit = olsHac(centre, y)
            pente = fit.slope
            demi = Z95 * fit.slopeError
        } else {    // peu de points : moindres carrés et loi de Student
            val sxx = centre.sumOf { it * it }
            val my = y.average()
            pente = centre.indices.sumOf { centre[it] * (y[it] - my) } / sxx
            val residus = centre.indices.sumOf { val e = y[it] - my - pente * centre[it]; e * e }
            demi = STUDENT[n - 5] * kotlin.math.sqrt(residus / (n - 2) / sxx)
        }
        return if (abs(pente) > demi + 1e-12) pente * 10 to demi * 10 else null
    }

    // quantiles à 97,5 % pour 3 à 27 degrés de liberté (5 à 29 points)
    private val STUDENT = doubleArrayOf(3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228, 2.201, 2.179,
        2.160, 2.145, 2.131, 2.120, 2.110, 2.101, 2.093, 2.086, 2.080, 2.074, 2.069, 2.064, 2.060, 2.056, 2.052)

    fun trend(series: Map<Int, Double?>): Trend {
        val years = series.keys.filter { series[it] != null }.sorted()
        if (years.size < 30 || years.size < 0.9 * series.size) {
            return Trend(Verdict.INSUFFISANTE, years.size)
        }
        val meanYear = years.average()
        val x = DoubleArray(years.size) { years[it] - meanYear }
        val y = DoubleArray(years.size) { series.getValue(years[it])!! }
        val fit = olsHac(x, y)
        val slope = fit.slope * 10
        val half = Z95 * fit.slopeError * 10
        return Trend(verdict(slope, half), years.size, slope, half, fit.intercept, meanYear)
    }

    /** Les 30 années finissant à `lastYear` contre les 30 précédentes. */
    fun periods(series: Map<Int, Double?>, lastYear: Int): Periods {
        val old = (lastYear - 59..lastYear - 30).mapNotNull { series[it] }
        val new = (lastYear - 29..lastYear).mapNotNull { series[it] }
        if (minOf(old.size, new.size) < 27) return Periods(Verdict.INSUFFISANTE, lastYear)
        val x = DoubleArray(old.size + new.size) { if (it < old.size) 0.0 else 1.0 }
        val fit = olsHac(x, (old + new).toDoubleArray())
        val half = Z95 * fit.slopeError
        return Periods(verdict(fit.slope, half), lastYear, old.average(), new.average(), fit.slope, half)
    }

    /** Écart météo entre l'année de `end` et `yearsBack` ans plus tôt. */
    fun timeMachine(windows: Map<Int, Double?>, end: LocalDate, yearsBack: Int): Double? {
        val now = windows[end.year] ?: return null
        val before = windows[end.year - yearsBack] ?: return null
        return now - before
    }

    /** Maximale normale 1991-2020 autour de cette date (±7 jours). */
    fun normal(tmax: Map<LocalDate, Double>, date: LocalDate): Double? {
        val day = if (date.monthValue == 2 && date.dayOfMonth == 29) 28 else date.dayOfMonth
        val values = (1991..2020).flatMap { year ->
            val centre = LocalDate.of(year, date.monthValue, day)
            var later = centre.plusDays(7)
            if (Year.isLeap(year.toLong())) {
                val feb29 = LocalDate.of(year, 2, 29)
                if (centre <= feb29 && feb29 <= later) later = later.plusDays(1)
            }
            windowDates(later.year, later.monthValue, later.dayOfMonth, NORMAL_DAYS).mapNotNull { tmax[it] }
        }
        return if (values.isEmpty()) null else values.average()
    }
}
