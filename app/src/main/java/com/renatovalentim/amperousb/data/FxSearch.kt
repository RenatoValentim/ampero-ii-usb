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
        if (!byName) return base
        // user slots (NAM, Sound Clone, user IRs) keep the pedal's slot order: their names are whatever was saved
        // (regression: sorting them by name scattered slot 3 to the end); factory models go A-Z, numbers by value
        val (slots, factory) = base.partition { UserModels.kindOf(it.code) != null }
        return factory.sortedWith(Comparator { x, y -> naturalCompare(shownName(x), shownName(y)) }) + slots.sortedBy { it.code }
    }

    /** Case-insensitive order where digit runs compare by value: "Slot 2" < "Slot 10", "Green 9" < "Green 10". */
    fun naturalCompare(a: String, b: String): Int {
        val ra = Regex("\\d+|\\D+").findAll(a.lowercase()).map { it.value }.toList()
        val rb = Regex("\\d+|\\D+").findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(ra.size, rb.size)) {
            val x = ra[i]; val y = rb[i]
            val c = if (x[0].isDigit() && y[0].isDigit()) x.trimStart('0').length.compareTo(y.trimStart('0').length).takeIf { it != 0 } ?: x.trimStart('0').compareTo(y.trimStart('0'))
                else x.compareTo(y)
            if (c != 0) return c
        }
        return ra.size.compareTo(rb.size)
    }

    /** Catalog entries that are not chosen from FX Select (routing nodes, global EQ). */
    val NOT_PICKABLE: Set<String> = setOf("Split Mixer", "Global EQ")
}
