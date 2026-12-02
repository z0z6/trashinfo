package com.segrego.odpady.core

import java.time.LocalDate

/**
 * Prosty tekstowy zapis harmonogramu (dane wbudowane / kopia zapasowa):
 *
 *   # komentarz
 *   year=2026
 *   building=SINGLE_FAMILY
 *   1|14,28|13,27|7,21|9|16|9,23|30*
 *
 * Kolumny po numerze miesiąca w kolejności [ScheduleTableParser.COLUMN_ORDER].
 * „*” – gwiazdka z oryginału, „-” – brak odbioru.
 */
object BundledFormat {

    fun parse(text: String): ParsedSchedule {
        var year = 0
        var building: BuildingType? = null
        val pickups = mutableListOf<Pickup>()
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            when {
                line.startsWith("year=") -> year = line.substringAfter("=").trim().toInt()
                line.startsWith("building=") -> building = BuildingType.fromName(line.substringAfter("=").trim())
                else -> {
                    val parts = line.split("|")
                    val month = parts[0].trim().toInt()
                    parts.drop(1).forEachIndexed { i, cell ->
                        val type = ScheduleTableParser.COLUMN_ORDER.getOrNull(i) ?: return@forEachIndexed
                        cell.split(",").map { it.trim() }.filter { it.isNotEmpty() && it != "-" }.forEach { token ->
                            val starred = token.endsWith("*")
                            val day = token.trimEnd('*').toInt()
                            val effectiveType =
                                if (type == WasteType.BIO_GREEN && starred && building != BuildingType.NON_RESIDENTIAL)
                                    WasteType.CHRISTMAS_TREE else type
                            pickups += Pickup(
                                LocalDate.of(year, month, day),
                                effectiveType,
                                starred && effectiveType != WasteType.CHRISTMAS_TREE
                            )
                        }
                    }
                }
            }
        }
        val b = building ?: error("Brak pola building=")
        require(year > 0) { "Brak pola year=" }
        return ParsedSchedule(year, b, pickups.sortedWith(compareBy({ it.date }, { it.type.ordinal })))
    }

    fun write(schedule: ParsedSchedule): String = buildString {
        appendLine("year=${schedule.year}")
        appendLine("building=${schedule.building.name}")
        for (month in 1..12) {
            val inMonth = schedule.pickups.filter { it.date.monthValue == month }
            if (inMonth.isEmpty()) continue
            append(month)
            for (type in ScheduleTableParser.COLUMN_ORDER) {
                val cells = inMonth.filter {
                    it.type == type || (type == WasteType.BIO_GREEN && it.type == WasteType.CHRISTMAS_TREE)
                }
                append('|')
                if (cells.isEmpty()) append('-') else append(cells.joinToString(",") {
                    val star = it.starred || it.type == WasteType.CHRISTMAS_TREE
                    "${it.date.dayOfMonth}${if (star) "*" else ""}"
                })
            }
            appendLine()
        }
    }
}
