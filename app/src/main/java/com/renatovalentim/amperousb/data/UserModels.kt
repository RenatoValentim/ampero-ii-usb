package com.renatovalentim.amperousb.data

/**
 * Names of the models the user fills in on the pedal: IR (50 user slots), Sound Clone (30) and NAM (30).
 * The catalog only knows the placeholders ("User IR 3", "Sound Clone 7", "NAM Slot 2"); the real names live on the pedal.
 */
object UserModels {
    const val IR_USER_BASE: Int = 0x0A100000
    const val IR_USER_COUNT: Int = 50
    const val CLONE_BASE: Int = 0x0F000000
    const val NAM_BASE: Int = 0x10000000
    const val TONE_COUNT: Int = 30
    const val TONE_NAME_LEN: Int = 17

    enum class Kind { IR, CLONE, NAM }

    fun kindOf(code: Int): Kind? = when {
        code >= IR_USER_BASE && code < IR_USER_BASE + IR_USER_COUNT -> Kind.IR
        code >= CLONE_BASE && code < CLONE_BASE + TONE_COUNT -> Kind.CLONE
        code >= NAM_BASE && code < NAM_BASE + TONE_COUNT -> Kind.NAM
        else -> null
    }

    /** Position of the model inside its own list (user IR 0..49, clone/NAM 0..29). */
    fun indexOf(code: Int): Int = when (kindOf(code)) {
        Kind.IR -> code - IR_USER_BASE
        Kind.CLONE -> code - CLONE_BASE
        Kind.NAM -> code - NAM_BASE
        null -> -1
    }

    /**
     * Name to show for [code]. [fallback] is the catalog placeholder; a name read from the pedal wins
     * unless it is blank. Names never contain control characters.
     */
    fun displayName(code: Int, fallback: String, irNames: List<String>, toneNames: List<String>, namNames: List<String> = emptyList()): String {
        val i = indexOf(code)
        val real = when (kindOf(code)) {
            Kind.IR -> irNames.getOrNull(i)
            Kind.CLONE -> toneNames.getOrNull(i)
            Kind.NAM -> namNames.getOrNull(i)
            null -> null
        }?.filter { it >= ' ' }?.trim()
        return if (real.isNullOrEmpty()) fallback else real
    }
}
