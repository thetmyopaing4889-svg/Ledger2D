package com.myanmar.ledger2d.feature.main

import android.content.Context

/** Shared period selector for Better Data success and the Rules Library score marks. */
internal object CherrySuccessPeriodPreference {
    const val DEFAULT_PERIOD = 10
    private const val PREFS = "cherry_success_period"
    private const val KEY = "draw_period"

    fun normalize(value: Int): Int = if (value == 20) 20 else DEFAULT_PERIOD

    fun read(context: Context): Int = normalize(
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY, DEFAULT_PERIOD)
    )

    fun write(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, normalize(value)).apply()
    }
}
