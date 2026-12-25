package com.shike.app.core.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor

data class SolarTermInfo(
    val index: Int,
    val name: String,
    val date: LocalDate,
    val poeticLine: String,
)

/**
 * 100% offline Chinese 24 Solar Terms & Lunar Calendar helper.
 * Uses standard astronomical approximation for 24 Solar Terms (accurate within 0-1 day across 1901-2099)
 * and a compact lookup table for Chinese Lunar dates (2000-2050).
 */
object SolarTermCalendar {

    private val termNames = arrayOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分",
        "清明", "谷雨", "立夏", "小满", "芒种", "夏至",
        "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
        "寒露", "霜降", "立冬", "小雪", "大雪", "冬至",
    )

    private val termPoetics = arrayOf(
        "梅花初绽，岁暮微寒",
        "大寒岁尾，静候春归",
        "东风解冻，万物始新",
        "好雨知时，草木萌动",
        "春雷始鸣，蛰虫苏醒",
        "昼夜平分，春色正好",
        "气清景明，踏青怀远",
        "雨生百谷，暮春清和",
        "万物繁茂，初夏清风",
        "将满未满，恰是好时节",
        "忙种有收，仲夏蝉鸣",
        "日长至极，绿荫浓处",
        "温风初至，夏夜听荷",
        "盛夏灼灼，心静自凉",
        "一叶知秋，凉风有信",
        "暑气渐止，天高云淡",
        "蒹葭苍苍，白露为霜",
        "秋色平分，桂子飘香",
        "露寒草木，登高望远",
        "霜叶红于二月花",
        "水始冰，藏冬养晦",
        "寒气初凝，围炉可待",
        "仲冬大雪，天地清寂",
        "冬至阳生，昼渐长矣",
    )

    // 21st-century (2000-2099) C-constants for the 24 solar terms (壽星公式: [Y*D + C] - L)
    private val c21 = doubleArrayOf(
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646,
        4.81, 20.1, 5.52, 21.04, 5.678, 21.37,
        7.108, 22.83, 7.5, 23.13, 7.646, 23.042,
        8.318, 23.438, 7.438, 22.36, 7.18, 21.94,
    )

    // 20th-century (1900-1999) C-constants
    private val c20 = doubleArrayOf(
        6.11, 20.84, 4.6295, 19.4599, 6.3826, 21.4155,
        5.59, 20.888, 6.318, 21.86, 6.5, 22.20,
        7.928, 23.65, 8.35, 23.95, 8.44, 23.822,
        9.098, 24.218, 8.218, 23.08, 7.9, 22.60,
    )

    // Known 1-day exceptions for 21st century ShouXing formula
    private val exceptions: Map<Pair<Int, Int>, Int> = mapOf(
        (2019 to 0) to -1, (2082 to 1) to 1,
        (2026 to 3) to -1, (2084 to 5) to 1,
        (2008 to 8) to 1, (2016 to 12) to 1,
        (2002 to 14) to 1, (2027 to 16) to 1,
        (2042 to 17) to 1, (2089 to 20) to 1,
        (2021 to 23) to -1,
    )

    fun allTermsForYear(year: Int): List<SolarTermInfo> {
        val cTable = if (year >= 2000) c21 else c20
        val y = year % 100
        return (0 until 24).map { idx ->
            val month = (idx / 2) + 1
            val leapAdj = if (idx < 4) (y - 1) / 4 else y / 4
            var day = floor(y * 0.2422 + cTable[idx]).toInt() - leapAdj
            day += exceptions[year to idx] ?: 0
            // Special correction for year 2000
            if (year == 2000 && idx < 4) day += 1
            val safeDay = day.coerceIn(1, LocalDate.of(year, month, 1).lengthOfMonth())
            SolarTermInfo(
                index = idx,
                name = termNames[idx],
                date = LocalDate.of(year, month, safeDay),
                poeticLine = termPoetics[idx],
            )
        }
    }

    /**
     * Returns the exact Solar Term if [date] falls on one, else null.
     */
    fun exactSolarTermOn(date: LocalDate): SolarTermInfo? {
        return allTermsForYear(date.year).firstOrNull { it.date == date }
    }

    /**
     * Returns the nearest current/upcoming solar term caption for header display.
     */
    fun headerSolarTermCaption(date: LocalDate): String {
        val exact = exactSolarTermOn(date)
        if (exact != null) {
            return "${exact.name} · ${exact.poeticLine}"
        }
        val terms = allTermsForYear(date.year) + allTermsForYear(date.year + 1).take(2)
        val current = terms.lastOrNull { !it.date.isAfter(date) }
            ?: allTermsForYear(date.year - 1).last()
        val next = terms.firstOrNull { it.date.isAfter(date) }
        val daysToNext = next?.let { ChronoUnit.DAYS.between(date, it.date) }
        return if (next != null && daysToNext != null && daysToNext <= 7) {
            "${current.name} · 距${next.name}还有 ${daysToNext} 天"
        } else {
            "${current.name} · ${current.poeticLine}"
        }
    }

    /**
     * Returns the season key: SPRING | SUMMER | AUTUMN | WINTER.
     */
    fun seasonOf(date: LocalDate): String = when (date.monthValue) {
        3, 4, 5 -> "SPRING"
        6, 7, 8 -> "SUMMER"
        9, 10, 11 -> "AUTUMN"
        else -> "WINTER"
    }

    fun allTermNames(): List<String> = termNames.toList()

    // Compact Chinese Lunar year data (2000-2050):
    // bit 0..3: leap month (0 if none), bit 4..15: month lengths (1=30d, 0=29d) from month 12..1, bit 16: leap month length
    private val lunarInfo2000To2050 = intArrayOf(
        0x0c960, 0x0d4a8, 0x0d4a0, 0x0da50, 0x05aa8, 0x056a0, 0x0aad8, 0x025d0, 0x092d0, 0x0c958, // 2000-2009
        0x0a950, 0x0b4a0, 0x0b550, 0x0b550, 0x055a8, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, // 2050
    )

    private val lunarBaseDate = LocalDate.of(2000, 2, 5) // 2000年正月初一
    private val lunarMonthNames = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")
    private val lunarDayTens = arrayOf("初", "十", "廿", "三")
    private val lunarDayOnes = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
    private val heavenlyStems = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val earthlyBranches = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

    private fun lunarYearDays(idx: Int): Int {
        val info = lunarInfo2000To2050[idx]
        var sum = 348
        var mask = 0x8000
        while (mask > 0x8) {
            if ((info and mask) != 0) sum += 1
            mask = mask shr 1
        }
        val leapMonth = info and 0xf
        if (leapMonth > 0) {
            sum += if ((info and 0x10000) != 0) 30 else 29
        }
        return sum
    }

    private fun lunarMonthDays(idx: Int, month: Int): Int {
        val info = lunarInfo2000To2050[idx]
        return if ((info and (0x10000 shr month)) != 0) 30 else 29
    }

    private fun lunarLeapDays(idx: Int): Int {
        val info = lunarInfo2000To2050[idx]
        if ((info and 0xf) == 0) return 0
        return if ((info and 0x10000) != 0) 30 else 29
    }

    /**
     * Returns formatted Chinese lunar date, e.g., "丙午年冬月初七" (2000-2050), or null outside range.
     */
    fun lunarDateLabel(date: LocalDate): String? {
        var offset = ChronoUnit.DAYS.between(lunarBaseDate, date).toInt()
        if (offset < 0) return null

        var yearIdx = 0
        while (yearIdx < lunarInfo2000To2050.size) {
            val days = lunarYearDays(yearIdx)
            if (offset < days) break
            offset -= days
            yearIdx++
        }
        if (yearIdx >= lunarInfo2000To2050.size) return null

        val lunarYear = 2000 + yearIdx
        val leapMonth = lunarInfo2000To2050[yearIdx] and 0xf
        var isLeap = false
        var month = 1
        while (month <= 12) {
            val days = if (isLeap) lunarLeapDays(yearIdx) else lunarMonthDays(yearIdx, month)
            if (offset < days) break
            offset -= days
            if (leapMonth > 0 && month == leapMonth && !isLeap) {
                isLeap = true
            } else {
                if (isLeap) isLeap = false
                month++
            }
        }
        val day = offset + 1
        val stem = heavenlyStems[(lunarYear - 4).mod(10)]
        val branch = earthlyBranches[(lunarYear - 4).mod(12)]
        val monthStr = (if (isLeap) "闰" else "") + lunarMonthNames[(month - 1).coerceIn(0, 11)] + "月"
        val dayStr = when (day) {
            10 -> "初十"
            20 -> "二十"
            30 -> "三十"
            else -> lunarDayTens[(day - 1) / 10] + lunarDayOnes[(day - 1) % 10]
        }
        return "${stem}${branch}年$monthStr$dayStr"
    }
}
