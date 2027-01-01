package it.marescotti.olleemaps

import android.content.Context

/** A short rolling log, so the setup screen can show what is happening. */
object Diary {

    private const val PREFS = "ollee"
    private const val KEY = "diary"
    private const val MAX_LINES = 40

    fun add(ctx: Context, line: String) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stamp = android.text.format.DateFormat.format("HH:mm:ss", System.currentTimeMillis())
        val kept = p.getString(KEY, "").orEmpty()
            .lines()
            .filter { it.isNotBlank() }
            .takeLast(MAX_LINES - 1)
        val all = (kept + "$stamp  $line").joinToString("\n")
        p.edit().putString(KEY, all).apply()
    }

    fun read(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
