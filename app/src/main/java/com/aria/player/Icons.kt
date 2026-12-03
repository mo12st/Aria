package com.aria.player

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object AppIcons {
    val variants = listOf("Bocchi", "Gold", "Crimson", "Teal", "Silver", "Light")
    val drawables = mapOf(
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
            (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && it == "Bocchi")
    } ?: "Bocchi"

    fun set(ctx: Context, selected: String) {
        val pm = ctx.packageManager
        // enable the new one first so there is always one launcher entry
        pm.setComponentEnabledSetting(cn(ctx, selected), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        variants.filter { it != selected }.forEach {
            pm.setComponentEnabledSetting(cn(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
