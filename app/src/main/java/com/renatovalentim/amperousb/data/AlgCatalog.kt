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
    val options: List<String> = emptyList(),
) {
    val isSwitch: Boolean get() = type == 3 || (type == 2 && min == 0f && max == 1f)
    val isSelector: Boolean get() = type == 2 && !isSwitch
}

/** An effect model (algorithm), e.g. AMP "Petrus Lead HQ". */
data class Alg(val code: Int, val module: String, val name: String, val classify: String, val widgets: List<Widget>,
               val reference: String = "", val runtime: Int = 0)

/** Effect table for the Ampero II (MP-350), loaded from assets/alg.json. */
class AlgCatalog(private val byCode: Map<Int, Alg>) {

    operator fun get(code: Int): Alg? = byCode[code]

    /** All effects in table order. */
    fun all(): List<Alg> = ordered

    private val ordered: List<Alg> = byCode.values.toList()

    /** Category of a slot even when the exact algorithm is unknown (top byte of the code). */
    fun moduleOf(code: Int): String = byCode[code]?.module ?: byCode.values.firstOrNull { it.code ushr 24 == code ushr 24 }?.module ?: "FX"

    companion object {
        @Volatile private var cached: AlgCatalog? = null

        fun load(context: Context): AlgCatalog = cached ?: synchronized(this) {
            cached ?: parse(context.assets.open("alg.json").bufferedReader().use { it.readText() }).also { cached = it }
        }

        fun parse(json: String): AlgCatalog {
            val arr = JSONArray(json)
            val map = LinkedHashMap<Int, Alg>(arr.length() * 2)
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
                        options = w.optJSONArray(7)?.let { o -> (0 until o.length()).map { o.getString(it) } } ?: emptyList(),
                    )
                }
                val code = o.getLong("c").toInt()
                map[code] = Alg(code, o.getString("m"), o.getString("n"), o.optString("k"), widgets, o.optString("r"), o.optInt("t"))
            }
            return AlgCatalog(map)
        }
    }
}
