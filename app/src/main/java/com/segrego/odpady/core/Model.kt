package com.segrego.odpady.core

import java.time.LocalDate

/** Frakcje odpadów występujące w harmonogramach Ostrołęki. */
enum class WasteType(val label: String, val shortLabel: String, val container: String) {
    MIXED("Odpady zmieszane", "Zmieszane", "pojemnik czarny"),
    ASH("Popiół", "Popiół", "worek szary – po zgłoszeniu"),
    PLASTIC_METAL("Tworzywa sztuczne i metale", "Plastik i metal", "pojemnik żółty"),
    PAPER("Papier", "Papier", "pojemnik niebieski"),
    GLASS("Szkło", "Szkło", "pojemnik zielony"),
    BIO_KITCHEN("Bio – odpady kuchenne", "Bio kuchenne", "pojemnik brązowy"),
    BIO_GREEN("Bio – odpady zielone", "Zielone", "części roślin z ogrodów"),
    CHRISTMAS_TREE("Choinki", "Choinki", "wystaw przy posesji");

    companion object {
        fun fromName(name: String): WasteType? = entries.firstOrNull { it.name == name }
    }
}

/** Rodzaj zabudowy – w Ostrołęce to on (a nie ulica) decyduje o harmonogramie. */
enum class BuildingType(val label: String, val shortLabel: String, val description: String) {
    SINGLE_FAMILY(
        "Zabudowa jednorodzinna", "Jednorodzinna",
        "Dom jednorodzinny, bliźniak, szeregowiec"
    ),
    MULTI_FAMILY(
        "Zabudowa wielorodzinna", "Wielorodzinna",
        "Blok, kamienica, budynek z altaną śmietnikową"
    ),
    NON_RESIDENTIAL(
        "Nieruchomość niezamieszkała", "Niezamieszkała",
        "Firma, sklep, biuro, instytucja"
    );

    companion object {
        fun fromName(name: String): BuildingType? = entries.firstOrNull { it.name == name }
    }
}

/** Częstotliwość odbioru dla nieruchomości niezamieszkałych (wg deklaracji). */
enum class Frequency(val label: String) {
    TWICE_A_MONTH("2 razy w miesiącu"),
    FOUR_TIMES_A_MONTH("4 razy w miesiącu");

    companion object {
        fun fromName(name: String): Frequency? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Pojedynczy termin odbioru.
 * [starred] – w harmonogramie dla nieruchomości niezamieszkałych gwiazdka oznacza
 * termin obowiązujący także przy deklaracji „2 razy w miesiącu”.
 */
data class Pickup(val date: LocalDate, val type: WasteType, val starred: Boolean = false)

data class ParsedSchedule(
    val year: Int,
    val building: BuildingType,
    val pickups: List<Pickup>
) {
    /** Terminy dla konkretnej deklaracji (filtr 2x/4x dla nieruchomości niezamieszkałych). */
    fun forFrequency(frequency: Frequency): List<Pickup> {
        if (building != BuildingType.NON_RESIDENTIAL || frequency == Frequency.FOUR_TIMES_A_MONTH) {
            return pickups
        }
        val hasStars = pickups.any { it.starred }
        if (!hasStars) return pickups
        return pickups.filter {
            when (it.type) {
                WasteType.MIXED, WasteType.BIO_KITCHEN -> it.starred
                else -> true
            }
        }
    }

    fun monthsCovered(): Set<Int> = pickups.map { it.date.monthValue }.toSet()
}
