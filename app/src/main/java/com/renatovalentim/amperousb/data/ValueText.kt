package com.renatovalentim.amperousb.data

import java.math.BigDecimal
import java.util.Locale

/**
 * Text shown for a parameter value, per the "Codeing" of each control in the editor's effect table
 * (units such as Hz/ms/dB and the item names of selectors). Ported from the editor's value formatter.
 */
@Suppress("CascadeIf", "LiftReturnOrAssignment")
object ValueText {

    /** Decimals implied by a control's step (1 -> none, 0.1 -> 1, 0.01 -> 2). */
    fun precisionOf(step: Float): Int {
        val p = BigDecimal(step.toString()).stripTrailingZeros().scale()
        return if (p <= 0) -1 else p
    }

    fun setValuePrecision(v: Double, precision: Int): String {
        val x = if (v == 0.0) 0.0 else v
        return String.format(Locale.US, "%.${if (precision < 0) 0 else precision}f", x).let { if (it.startsWith("-") && it.trim('-', '0', '.').isEmpty()) it.substring(1) else it }
    }

    private fun eq(a: Double, b: Double) = kotlin.math.abs(a - b) < 1e-4

    private fun fallback(@Suppress("UNUSED_PARAMETER") codeing: String, value: Double, precision: Int): String = setValuePrecision(value, precision)

