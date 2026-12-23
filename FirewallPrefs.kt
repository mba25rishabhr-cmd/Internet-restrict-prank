package com.example.localappfirewall

import android.content.Context

object FirewallPrefs {
    private const val FILE = "firewall_rules"
    private const val KEY = "blocked_packages"

    fun save(context: Context, packages: Set<String>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, packages.toSet()).apply()
    }

    fun loadBlocking(context: Context): Set<String> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet())?.toSet() ?: emptySet()
}
