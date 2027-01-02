package com.ezanalarm.app

import java.util.Calendar
import kotlin.math.*

data class DailyTimes(
    val imsak: Pair<Int, Int>,
    val gunes: Pair<Int, Int>,
    val ogle: Pair<Int, Int>,
    val ikindi: Pair<Int, Int>,
    val aksam: Pair<Int, Int>,
    val yatsi: Pair<Int, Int>
) {
    fun list() = listOf(
        "İmsak" to imsak,
        "Güneş" to gunes,
        "Öğle" to ogle,
        "İkindi" to ikindi,
        "Akşam" to aksam,
        "Yatsı" to yatsi
    )
}

object PrayerTimes {
    private const val TZ = 3.0

    fun calculate(cal: Calendar, lat: Double, lon: Double): DailyTimes {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val jd = julianDate(year, month, day) - lon / (15.0 * 24.0)
        val d = jd - 2451545.0

        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        val eqT = q / 15.0 - fixHour(ra)

        val noon = 12.0 + TZ - lon / 15.0 - eqT
        val imsak = noon - hourAngle(18.0, lat, decl)
        val gunes = noon - hourAngle(0.833, lat, decl)
        val ogle = noon + 5.0 / 60.0
        val ikindi = noon + asrHourAngle(1.0, lat, decl) + 4.0 / 60.0
        val aksam = noon + hourAngle(0.833, lat, decl) + 7.0 / 60.0
        val yatsi = noon + hourAngle(17.0, lat, decl) + 2.0 / 60.0

        return DailyTimes(
            toHM(imsak),
            toHM(gunes - 7.0 / 60.0),
            toHM(ogle),
            toHM(ikindi),
            toHM(aksam),
            toHM(yatsi)
        )
    }

    private fun hourAngle(angle: Double, lat: Double, decl: Double): Double {
        val cosH = (-sinDeg(angle) - sinDeg(lat) * sinDeg(decl)) / (cosDeg(lat) * cosDeg(decl))
        return acosDeg(cosH.coerceIn(-1.0, 1.0)) / 15.0
    }

    private fun asrHourAngle(shadow: Double, lat: Double, decl: Double): Double {
        val angle = -atanDeg(1.0 / (shadow + tanDeg(abs(lat - decl))))
        return hourAngle(angle, lat, decl)
    }

    private fun toHM(hours: Double): Pair<Int, Int> {
        val total = (fixHour(hours) * 60.0).roundToInt() % 1440
        return (total / 60) to (total % 60)
    }

    private fun julianDate(y: Int, m: Int, d: Int): Double {
        var yr = y
        var mo = m
        if (mo <= 2) { yr -= 1; mo += 12 }
        val a = floor(yr / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (yr + 4716)) + floor(30.6001 * (mo + 1)) + d + b - 1524.5
    }

    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
    private fun tanDeg(d: Double) = tan(Math.toRadians(d))
    private fun asinDeg(x: Double) = Math.toDegrees(asin(x))
    private fun acosDeg(x: Double) = Math.toDegrees(acos(x))
    private fun atanDeg(x: Double) = Math.toDegrees(atan(x))
    private fun atan2Deg(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun fixAngle(a: Double) = (a - 360.0 * floor(a / 360.0))
    private fun fixHour(h: Double) = (h - 24.0 * floor(h / 24.0))
}
