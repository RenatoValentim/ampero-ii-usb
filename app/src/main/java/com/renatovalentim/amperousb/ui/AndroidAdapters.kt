package com.renatovalentim.amperousb.ui

import android.content.SharedPreferences
import android.os.Handler
import com.renatovalentim.amperousb.domain.Scheduler
import com.renatovalentim.amperousb.domain.Settings
import com.renatovalentim.amperousb.domain.Worker

/** Android side of the core's ports (see domain/Ports.kt). */

class HandlerScheduler(private val handler: Handler) : Scheduler {
    override fun post(action: () -> Unit) { handler.post { action() } }
    override fun postDelayed(action: () -> Unit, delayMs: Long) { handler.postDelayed({ action() }, delayMs) }
    override fun cancelAll() = handler.removeCallbacksAndMessages(null)
}

object ThreadWorker : Worker {
    override fun run(name: String, daemon: Boolean, block: () -> Unit) {
        Thread(block, name).apply { isDaemon = daemon }.start()
    }
}

class PrefsSettings(private val prefs: SharedPreferences) : Settings {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    override fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    override fun remove(vararg keys: String) = prefs.edit().apply { keys.forEach { remove(it) } }.apply()
}
