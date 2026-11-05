package com.renatovalentim.amperousb.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FxSearchTest {
    private val catalog: AlgCatalog by lazy {
        AlgCatalog.parse(listOf(File("src/main/assets/alg.json"), File("app/src/main/assets/alg.json")).first { it.exists() }.readText())
    }
    private val all get() = catalog.all()
    private fun names(q: String, module: String = "AMP") = FxSearch.results(all, module, "All", q, byName = false) { it.name }.map { it.name }

    @Test fun findsByTheRealGearInTheDescription() {
        assertTrue(names("shiva").containsAll(listOf("Glacian Clean", "Glacian Drive"))) // Bogner Shiva
        assertTrue("Green 9" in names("TS9", "DRV")); assertTrue("Marshell 800" in names("jcm 800"))
        assertTrue("Black Tail" in names("rat", "DRV"))
    }

    @Test fun everyWordMustMatchAndAccentsAndCaseAreIgnored() {
        val r = names("BOGNER   ecstasy")
        assertTrue(r.isNotEmpty() && r.all { it.startsWith("Boger XT") })
        assertTrue(FxSearch.matches(all.first { it.name == "Comprosso" }, "Comprosso", "COMPRÉSSOR  ross"))
        assertFalse(FxSearch.matches(all.first { it.name == "Comprosso" }, "Comprosso", "ross delay"))
    }

    @Test fun searchStaysInTheChosenModuleAndType() {
        // Renato: "Fender" in AMP must not bring pedals or pre amps, and Clean/Drive stay apart by the type filter
        val r = FxSearch.results(all, "AMP", "All", "fender", false) { it.name }
        assertTrue(r.isNotEmpty() && r.all { it.module == "AMP" })
        val cls = r.first().classify
        if (cls.isNotBlank()) assertTrue(FxSearch.results(all, "AMP", cls, "fender", false) { it.name }.all { it.classify == cls })
        assertTrue(FxSearch.results(all, "DRV", "All", "shiva", false) { it.name }.isEmpty())
    }

    @Test fun withoutSearchItIsTheModuleAndTypeAndNameViewIsSorted() {
        val plain = FxSearch.results(all, "AMP", "All", "", false) { it.name }
        assertTrue(plain.all { it.module == "AMP" })
        val sorted = FxSearch.results(all, "AMP", "All", "  ", true) { it.name }.map { it.name }
        assertEquals(sorted.sortedWith(String.CASE_INSENSITIVE_ORDER), sorted)
        assertEquals(plain.size, sorted.size)
    }

    @Test fun hqAmpsAreListedInAmpAndInPreAmp() {
        // regression: entries sharing a code were merged, so the HQ amps left AMP and showed first in PRE AMP
        val amp = FxSearch.results(all, "AMP", "All", "", false) { it.name }.map { it.name }
        val pre = FxSearch.results(all, "PRE AMP", "All", "", false) { it.name }.map { it.name }
        assertTrue("Soloist 100 Lead HQ" in amp && "Soloist 100 Lead HQ" in pre)
        assertEquals("Tweed Chap", pre.first())
        val keys = FxSearch.results(all, "AMP", "All", "soloist", false) { it.name }.map { "${it.module}:${it.code}" }
        assertEquals(keys.size, keys.toSet().size) // grid/list keys stay unique when a search shows both entries
        assertEquals("AMP", catalog[0x07000083]?.module)
    }

    @Test fun bassGrinderIsTheSansAmp() {
        // the catalog said "Mesa/Boogie JP-2C (CH2)" (copied from Petrus Crunch HQ); Hotone's V1.3.3 notes say
        // Bass Grinder HQ is based on the Tech 21 SansAmp Bass Driver DI
        val g = all.first { it.name == "Bass Grinder HQ" && it.module == "DRV" }
        assertTrue(g.reference.contains("SansAmp"))
        assertTrue("Bass Grinder HQ" in names("sansamp", "DRV"))
    }
}
