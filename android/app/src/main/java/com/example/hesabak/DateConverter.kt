package com.example.hesabak

import java.time.LocalDate

enum class CalendarType { GREGORIAN, JALALI, HIJRI }
enum class Currency { TOMAN, RIAL }

object DateConverter {

    fun parse(text: String, calendar: CalendarType): LocalDate? {
        return try {
            val parts = text.trim().split("-", "/")
            if (parts.size != 3) return null
            val y = parts[0].trim().toInt()
            val m = parts[1].trim().toInt()
            val d = parts[2].trim().toInt()
            fromComponents(y, m, d, calendar)
        } catch (e: Exception) { null }
    }

    fun format(date: LocalDate, calendar: CalendarType): String {
        val (y, m, d) = components(date, calendar)
        return String.format("%04d-%02d-%02d", y, m, d)
    }

    fun formatShort(date: LocalDate, calendar: CalendarType): String {
        val (y, m, d) = components(date, calendar)
        return String.format("%04d/%02d/%02d", y, m, d)
    }

    fun components(date: LocalDate, calendar: CalendarType): Triple<Int, Int, Int> {
        return when (calendar) {
            CalendarType.GREGORIAN -> Triple(date.year, date.monthValue, date.dayOfMonth)
            CalendarType.JALALI -> gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
            CalendarType.HIJRI -> gregorianToHijri(date.year, date.monthValue, date.dayOfMonth)
        }
    }

    fun currentYear(calendar: CalendarType): Int = components(LocalDate.now(), calendar).first

    fun fromComponents(year: Int, month: Int, day: Int, calendar: CalendarType): LocalDate? {
        return try {
            val clampedMonth = month.coerceIn(1, 12)
            val maxDay = getDaysInMonth(year, clampedMonth, calendar)
            val clampedDay = day.coerceIn(1, maxDay)
            when (calendar) {
                CalendarType.GREGORIAN -> LocalDate.of(year, clampedMonth, clampedDay)
                CalendarType.JALALI -> {
                    val (gy, gm, gd) = jalaliToGregorian(year, clampedMonth, clampedDay)
                    LocalDate.of(gy, gm, gd)
                }
                CalendarType.HIJRI -> {
                    val (gy, gm, gd) = hijriToGregorian(year, clampedMonth, clampedDay)
                    LocalDate.of(gy, gm, gd)
                }
            }
        } catch (e: Exception) { null }
    }

    fun getDaysInMonth(year: Int, month: Int, calendar: CalendarType): Int {
        return when (calendar) {
            CalendarType.GREGORIAN -> try {
                java.time.YearMonth.of(year, month.coerceIn(1, 12)).lengthOfMonth()
            } catch (e: Exception) { 30 }
            CalendarType.JALALI -> when {
                month <= 6 -> 31
                month <= 11 -> 30
                else -> if (isJalaliLeap(year)) 30 else 29
            }
            CalendarType.HIJRI -> when {
                month % 2 == 1 -> 30
                month == 12 && isHijriLeap(year) -> 30
                else -> 29
            }
        }
    }

    private fun isJalaliLeap(year: Int): Boolean {
        val r = year % 33
        return r in listOf(1, 5, 9, 13, 17, 22, 26, 30)
    }

    private fun isHijriLeap(year: Int): Boolean {
        val r = year % 30
        return r in listOf(2, 5, 7, 10, 13, 16, 18, 21, 24, 26, 29)
    }

    fun getMonthName(month: Int, calendar: CalendarType): String {
        val m = month.coerceIn(1, 12)
        return when (calendar) {
            CalendarType.JALALI -> listOf(
                "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
                "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
            )[m - 1]
            CalendarType.GREGORIAN -> listOf(
                "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
                "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
            )[m - 1]
            CalendarType.HIJRI -> listOf(
                "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی",
                "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان",
                "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه"
            )[m - 1]
        }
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
        var days = -355668 + 365 * jy2 + (jy2 / 33) * 8 + ((jy2 % 33) + 3) / 4 + jd +
                (if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186)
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

    // الگوریتم صحیح تقویم هجری قمری (جدولی / کویتی)
    fun gregorianToHijri(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        var y = gy
        var m = gm
        if (m < 3) { y -= 1; m += 12 }
        val a = y / 100
        val b = 2 - a + a / 4
        val jd = (365.25 * (y + 4716)).toInt() + (30.6001 * (m + 1)).toInt() + gd + b - 1524

        // مبدأ تقویم هجری: ۱ محرم ۱ هجری = JD 1948440
        val daysSinceEpoch = jd - 1948440L

        // سال هجری بر اساس چرخه ۳۰ ساله (۱۱ سال کبیسه)
        val year = ((30L * daysSinceEpoch + 10646L) / 10631L).toInt()

        // اولین روز سال هجری (JD)
        val firstDayOfYear = 1948440L + 354L * (year - 1) + (3L + 11L * year) / 30L

        var daysIntoYear = (jd - firstDayOfYear).toInt()
        if (daysIntoYear < 0) daysIntoYear = 0

        val leap = isHijriLeap(year)
        var month = 1
        while (month <= 12) {
            val monthLen = when {
                month % 2 == 1 -> 30
                month == 12 && leap -> 30
                else -> 29
            }
            if (daysIntoYear < monthLen) break
            daysIntoYear -= monthLen
            month++
        }
        val day = daysIntoYear + 1
        return Triple(year, month.coerceIn(1, 12), day.coerceIn(1, 30))
    }

    fun hijriToGregorian(hy: Int, hm: Int, hd: Int): Triple<Int, Int, Int> {
        val firstDayOfYear = 1948440L + 354L * (hy - 1) + (3L + 11L * hy) / 30L
        var daysIntoYear = (hd - 1)
        val leap = isHijriLeap(hy)
        for (month in 1 until hm) {
            daysIntoYear += when {
                month % 2 == 1 -> 30
                month == 12 && leap -> 30
                else -> 29
            }
        }
        val jd = (firstDayOfYear + daysIntoYear).toInt()

        // تبدیل JD به میلادی
        var l = jd + 68569
        val n = (4 * l) / 146097
        l = l - (146097 * n + 3) / 4
        val i = (4000 * (l + 1)) / 1461001
        l = l - (1461 * i) / 4 + 31
        val j = (80 * l) / 2447
        val day = l - (2447 * j) / 80
        l = j / 11
        val month = j + 2 - 12 * l
        val year = 100 * (n - 49) + i + l
        return Triple(year, month, day)
    }
}

fun displayAmount(tomanAmount: Long, currency: Currency): Long =
    if (currency == Currency.RIAL) tomanAmount * 10 else tomanAmount

fun toToman(input: Long, currency: Currency): Long =
    if (currency == Currency.RIAL) input / 10 else input

fun currencyLabel(currency: Currency): String =
    if (currency == Currency.RIAL) "ریال" else "تومان"

fun formatMoney(amount: Long): String =
    String.format("%,d", amount).replace(",", "،")
