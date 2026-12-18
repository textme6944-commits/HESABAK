package com.example.hesabak

import java.time.LocalDate

enum class CalendarType { GREGORIAN, JALALI, HIJRI }

object DateConverter {
    fun parse(text: String, calendar: CalendarType): LocalDate? {
        return try {
            val parts = text.trim().split("-", "/")
            if (parts.size != 3) return null
            val y = parts[0].trim().toInt()
            val m = parts[1].trim().toInt()
            val d = parts[2].trim().toInt()
            when (calendar) {
                CalendarType.GREGORIAN -> {
                    if (m !in 1..12 || d !in 1..31) return null
                    LocalDate.of(y, m, d)
                }
                CalendarType.JALALI -> {
                    if (m !in 1..12 || d !in 1..31) return null
                    val (gy, gm, gd) = jalaliToGregorian(y, m, d)
                    LocalDate.of(gy, gm, gd)
                }
                CalendarType.HIJRI -> {
                    if (m !in 1..12 || d !in 1..30) return null
                    val (gy, gm, gd) = hijriToGregorian(y, m, d)
                    LocalDate.of(gy, gm, gd)
                }
            }
        } catch (e: Exception) { null }
    }

    fun format(date: LocalDate, calendar: CalendarType): String {
        return when (calendar) {
            CalendarType.GREGORIAN -> String.format("%04d-%02d-%02d", date.year, date.monthValue, date.dayOfMonth)
            CalendarType.JALALI -> {
                val (jy, jm, jd) = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
                String.format("%04d-%02d-%02d", jy, jm, jd)
            }
            CalendarType.HIJRI -> {
                val (hy, hm, hd) = gregorianToHijri(date.year, date.monthValue, date.dayOfMonth)
                String.format("%04d-%02d-%02d", hy, hm, hd)
            }
        }
    }

    fun formatHint(calendar: CalendarType): String = when (calendar) {
        CalendarType.GREGORIAN -> "YYYY-MM-DD میلادی"
        CalendarType.JALALI -> "YYYY-MM-DD شمسی"
        CalendarType.HIJRI -> "YYYY-MM-DD قمری"
    }

    fun currentYear(calendar: CalendarType): Int {
        val now = LocalDate.now()
        return when (calendar) {
            CalendarType.GREGORIAN -> now.year
            CalendarType.JALALI -> gregorianToJalali(now.year, now.monthValue, now.dayOfMonth).first
            CalendarType.HIJRI -> gregorianToHijri(now.year, now.monthValue, now.dayOfMonth).first
        }
    }

    fun getMonthName(month: Int, calendar: CalendarType): String = when (calendar) {
        CalendarType.JALALI -> listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")[month - 1]
        CalendarType.GREGORIAN -> listOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")[month - 1]
        CalendarType.HIJRI -> listOf("محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه")[month - 1]
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val g_d_m = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + g_d_m[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (jm <= 6) days % 31 else (days - 186) % 30
        return Triple(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy2 = jy + 1595
        var days = -355668 + 365 * jy2 + (jy2 / 33) * 8 + ((jy2 % 33) + 3) / 4 + jd + (if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        gy += (days - 1) / 365
        days = (days - 1) % 365
        var gd = days + 1
        val g_d_m = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gm = 0
        for (i in 1..12) {
            if (i == 12 || gd <= g_d_m[i]) {
                gm = i
                gd -= g_d_m[i - 1]
                if (gy % 4 == 0 && gm > 2) gd++
                break
            }
        }
        return Triple(gy, gm, gd)
    }

    fun gregorianToHijri(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        var y = gy
        var m = gm
        if (m < 3) { y -= 1; m += 12 }
        val a = y / 100
        val b = 2 - a + a / 4
        val jd = (365.25 * (y + 4716)).toInt() + (30.6001 * (m + 1)).toInt() + gd + b - 1524
        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val l2 = l - 10631 * n + 354
        val j = when {
            l2 in 1..354 -> 1
            l2 == 355 -> 2
            else -> ((l2 - 354) / 30) + 1
        }
        val hy = n * 30 + j - 30
        val hm = if (j <= 12) j else j - 12
        val hd = l2 - when { j <= 6 -> (j - 1) * 30; else -> 180 + (j - 7) * 29 }
        return Triple(hy, hm, hd)
    }

    fun hijriToGregorian(hy: Int, hm: Int, hd: Int): Triple<Int, Int, Int> {
        val jd = hd + (29.5 * (hm - 1)).toInt() + (hy - 1) * 354 + (3 + 11 * hy) / 30 + 1948440 - 385
        val a = jd + 32044
        val b = (4 * a + 3) / 146097
        val c = a - 146097 * b / 4
        val d = (4 * c + 3) / 1461
        val e = c - 1461 * d / 4
        val m = (5 * e + 2) / 153
        val gd = e - (153 * m + 2) / 5 + 1
        val gm = m + 3 - 12 * (m / 10)
        val gy = 100 * b + d - 4800 + m / 10
        return Triple(gy, gm, gd)
    }
}
