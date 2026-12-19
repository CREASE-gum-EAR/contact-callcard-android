package com.callcard.spike

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Append-only log written to files/spike.log and to logcat (tag CallCardSpike).
 * Each line: "MM-dd HH:mm:ss.SSS [source] message".
 */
object SpikeLog {
    const val TAG = "CallCardSpike"
    private const val FILE = "spike.log"

    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    @Synchronized
    fun log(ctx: Context, source: String, msg: String) {
        val stamp = fmt.format(Date())
        val text = msg.lines().joinToString("\n") { "$stamp [$source] $it" }
        Log.i(TAG, text)
        try {
            file(ctx).appendText(text + "\n")
        } catch (e: Exception) {
            Log.e(TAG, "log write failed", e)
        }
        _version.value++
    }

    @Synchronized
    fun read(ctx: Context): List<String> =
        file(ctx).takeIf { it.exists() }?.readLines() ?: emptyList()

    @Synchronized
    fun readText(ctx: Context): String =
        file(ctx).takeIf { it.exists() }?.readText() ?: ""

    @Synchronized
    fun clear(ctx: Context) {
        file(ctx).delete()
        _version.value++
    }

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, FILE)
}
