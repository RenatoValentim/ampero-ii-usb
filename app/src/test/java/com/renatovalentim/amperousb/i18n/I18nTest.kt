package com.renatovalentim.amperousb.i18n

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class I18nTest {
    @After fun reset() { I18n.lang = Lang.EN }

    @Test fun englishIsTheDefaultAndPortugueseFollowsThePhone() {
        assertEquals(Lang.PT, I18n.detect(Locale("pt", "BR")))
        assertEquals(Lang.PT, I18n.detect(Locale("pt", "PT")))
        assertEquals(Lang.EN, I18n.detect(Locale.US))
        assertEquals(Lang.EN, I18n.detect(Locale("es", "ES")))
        assertEquals(Lang.EN, I18n.detect(Locale.JAPAN))
        assertEquals(Lang.PT, I18n.resolve(LangChoice.AUTO, Locale("pt", "BR")))
        assertEquals(Lang.EN, I18n.resolve(LangChoice.EN, Locale("pt", "BR")))
        assertEquals(Lang.PT, I18n.resolve(LangChoice.PT, Locale.US))
    }

    @Test fun translatesAndFormats() {
        I18n.lang = Lang.EN
        assertEquals("Connect the Ampero.", tr("Conecte a Ampero."))
        assertEquals("NAM sent to slot 5", trf("NAM enviado para o slot %d", 5))
        I18n.lang = Lang.PT
        assertEquals("Conecte a Ampero.", tr("Conecte a Ampero."))
        assertEquals("NAM enviado para o slot 5", trf("NAM enviado para o slot %d", 5))
        assertEquals("texto sem tradução", tr("texto sem tradução"))
    }

    /** Every tr("…") / trf("…") literal in the app has an English entry, so nothing shows up in Portuguese by mistake. */
    @Test fun everySourceTextHasAnEnglishEntry() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val call = Regex("""\btrf?\("((?:[^"\\]|\\.)*)"""")
        val missing = mutableListOf<String>()
        var count = 0
        root.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            call.findAll(f.readText()).forEach { m ->
                count++
                val key = m.groupValues[1].replace("\\\"", "\"").replace("\\n", "\n").replace("\\$", "$").replace("\\\\", "\\")
                if (key !in I18n.EN) missing += "${f.name}: $key"
            }
        }
        assertTrue("too few texts found ($count): is the scan pointing at the sources?", count > 100)
        assertTrue("missing English texts:\n" + missing.joinToString("\n"), missing.isEmpty())
    }

    @Test fun placeholdersMatchBetweenLanguages() {
        val ph = Regex("%[-0-9.]*[sdfX%]")
        I18n.EN.forEach { (pt, en) ->
            assertEquals("placeholders differ for \"$pt\"", ph.findAll(pt).map { it.value }.toList(), ph.findAll(en).map { it.value }.toList())
        }
    }

    @Test fun noEnglishEntryIsLeftInPortuguese() {
        val accents = Regex("[ãõçáéíóúâêô]")
        I18n.EN.forEach { (pt, en) -> assertTrue("\"$pt\" -> \"$en\" looks untranslated", !accents.containsMatchIn(en)) }
    }
}
