package com.renatovalentim.amperousb.data

/**
 * What the app keeps per connected pedal. Patch names are cached per device (so a quick reconnect shows
 * them at once), but the list is always requested again on connect: the cache is only a placeholder
 * until the pedal answers, and another pedal never shows the previous one's patches.
 */
object DeviceSession {
    const val LEGACY_KEY: String = "names"

    /** Preference key for the cached patch names of [deviceName]. */
    fun namesKey(deviceName: String?): String = "names:" + (deviceName?.trim()?.ifEmpty { null } ?: "?")

    /** True when the device just connected is not the one whose data is on screen. */
    fun isNewDevice(previous: String?, current: String?): Boolean = previous == null || previous != current

    /** Cached names for [deviceName], or empty when that pedal was never seen (never another pedal's list). */
    fun cachedNames(raw: String?, count: Int): List<String> =
        raw?.split('\n')?.takeIf { it.size == count } ?: emptyList()
}
