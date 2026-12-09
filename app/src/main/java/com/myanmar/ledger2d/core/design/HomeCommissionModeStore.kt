package com.myanmar.ledger2d.core.design

import android.content.Context

/** A presentation preference only; never stored in or used to calculate the ledger. */
internal class HomeCommissionModeStore(context: Context?) {
    private val prefs = context?.applicationContext?.getSharedPreferences("home_commission_mode", Context.MODE_PRIVATE)
    fun read(): Boolean = prefs?.getBoolean("net", false) ?: false
    fun save(net: Boolean) { prefs?.edit()?.putBoolean("net", net)?.apply() }
}
