package com.finchirp.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.finchirp.app.R

/** One launcher icon. [palette] is the colour theme (index into Palettes) that matches its colours. */
class AppIcon(val index: Int, val name: String, val palette: Int, val tile: Int)

val AppIcons = listOf(
    AppIcon(1, "Classic light", 1, R.drawable.ic_tile_01),
    AppIcon(2, "Classic dark", 1, R.drawable.ic_tile_02),
    AppIcon(3, "Mint", 1, R.drawable.ic_tile_03),
    AppIcon(4, "Forest glass", 1, R.drawable.ic_tile_04),
    AppIcon(5, "Blush", 2, R.drawable.ic_tile_05),
    AppIcon(6, "Rose glass", 2, R.drawable.ic_tile_06),
    AppIcon(7, "Sky", 3, R.drawable.ic_tile_07),
    AppIcon(8, "Navy glass", 3, R.drawable.ic_tile_08),
    AppIcon(9, "Peach", 4, R.drawable.ic_tile_09),
    AppIcon(10, "Cocoa glass", 4, R.drawable.ic_tile_10),
    AppIcon(11, "Lilac", 0, R.drawable.ic_tile_11),
    AppIcon(12, "Violet glass", 0, R.drawable.ic_tile_12),
    AppIcon(13, "Aqua", 5, R.drawable.ic_tile_13),
    AppIcon(14, "Teal glass", 5, R.drawable.ic_tile_14),
    AppIcon(15, "Silver", 6, R.drawable.ic_tile_15),
    AppIcon(16, "Graphite glass", 6, R.drawable.ic_tile_16),
)

private fun alias(ctx: Context, index: Int) = ComponentName(ctx.packageName, "%s.Icon%02d".format(ctx.packageName, index))

/** Which launcher icon is active. Icon 1 is the manifest default, so "default" state means icon 1. */
fun currentIcon(ctx: Context): Int {
    val pm = ctx.packageManager
    for (i in 1..16) {
        val st = runCatching { pm.getComponentEnabledSetting(alias(ctx, i)) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        if (st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return i
    }
    return 1
}

/** Enables the chosen alias first, then disables the rest, so there is never a moment with no launcher entry. */
fun setAppIcon(ctx: Context, index: Int) {
    val pm = ctx.packageManager
    pm.setComponentEnabledSetting(alias(ctx, index), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    for (i in 1..16) if (i != index) {
        pm.setComponentEnabledSetting(alias(ctx, i), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
}
