package com.renatovalentim.amperousb.data

import android.content.Context
import org.json.JSONArray

/** One control of an effect. type: 0 = knob, 2 = selector, 3 = switch, 4 = EQ band. */
data class Widget(
    val id: Int,
    val name: String,
    val min: Float,
    val max: Float,
    val step: Float,
    val default: Float,
    val type: Int,
    /** Value formatter id from the editor's effect table ("ValToStr_xxx"). */
    val codeing: String = "",
) {
    val isSwitch: Boolean get() = type == 3
    val isSelector: Boolean get() = type == 2
    val precision: Int get() = ValueText.precisionOf(step)

    /** Text for a value, with units / item names like the editor. */
    fun text(v: Float): String = ValueText.format(codeing, v.toDouble(), precision).ifEmpty { ValueText.setValuePrecision(v.toDouble(), precision) }

    /** Item names of a selector (one per step from min to max). */
    val options: List<String> by lazy {
        if (type != 2 && type != 3) emptyList()
        else {
            val n = ((max - min) / step).toInt().coerceIn(0, 200)
            (0..n).map { text(min + it * step) }
        }
    }
}

/** An effect model (algorithm), e.g. AMP "Petrus Lead HQ". */
data class Alg(val code: Int, val module: String, val name: String, val classify: String, val widgets: List<Widget>,
               val reference: String = "", val runtime: Int = 0)

/** Effect table for the Ampero II (MP-350), loaded from assets/alg.json. */
class AlgCatalog(private val entries: List<Alg>) {
    /** By code; a code listed in two modules (the HQ amps are in AMP and PRE AMP) resolves to its first entry. */
    private val byCode: Map<Int, Alg> = LinkedHashMap<Int, Alg>().also { m -> entries.forEach { m.putIfAbsent(it.code, it) } }

    operator fun get(code: Int): Alg? = byCode[code]

    /**
     * Every entry in table order, one per module it is listed in (regression: the HQ amps were merged into
     * their PRE AMP entry, so they vanished from AMP and showed first in PRE AMP).
     */
    fun all(): List<Alg> = entries

    /** Category of a slot even when the exact algorithm is unknown (top byte of the code). */
    fun moduleOf(code: Int): String = byCode[code]?.module ?: byCode.values.firstOrNull { it.code ushr 24 == code ushr 24 }?.module ?: "FX"

    companion object {
        @Volatile private var cached: AlgCatalog? = null

        fun load(context: Context): AlgCatalog = cached ?: synchronized(this) {
            cached ?: parse(context.assets.open("alg.json").bufferedReader().use { it.readText() }).also { cached = it }
        }

        fun parse(json: String): AlgCatalog {
            val arr = JSONArray(json)
            val list = ArrayList<Alg>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ws = o.getJSONArray("w")
                val widgets = (0 until ws.length()).map { j ->
                    val w = ws.getJSONArray(j)
                    Widget(
                        id = w.getInt(0), name = w.getString(1),
                        min = w.getDouble(2).toFloat(), max = w.getDouble(3).toFloat(),
                        step = w.getDouble(4).toFloat().takeIf { it > 0f } ?: 1f,
                        default = w.getDouble(5).toFloat(), type = w.getInt(6),
                        codeing = if (w.length() > 7) w.optString(7) else "",
                    )
                }
                val code = o.getLong("c").toInt()
                list += Alg(code, o.getString("m"), o.getString("n"), o.optString("k"), widgets, o.optString("r"), o.optInt("t"))
            }
            return AlgCatalog(list)
        }
    }
}
