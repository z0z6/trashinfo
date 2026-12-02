package com.segrego.odpady.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class ScheduleTableParserTest {

    private fun bundled(name: String): String {
        val candidates = listOf(
            File("src/main/assets/bundled/$name"),
            File("app/src/main/assets/bundled/$name")
        )
        return candidates.first { it.exists() }.readText()
    }

    private fun assertSame(expected: ParsedSchedule, actual: ParsedSchedule) {
        val e = expected.pickups.toSet()
        val a = actual.pickups.toSet()
        val missing = e - a
        val extra = a - e
        assertTrue("Brakuje: ${missing.take(10)}\nNadmiarowe: ${extra.take(10)}", missing.isEmpty() && extra.isEmpty())
    }

    @Test
    fun singleFamily_withHeader() {
        val text = bundled("2026_SINGLE_FAMILY.txt")
        val glyphs = SyntheticPdf.build(text)
        val parsed = ScheduleTableParser.parse(glyphs, 2026, BuildingType.SINGLE_FAMILY)
        assertSame(BundledFormat.parse(text), parsed)
        assertTrue(parsed.pickups.any { it.type == WasteType.CHRISTMAS_TREE && it.date == LocalDate.of(2026, 1, 30) })
    }

    @Test
    fun multiFamily_wrappedNarrowCells() {
        val text = bundled("2026_MULTI_FAMILY.txt")
        val glyphs = SyntheticPdf.build(text, SyntheticPdf.Options(colWidth = 58f))
        val parsed = ScheduleTableParser.parse(glyphs, 2026, BuildingType.MULTI_FAMILY)
        assertSame(BundledFormat.parse(text), parsed)
    }

    @Test
    fun nonResidential_superscriptStars_andFrequencyFilter() {
        val text = bundled("2026_NON_RESIDENTIAL.txt")
        val glyphs = SyntheticPdf.build(text, SyntheticPdf.Options(superscriptStars = true, upperCaseMonths = true))
        val parsed = ScheduleTableParser.parse(glyphs, 2026, BuildingType.NON_RESIDENTIAL)
        assertSame(BundledFormat.parse(text), parsed)

        val twice = parsed.forFrequency(Frequency.TWICE_A_MONTH)
            .filter { it.type == WasteType.MIXED && it.date.monthValue == 1 }
            .map { it.date.dayOfMonth }
        assertEquals(listOf(5, 19), twice)
        val four = parsed.forFrequency(Frequency.FOUR_TIMES_A_MONTH)
            .filter { it.type == WasteType.MIXED && it.date.monthValue == 1 }
            .map { it.date.dayOfMonth }
        assertEquals(listOf(5, 13, 19, 27), four)
    }

    @Test
    fun headerDecidesColumnOrder() {
        val text = bundled("2026_SINGLE_FAMILY.txt")
        val perm = listOf(3, 0, 6, 1, 5, 2, 4)
        val glyphs = SyntheticPdf.build(text, SyntheticPdf.Options(shuffleColumns = perm))
        val parsed = ScheduleTableParser.parse(glyphs, 2026, BuildingType.SINGLE_FAMILY)
        assertSame(BundledFormat.parse(text), parsed)
    }

    @Test
    fun noHeader_fallsBackToCanonicalOrder() {
        val text = bundled("2026_SINGLE_FAMILY.txt")
        val glyphs = SyntheticPdf.build(text, SyntheticPdf.Options(withHeader = false))
        val parsed = ScheduleTableParser.parse(glyphs, 2026, BuildingType.SINGLE_FAMILY)
        assertSame(BundledFormat.parse(text), parsed)
    }

    @Test
    fun detectsYear() {
        val glyphs = SyntheticPdf.build(bundled("2026_SINGLE_FAMILY.txt"))
        assertEquals(2026, ScheduleTableParser.detectYear(glyphs))
    }

    @Test
    fun bundledRoundTrip() {
        for (name in listOf("2026_SINGLE_FAMILY.txt", "2026_MULTI_FAMILY.txt", "2026_NON_RESIDENTIAL.txt")) {
            val s = BundledFormat.parse(bundled(name))
            assertEquals(s.pickups.toSet(), BundledFormat.parse(BundledFormat.write(s)).pickups.toSet())
            assertEquals(12, s.monthsCovered().size)
        }
    }

    @Test(expected = ScheduleParseException::class)
    fun garbageThrows() {
        val glyphs = "Lorem ipsum 12 34".mapIndexed { i, c -> Glyph(c.toString(), 10f + i * 5f, 50f, 5f, 6f, 1) }
        ScheduleTableParser.parse(glyphs, 2026, BuildingType.SINGLE_FAMILY)
    }
}