      fun format(codeing: String, value: Double, precision: Int = -1): String {
        if (codeing == "ValToStr_022") {
          if (eq(value, 19.0)) {
            return "Off"
          } else {
            return setValuePrecision(value, precision) + "Hz"
          }
        } else if (codeing == "ValToStr_190") {
          val name = listOf(
            "Sub",
            "1st",
            "2nd",
            "3rd",
            "5th",
            "NAT LOW",
            "NAT High")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_023") {
          if (eq(value, 20001.0)) {
            return "Off"
          } else {
            return setValuePrecision(value, precision) + "Hz"
          }
        } else if (codeing == "ValToStr_016") {
          val name = listOf("220Hz", "450Hz", "800Hz", "1.6kHz", "3kHz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_024") {
          val name = listOf(
            "Dyn 57",
            "Dyn 421",
            "Rib 121",
            "Rib 160",
            "Con 87",
            "Con 414",
            "Mix 1",
            "Mix 2",
            "Mix 3",
            "Mix 4")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_025" ||
            codeing == "ValToStr_040" ||
            codeing == "ValToStr_063" ||
            codeing == "ValToStr_064" ||
            codeing == "ValToStr_065" ||
            codeing == "ValToStr_066" ||
            codeing == "ValToStr_115" ||
            codeing == "ValToStr_130" ||
            codeing == "ValToStr_136" ||
            codeing == "ValToStr_150") {
          return setValuePrecision(value, precision) + "ms"
        } else if (codeing == "ValToStr_030" || codeing == "ValToStr_163") {
          return setValuePrecision(value, precision) + "%"
        } else if (codeing == "ValToStr_164" || codeing == "ValToStr_165") {
          return setValuePrecision(value, precision) + "°"
        } else if (codeing == "ValToStr_032") {

          return setValuePrecision(value, precision) + "Hz"

        } else if (codeing == "ValToStr_033" ||
            codeing == "ValToStr_034" ||
            codeing == "ValToStr_035" ||
            codeing == "ValToStr_137") {
          return setValuePrecision(value, precision) + "Hz"
        } else if (codeing == "ValToStr_039" ||
            codeing == "ValToStr_057" ||
            codeing == "ValToStr_058" ||
            codeing == "ValToStr_061" ||
            codeing == "ValToStr_062" ||
            codeing == "ValToStr_070" ||
            codeing == "ValToStr_101" ||
            codeing == "ValToStr_126" ||
            codeing == "ValToStr_140" ||
            codeing == "ValToStr_167") {
          return setValuePrecision(value, precision) + "dB"
        } else if (codeing == "ValToStr_043") {
          if (value.toInt() == 0) {
            return "Off"
          }
        } else if (codeing == "ValToStr_047") {
          return (value.toInt() + 1).toString()
        } else if (codeing == "ValToStr_059" || codeing == "ValToStr_060") {
          if (eq(value, 20.1)) {
            return "Limit"
          } else {
            return setValuePrecision(value, precision) + ":1"
          }
        } else if (codeing == "ValToStr_072" ||
            codeing == "ValToStr_078" ||
            codeing == "ValToStr_105" ||
            codeing == "ValToStr_106" ||
            codeing == "ValToStr_107" ||
            codeing == "ValToStr_108" ||
            codeing == "ValToStr_142" ||
            codeing == "ValToStr_144" ||
            codeing == "ValToStr_147" ||
            codeing == "ValToStr_156") {
          if (codeing == "ValToStr_152" && eq(value, 0.0)) {
            return "Off"
          }
          return setValuePrecision(value, precision) + "Hz"
        } else if (codeing == "ValToStr_152") {
          if (eq(value, 0.09)) {
            return "Off"
          }
          return setValuePrecision(value, precision) + "Hz"
        } else if (codeing == "ValToStr_076") {
          val name = listOf(
            "Sine",
            "Triangle",
            "Square",
            "Saw",
            "Ramp",
            "Random")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_077") {
          val name = listOf("0°", "45°", "90°", "135°", "180°")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_079") {
          val name = listOf("A", "I", "E", "O", "U", "Random")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_088") {
          return setValuePrecision(value, precision) + " cents"
        } else if (codeing == "ValToStr_090") {
          val name = listOf(
            "C",
            "C#",
            "D",
            "D#",
            "E",
            "F",
            "F#",
            "G",
            "G#",
            "A",
            "A#",
            "B")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_092") {
          val name = listOf(
            "-Oct",
            "-7th",
            "-6th",
            "-5th",
            "-4th",
            "-3rd",
            "-2nd",
            "+2nd",
            "+3rd",
            "+4th",
            "+5th",
            "+6th",
            "+7th",
            "+Oct")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_173") {
          val name = listOf(
            "-Oct",
            "-11",
            "-10",
            "-9",
            "-8",
            "-7",
            "-6",
            "-5",
            "-4",
            "-3",
            "-2",
            "-1",
            "-50 cents",
            "-20 cents",
            "0",
            "+20 cents",
            "+50 cents",
            "1",
            "2",
            "3",
            "4",
            "5",
            "6",
            "7",
            "8",
            "9",
            "10",
            "11",
            "+Oct",
            "+Oct & 5th",
            "+2Oct")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_097") {
          val name = listOf("50Hz", "100Hz", "200Hz", "300Hz", "400Hz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_099") {
          val name = listOf("400Hz", "800Hz", "1.5kHz", "3kHz", "5kHz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_100") {
          val name = listOf("5kHz", "7kHz", "10kHz", "12.5kHz", "15kHz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_103") {
          val name = listOf("3kHz", "4kHz", "5kHz", "8kHz", "10kHz", "12kHz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_109") {
          val name = listOf(
            "Off",
            "Dyn57",
            "Dyn58",
            "Dyn421",
            "Dyn16",
            "Dyn112",
            "Dyn609",
            "ConU67",
            "Con87A",
            "Con U87",
            "Rib 121")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_116") {
          if (eq(value, -61.0)) {
            return "Mute"
          } else {
            return setValuePrecision(value, precision) + "dB"
          }
        } else if (codeing == "ValToStr_117") {
          if (eq(value, 0.0)) {
            return "Center"
          } else if (value < 0) {
            return "L" + setValuePrecision(-value, precision)
          } else {
            return "R" + setValuePrecision(value, precision)
          }
        } else if (codeing == "ValToStr_133") {
          val name = listOf(
            "-2 Oct",
            "-1 Oct",
            "+1 Oct",
            "+2 Oct",
            "+/-1Oct",
            "+/-2Oct")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_139") {
          val name = listOf(
            "6L6",
            "EL34",
            "EL84",
            "6V6",
            "KT66",
            "KT88",
            "6550")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_149") {
          val name = listOf("1", "2", "3", "4", "5")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_127") {
          val name = listOf("1", "2", "3", "4")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_154") {
          val name = listOf(
            "Input L",
            "Input R",
            "FX RTN L",
            "FX RTN R",
            "Prev FX",
            "USB Out 3",
            "USB Out 4",
            "USB Out 5",
            "USB Out 6",
            "USB Out 7",
            "USB Out 8")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_155") {
          val name = listOf(
            "Major",
            "Minor",
            "H. Minor",
            "Dorian",
            "Phrygian",
            "Lydian",
            "Mixolydian",
            "Locrian")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_157") {
          val name = listOf(
            "Center",
            "Near Center",
            "Cap Edge",
            "Cone",
            "Near Edge",
            "Edge")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_081") {
          val name = listOf("Normal", "High")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_000") {








          val name = listOf("Off", "On")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_001") {
          val name = listOf("Clean", "Fat", "Tweed")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_002") {
          val name = listOf("Normal", "Bold")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_003") {
          val name = listOf("Mid Gain", "Harmony")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_004") {
          val name = listOf("Cool", "Hot")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_005") {
          val name = listOf("V1", "V2")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_006") {
          val name = listOf("I", "II", "III")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_007") {
          val name = listOf("Old", "New")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_008") {
          val name = listOf("L", "H")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_009") {
          val name = listOf("L", "M", "T")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_010") {
          val name = listOf("Rock", "Jazz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_011") {
          val name = listOf("Edge", "Crunch")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_012") {
          val name = listOf("Normal", "Thick")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_013") {
          val name = listOf("Rough", "Smooth")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_014") {
          val name = listOf("Open", "Focused")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_015") {
          val name = listOf("Mark IIC+", "Mark IV", "Extreme")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_018") {
          val name = listOf("Triode", "Pentode")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_027") {
          val name = listOf("Delay", "Chorus")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_031") {
          val name = listOf("Past", "Present", "Future")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_036") {
          val name = listOf("None", "Left", "Right", "Both")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_041") {
          val name = listOf("Crunch", "Lead")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_042") {
          val name = listOf("LP", "HP")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_044") {
          val name = listOf("CompCut", "FM", "Vintage")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_045") {
          val name = listOf("Standard", "MOSFET")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_049") {
          val name = listOf("Natural", "Modern", "Vintage")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_050") {
          val name = listOf("Vintage", "Modern")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_052") {
          val name = listOf("Cut", "Boost", "Flat")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_053") {
          val name = listOf("Raw", "Thin", "Fat")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_054") {
          val name = listOf("I", "II")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_055") {
          val name = listOf("Comp", "Limit")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_069") {
          val name = listOf("Standard", "Jumbo", "Enhanced", "Piezo")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_073") {
          val name = listOf("Guitar", "Bass")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_074") {
          val name = listOf("LP", "BP", "HP", "Mix")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_075") {
          val name = listOf("Up", "Down")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_082") {
          val name = listOf("Slow", "Fast")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_087") {
          val name = listOf("Mono", "Poly")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_091") {
          val name = listOf("Major", "Minor")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_095") {
          val name = listOf("Line", "Exp")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_096") {
          val name = listOf("1930s Carbon", "1930s Dynamic", "1940s Dynamic")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_098") {
          val name = listOf("Shelf", "Bell")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_111") {
          val name = listOf("Mono", "Stereo")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_112") {
          val name = listOf("Chorus", "Vibrato")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_113") {
          val name = listOf("Sine", "Triangle", "Square", "Sawtooth")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_114") {
          val name = listOf("F1", "F2")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_119") {
          val name = listOf("Neutral", "Aggressive", "Classic")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_120") {
          val name = listOf("Shallow", "Deep")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_123") {
          val name = listOf("Warm", "Sharp")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_128") {
          val name = listOf("LP", "BP", "HP")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_129") {
          val name = listOf("Normal", "Scoop", "Edge")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_141") {
          val name = listOf("Lo Cut", "Lo Shelf", "Peak")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_143") {
          val name = listOf("Lo Shelf", "Peak")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_145") {
          val name = listOf("Hi Shelf", "Peak")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_146") {
          val name = listOf("Hi Cut", "Hi Shelf", "Peak")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_148") {
          val name = listOf("Mono (L)", "Mono (R)", "Stereo")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_151") {
          val name = listOf("Line", "Exp", "Log")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_153") {
          val name = listOf("Dyn 421", "Rib 160", "Con 87", "Mix")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_166") {
          val name = listOf("Normal", "Invert")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_168") {
          val name = listOf("5751", "12AT7", "12AU7", "12AX7A", "12AX7B")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_169") {
          val name = listOf(
            "5881",
            "6550",
            "6V6",
            "6L6GC",
            "EL34",
            "EL84",
            "KT66",
            "KT77",
            "KT88")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_175") {
          val name = listOf("Short", "Medium", "Long")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_174") {
          val name = listOf("Glitch", "1/4", "1/8D", "1/8")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_176") {
          val name = listOf("A", "B", "C", "D", "Transparent")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_048") {
          val name = listOf("Off", "Clean", "OD", "Dist")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_037") {
          val name = listOf("Off", "100Hz", "200Hz", "400Hz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_038") {
          val name = listOf("33kHz", "8kHz", "4kHz", "2kHz")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_185") {
          val name = listOf(
            "None",
            "C",
            "C#",
            "D",
            "D#",
            "E",
            "F",
            "F#",
            "G",
            "G#",
            "A",
            "A#",
            "B")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "ValToStr_186") {
          val name = listOf(
            "Major",
            "Minor",
            "Dorian",
            "Phrygian",
            "Lydian",
            "Mixolydian",
            "Locrian")
          return name.getOrElse(value.toInt()) { "" }
        } else if (codeing == "0x99999999") {
          val name = listOf(
            "1/1",
            "1/2",
            "1/2D",
            "1/2T",
            "1/4",
            "1/4D",
            "1/4T",
            "1/8",
            "1/8D",
            "1/8T",
            "1/16")
          return name.getOrElse(value.toInt()) { "" }
        }
        return fallback(codeing, value, precision)
    }
}
