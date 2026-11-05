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
    private fun names(q: String) = FxSearch.results(all, "DYN", "All", q, byName = false) { it.name }.map { it.name }

    @Test fun findsByTheRealGearInTheDescription() {
        assertTrue(names("shiva").containsAll(listOf("Glacian Clean", "Glacian Drive"))) // Bogner Shiva
        assertTrue("Green 9" in names("TS9")); assertTrue("Marshell 800" in names("jcm 800"))
        assertTrue("Black Tail" in names("rat"))
    }

    @Test fun everyWordMustMatchAndAccentsAndCaseAreIgnored() {
        val r = names("BOGNER   ecstasy")
        assertTrue(r.isNotEmpty() && r.all { it.startsWith("Boger XT") })
        assertTrue(FxSearch.matches(all.first { it.name == "Comprosso" }, "Comprosso", "COMPRÉSSOR  ross"))
        assertFalse(FxSearch.matches(all.first { it.name == "Comprosso" }, "Comprosso", "ross delay"))
    }

    @Test fun searchCoversAllModulesButNotRoutingNodes() {
        val r = FxSearch.results(all, "DYN", "All", "bass", false) { it.name }
        assertTrue(r.none { it.module in FxSearch.NOT_PICKABLE })
        assertTrue(r.map { it.module }.toSet().size > 1)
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
}
