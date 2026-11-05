package com.renatovalentim.amperousb.data

import java.text.Normalizer

/**
 * FX Select search: every word typed must appear in the model's name (as shown), the real gear it is based
 * on ("Bogner Shiva"), its type or its module; accents and case are ignored. A search only looks inside the
 * module chosen in the sidebar and the chosen type (Renato: searching "Fender" in AMP must not bring
 * pedals, and Clean/Drive stay apart through the type filter). The name view is sorted A–Z.
 */
object FxSearch {
    fun normalize(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9+]+"), " ").trim()

    fun matches(a: Alg, shownName: String, query: String): Boolean {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val hay = normalize("$shownName ${a.name} ${a.reference} ${a.classify} ${a.module}")
        val compact = hay.replace(" ", "") // "TS9" finds "TS-9", "jcm 800" finds "JCM800"
        return words.all { it in hay || it in compact } || normalize(query).replace(" ", "") in compact
    }

    fun results(all: List<Alg>, module: String, classify: String, query: String, byName: Boolean, shownName: (Alg) -> String): List<Alg> {
        val base = all.filter { it.module == module && (classify == "All" || it.classify == classify) && matches(it, shownName(it), query) }
        return if (byName) base.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { shownName(it) }) else base
    }

    /** Catalog entries that are not chosen from FX Select (routing nodes, global EQ). */
    val NOT_PICKABLE: Set<String> = setOf("Split Mixer", "Global EQ")
}
