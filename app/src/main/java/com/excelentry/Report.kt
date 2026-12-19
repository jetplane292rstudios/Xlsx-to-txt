package com.excelentry

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

class Meta(
    val name: String, val email: String, val mobile: String, val userId: String,
    val date: LocalDate, val start: LocalTime, val end: LocalTime,
    val generated: LocalTime?, val reward: String
)

fun fmtDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US))

fun fmtTime(t: LocalTime): String = String.format(
    Locale.US, "%02d:%02d:%02d %s", if (t.hour % 12 == 0) 12 else t.hour % 12,
    t.minute, t.second, if (t.hour < 12) "am" else "pm"
)

/** Accepts 10:30, 10:30:15, 10:30 pm, 10:30:15 PM. Without am/pm it is 24-hour. */
fun parseTime(s: String): LocalTime? {
    val m = Regex("""^\s*(\d{1,2}):(\d{2})(?::(\d{2}))?\s*([ap])?\.?m?\.?\s*$""", RegexOption.IGNORE_CASE)
        .find(s) ?: return null
    var h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    val sec = m.groupValues[3].ifEmpty { "0" }.toInt()
    val ap = m.groupValues[4].lowercase()
    if (ap.isNotEmpty()) {
        if (h !in 1..12) return null
        h = h % 12 + if (ap == "p") 12 else 0
    }
    return if (h in 0..23 && min in 0..59 && sec in 0..59) LocalTime.of(h, min, sec) else null
}

fun dateFromName(name: String): LocalDate? {
    fun make(y: String, m: String, d: String) =
        runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull()
    return Regex("""(?<!\d)(\d{4})[-_. /](\d{1,2})[-_. /](\d{1,2})(?!\d)""").find(name)
        ?.let { make(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
        ?: Regex("""(?<!\d)(\d{1,2})[-_. /](\d{1,2})[-_. /](\d{4})(?!\d)""").find(name)
            ?.let { make(it.groupValues[3], it.groupValues[2], it.groupValues[1]) }
        ?: Regex("""(?<!\d)(20\d{2})(\d{2})(\d{2})(?!\d)""").find(name)
            ?.let { make(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
        ?: Regex("""(?<!\d)(\d{2})(\d{2})(20\d{2})(?!\d)""").find(name)
            ?.let { make(it.groupValues[3], it.groupValues[2], it.groupValues[1]) }
}

private fun center(s: String, w: Int): String {
    val pad = (w - s.length).coerceAtLeast(0)
    return " ".repeat(pad / 2) + s + " ".repeat(pad - pad / 2)
}

private fun box(title: String) = listOf(
    "  ┌" + "─".repeat(56) + "┐", "  │" + center(title, 56) + "│", "  └" + "─".repeat(56) + "┘"
)

private fun f(label: String, v: String) = "  " + label.padEnd(22) + ": " + v

fun buildReport(m: Meta, entries: String, n: Int): String {
    val eq = "=".repeat(60)
    val star = "*".repeat(60)
    val dash = "-".repeat(60)
    var secs = m.end.toSecondOfDay() - m.start.toSecondOfDay()
    if (secs < 0) secs += 86400
    val total = String.format(Locale.US, "%02d:%02d:%02d", secs / 3600, secs % 3600 / 60, secs % 60)
    val generated = m.generated ?: m.end.plusSeconds(Random.nextLong(0, 301))
    val day = fmtDate(m.date)

    val head = mutableListOf("", eq, center("★  WORKDEN  —  OFFICIAL TASK REPORT  ★", 60), eq,
        center("www.workden.online  |  support@workden.online", 60), star, "")
    head += box("USER DETAILS")
    head += listOf(f("Full Name", m.name), f("Email Address", m.email),
        f("Mobile Number", m.mobile), f("User ID", m.userId), "", dash, "")
    head += box("TASK DETAILS")
    head += listOf(f("Task Name", "Data Entry"), f("Start Time", "$day, ${fmtTime(m.start)}"),
        f("End Time", "$day, ${fmtTime(m.end)}"), f("Total Time Taken", total), "", dash, "")
    head += box("PERFORMANCE SUMMARY")
    head += listOf(f("Items Completed", "$n / $n"), f("Completion Rate", "100%"),
        f("Reward Amount", m.reward), f("Status", "SUBMITTED FOR REVIEW"), "", star, "")
    head += box("ENTRY DATA")
    head += ""

    val foot = listOf(star, center("— END OF OFFICIAL REPORT —", 60),
        center("WorkDen  |  Work From Home Platform", 60), eq,
        center("Generated: $day, ${fmtTime(generated)}", 60), eq, "",
        "  NOTE: Upload this file to Google Drive and share the",
        "  link via Menu (☰) → \"Submit Your Work\" for approval.", eq)
    return head.joinToString("\n") + "\n" + entries.trimEnd('\n') + "\n\n\n" + foot.joinToString("\n") + "\n"
}
