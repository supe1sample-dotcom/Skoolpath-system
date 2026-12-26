package com.example.ui.screens

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal class SchoolClock(zoneId: String, now: Date = Date()) {
    private val zone = TimeZone.getTimeZone(zoneId)
    private fun format(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = zone
        isLenient = false
    }
    private val parser = format("yyyy-MM-dd'T'HH:mm:ssXXX")
    private val clock = format("hh:mm a")
    private val key = format("yyyy-MM-dd")
    private val shortDate = format("dd MMM")
    private val today = key.format(now)
    private val yesterday = key.format(Calendar.getInstance(zone).apply {
        time = now
        add(Calendar.DAY_OF_MONTH, -1)
    }.time)

    private fun parse(raw: String) = runCatching {
        parser.parse(raw.replace(Regex("[.][0-9]+"), ""))
    }.getOrNull()

    fun time(raw: String) = parse(raw)?.let(clock::format)
        ?: raw.takeIf { it.matches(Regex("(0[1-9]|1[0-2]):[0-5][0-9] [AP]M")) } ?: "--"

    fun group(raw: String) = when (parse(raw)?.let(key::format)) {
        today -> "Today"
        yesterday -> "Yesterday"
        else -> "Older"
    }

    fun date(raw: String): String {
        val instant = parse(raw) ?: return "--"
        return when (key.format(instant)) {
            today -> "Today"
            yesterday -> "Yesterday · " + shortDate.format(instant)
            else -> if (key.format(instant).take(4) == today.take(4)) shortDate.format(instant)
                    else format("dd MMM yyyy").format(instant)
        }
    }
}

internal fun displayBus(raw: String): String {
    val value = raw.trim()
    val digits = value.replace(Regex("(?i)^bus[ -]*"), "")
    return when {
        value.isBlank() -> "--"
        digits.isNotEmpty() && digits.all { it.isDigit() } -> "BUS-" + digits.padStart(2, '0')
        else -> value
    }
}
