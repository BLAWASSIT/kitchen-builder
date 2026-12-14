package com.kitchenbuilder.cooking.engine

import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class Restaurant(
    val id: Int,
    val width: Int,
    val height: Int,
    val pillars: Set<Cell>,
    /** Starting position of every station; the player can move them from day 3 on. */
    val start: Map<StationKind, Cell>,
    /** Menu items, in the order they unlock. */
    val menu: List<Item>,
    val places: Int,
) {
    fun defaultLayout(levels: Map<StationKind, Int> = emptyMap()) =
        Layout(width, height, start.map { (k, c) -> Placed(k, c, levels[k] ?: 0) }, pillars)
}

object Days {
    const val PER_RESTAURANT = 20
    const val TOTAL = 100
    /** Day on which moving stations unlocks. */
    const val LAYOUT_DAY = 3
    /** First day that may show an interstitial ad. */
    const val FIRST_AD_DAY = 6

    val restaurants = listOf(
        Restaurant(
            0, 5, 4, emptySet(),
            mapOf(
                StationKind.GRILL to Cell(1, 1), StationKind.PLATE to Cell(2, 1), StationKind.TOASTER to Cell(3, 1),
                StationKind.FRIDGE to Cell(4, 2), StationKind.TRASH to Cell(2, 3), StationKind.DRINKS to Cell(0, 3),
                // The fryer starts far from the counter on purpose: day 3 teaches moving it.
                StationKind.FRYER to Cell(4, 3),
            ),
            listOf(Item.BURGER, Item.FRIES, Item.COLA, Item.CHEESEBURGER), 4,
        ),
        Restaurant(
            1, 5, 4, setOf(Cell(2, 2)),
            mapOf(
                StationKind.OVEN to Cell(1, 1), StationKind.DOUGH_TRAY to Cell(0, 3), StationKind.DRINKS to Cell(3, 1),
                StationKind.FRYER to Cell(4, 2), StationKind.TRASH to Cell(4, 3),
            ),
            listOf(Item.PIZZA, Item.COLA, Item.FRIES), 4,
        ),
        Restaurant(
            2, 4, 4, emptySet(),
            mapOf(
                StationKind.RICE_COOKER to Cell(1, 1), StationKind.PLATE to Cell(2, 1), StationKind.FISH_BOX to Cell(3, 2),
                StationKind.TEA_POT to Cell(0, 3), StationKind.TRASH to Cell(3, 3),
            ),
            listOf(Item.SUSHI, Item.TEA), 3,
        ),
        Restaurant(
            3, 5, 4, setOf(Cell(1, 3)),
            mapOf(
                StationKind.DOUGH_TRAY to Cell(1, 1), StationKind.TEA_POT to Cell(2, 1), StationKind.PASTRY_OVEN to Cell(3, 1),
                StationKind.COFFEE_MACHINE to Cell(4, 3), StationKind.TRASH to Cell(0, 3),
            ),
            listOf(Item.COFFEE, Item.CROISSANT, Item.TEA), 4,
        ),
        Restaurant(
            4, 5, 4, setOf(Cell(2, 3)),
            mapOf(
                StationKind.STEAK_GRILL to Cell(1, 1), StationKind.PLATE to Cell(2, 1), StationKind.FRYER to Cell(3, 1),
                StationKind.DRINKS to Cell(0, 3), StationKind.TEA_POT to Cell(4, 2), StationKind.TRASH to Cell(1, 3),
            ),
            listOf(Item.STEAK, Item.STEAK_FRIES, Item.COLA, Item.TEA), 4,
        ),
    )

    fun restaurantOf(day: Int) = restaurants[((day - 1) / PER_RESTAURANT).coerceIn(0, restaurants.lastIndex)]

    /** Menu items available on [day]. */
    fun menuOf(day: Int): List<Item> {
        val r = restaurantOf(day)
        val k = (day - 1) % PER_RESTAURANT
        val count = when {
            r.id == 0 -> when { day == 1 -> 1; day < 4 -> 2; day < 8 -> 3; else -> 4 }
            k < 2 -> 1
            k < 5 -> 2
            k < 10 -> 3
            else -> r.menu.size
        }
        return r.menu.take(count)
    }

    /** The guests of [day], without targets. */
    fun guests(day: Int): List<Guest> {
        val rnd = Random(day * 7919L + 17)
        val r = restaurantOf(day)
        val k = (day - 1) % PER_RESTAURANT
        val menu = menuOf(day)
        val n = when (day) { 1 -> 4; 2 -> 5; 3 -> 6; else -> 6 + k / 3 + r.id / 2 }
        val maxItems = min(3, 1 + k / 6 + if (r.id > 0) 1 else 0).coerceAtMost(menu.size)
        val patience = max(24.0, 36.0 - k * 0.4 - r.id * 1.0)
        var t = 1.0
        return List(n) {
            val size = if (day <= 2) 1 else 1 + rnd.nextInt(maxItems)
            val order = ArrayList<Item>()
            while (order.size < size) {
                val item = menu[rnd.nextInt(menu.size)]
                // One plated dish per order at most: each one takes several trips to the plate.
                val plated = Recipes.plated.containsKey(item)
                if (plated && order.any { Recipes.plated.containsKey(it) }) { if (menu.all { Recipes.plated.containsKey(it) }) break else continue }
                if (order.count { it == item } < 2) order += item
            }
            order.sortBy { it.ordinal }
            Guest(t, order, patience).also {
                // Plated dishes take several trips, so their guests come a little further apart.
                val slow = if (order.any { Recipes.plated.containsKey(it) }) 1.35 else 1.0
                t += max(3.8, 7.5 - k * 0.12 - r.id * 0.3) * slow * (0.7 + rnd.nextDouble() * 0.6)
            }
        }
    }

    /**
     * The full spec of [day] with the given layout. Targets come from the bot playing the starting layout, so a player
     * who improves the layout or queues taps can beat them.
     */
    fun spec(day: Int, layout: Layout? = null): DaySpec {
        val r = restaurantOf(day)
        val guests = guests(day)
        val seconds = (guests.last().arrive + 30.0).roundToInt().toDouble()
        val base = DaySpec(day, r.id, r.defaultLayout(), guests, seconds, listOf(0, 0, 0), r.places)
        val botCoins = Bot.play(base).coins
        val scale = if (day <= LAYOUT_DAY) listOf(0.45, 0.65, 0.85) else listOf(0.55, 0.8, 1.0)
        val targets = scale.map { max(1, (botCoins * it).roundToInt()) }
        return base.copy(layout = layout ?: base.layout, targets = targets)
    }
}
