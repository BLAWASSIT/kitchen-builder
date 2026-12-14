package com.kitchenbuilder.cooking

import android.content.Context
import com.kitchenbuilder.cooking.engine.Cell
import com.kitchenbuilder.cooking.engine.Days
import com.kitchenbuilder.cooking.engine.Layout
import com.kitchenbuilder.cooking.engine.Placed
import com.kitchenbuilder.cooking.engine.StationKind
import java.time.LocalDate

/** Saved progress: days, stars, coins, upgrades, kitchen layouts and the purchase. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kitchen_builder", Context.MODE_PRIVATE)

    /** Highest day the player may play. */
    var unlocked: Int
        get() = sp.getInt("unlocked", 1)
        set(v) = sp.edit().putInt("unlocked", v.coerceAtMost(Days.TOTAL)).apply()

    var coins: Int
        get() = sp.getInt("coins", 0)
        set(v) = sp.edit().putInt("coins", v.coerceAtLeast(0)).apply()

    var adsRemoved: Boolean
        get() = sp.getBoolean("ads_removed", false)
        set(v) = sp.edit().putBoolean("ads_removed", v).apply()

    /** Won days since the last interstitial. */
    var daysSinceAd: Int
        get() = sp.getInt("days_since_ad", 0)
        set(v) = sp.edit().putInt("days_since_ad", v).apply()

    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()

    fun stars(day: Int): Int = sp.getInt("stars_$day", 0)

    fun recordStars(day: Int, stars: Int) {
        if (stars > stars(day)) sp.edit().putInt("stars_$day", stars).apply()
    }

    fun totalStars(): Int = (1..Days.TOTAL).sumOf { stars(it) }

    fun level(kind: StationKind): Int = sp.getInt("lvl_${kind.name}", 0)

    fun setLevel(kind: StationKind, level: Int) = sp.edit().putInt("lvl_${kind.name}", level).apply()

    /** Extra seconds of customer patience bought in the shop. */
    var comfort: Int
        get() = sp.getInt("comfort", 0)
        set(v) = sp.edit().putInt("comfort", v).apply()

    /** Date of the last free upgrade from a rewarded ad. */
    var freeUpgradeDay: Int
        get() = sp.getInt("free_upgrade_day", 0)
        set(v) = sp.edit().putInt("free_upgrade_day", v).apply()

    fun freeUpgradeAvailable() = freeUpgradeDay != todayKey()

    var seenLayoutTutorial: Boolean
        get() = sp.getBoolean("seen_layout_tutorial", false)
        set(v) = sp.edit().putBoolean("seen_layout_tutorial", v).apply()

    /** The player's kitchen for [restaurant], with current upgrade levels. */
    fun layout(restaurant: Int): Layout {
        val r = Days.restaurants[restaurant]
        val base = r.defaultLayout()
        val saved = sp.getString("layout2_$restaurant", null)
        val cells = HashMap<StationKind, Cell>()
        saved?.split(';')?.forEach { part ->
            val bits = part.split(':', ',')
            if (bits.size == 3) runCatching { cells[StationKind.valueOf(bits[0])] = Cell(bits[1].toInt(), bits[2].toInt()) }
        }
        val layout = base.copy(stations = base.stations.map { p ->
            Placed(p.kind, cells[p.kind] ?: p.cell, level(p.kind))
        })
        return if (layout.problems().isEmpty()) layout else base.copy(stations = base.stations.map { it.copy(level = level(it.kind)) })
    }

    fun saveLayout(restaurant: Int, layout: Layout) {
        val text = layout.stations.joinToString(";") { "${it.kind.name}:${it.cell.x},${it.cell.y}" }
        sp.edit().putString("layout2_$restaurant", text).apply()
    }

    companion object {
        const val MAX_LEVEL = 3
        const val MAX_COMFORT = 3
        fun upgradeCost(level: Int) = when (level) { 0 -> 60; 1 -> 160; else -> 320 }
        fun comfortCost(level: Int) = when (level) { 0 -> 80; 1 -> 200; else -> 400 }
        fun todayKey(): Int = LocalDate.now().let { it.year * 10000 + it.monthValue * 100 + it.dayOfMonth }
    }
}
