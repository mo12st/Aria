package com.aria.player

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object AppIcons {
    val variants = listOf("Ring", "RingFill", "RingLight", "Bocchi", "Gold", "Crimson", "Teal", "Silver", "Light")
    val drawables = mapOf(
        "Ring" to (R.drawable.ic_aria_vinyl_ring_background to R.drawable.ic_aria_vinyl_ring_foreground),
        "RingFill" to (R.drawable.ic_aria_vinyl_ringfill_background to R.drawable.ic_aria_vinyl_ringfill_foreground),
        "RingLight" to (R.drawable.ic_aria_vinyl_ringlight_background to R.drawable.ic_aria_vinyl_ringlight_foreground),
        "Bocchi" to (R.drawable.ic_aria_vinyl_bocchi_background to R.drawable.ic_aria_vinyl_bocchi_foreground),
        "Gold" to (R.drawable.ic_aria_vinyl_gold_background to R.drawable.ic_aria_vinyl_gold_foreground),
        "Crimson" to (R.drawable.ic_aria_vinyl_crimson_background to R.drawable.ic_aria_vinyl_crimson_foreground),
        "Teal" to (R.drawable.ic_aria_vinyl_teal_background to R.drawable.ic_aria_vinyl_teal_foreground),
        "Silver" to (R.drawable.ic_aria_vinyl_silver_background to R.drawable.ic_aria_vinyl_silver_foreground),
        "Light" to (R.drawable.ic_aria_vinyl_light_background to R.drawable.ic_aria_vinyl_light_foreground),
    )

    private fun cn(ctx: Context, v: String) = ComponentName(ctx.packageName, "com.aria.player.icon.Vinyl$v")

    fun current(ctx: Context): String = variants.firstOrNull {
        val st = ctx.packageManager.getComponentEnabledSetting(cn(ctx, it))
        st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && it == "Ring")
    } ?: "Ring"

    /** One time: the ring mark becomes the launcher icon for existing installs; the vinyl stays as an option. */
    fun ensureRingDefault(ctx: Context) {
        val sp = ctx.getSharedPreferences("icons", Context.MODE_PRIVATE)
        if (sp.getBoolean("ring_default", false)) return
        sp.edit().putBoolean("ring_default", true).apply()
        set(ctx, "Ring")
    }

    fun set(ctx: Context, selected: String) {
        val pm = ctx.packageManager
        // enable the new one first so there is always one launcher entry
        pm.setComponentEnabledSetting(cn(ctx, selected), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        variants.filter { it != selected }.forEach {
            pm.setComponentEnabledSetting(cn(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
