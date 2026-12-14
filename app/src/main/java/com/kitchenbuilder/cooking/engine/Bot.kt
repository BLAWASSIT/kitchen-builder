package com.kitchenbuilder.cooking.engine

/**
 * A simple greedy player. It sets the star targets of each day, checks in tests that every day can be played, and
 * shows the tutorial hand where to tap next. It only decides when the chef is idle, so a quick human who queues taps
 * can beat it.
 */
class Bot(private val g: Game) {
    private val byKind = g.stations.values.groupBy { it.placed.kind }
    /** True when what lies on the plate fits no dish anyone wants, so it should come off. */
    private var plateStuck = false

    fun act() {
        if (g.queue.isNotEmpty() || g.nextCell != null) return
        suggest()?.let { g.tap(it) }
    }

    /** The next useful tap, or null to wait. */
    fun suggest(): Action? {
        val now = g.now
        val customers = g.customers().sortedBy { it.patienceLeft(now) }
        val handsFree = g.hands.size < Game.HANDS
        // 0. Save food that is about to burn.
        if (handsFree) for (s in g.stations.values) for (p in s.pots) {
            val burn = s.burnSeconds ?: continue
            if (p.item != null && p.item != Item.BURNT && s.isReady(p, now) && now - p.started > burn - 4.0) return Action.Use(s.placed.cell)
        }
        // 1. Hand over anything a customer is waiting for.
        for (c in customers) if (g.hands.any { it in c.missing }) return Action.Serve(c.place)
        // 2. Clear burnt food from pots and hands, and drop what nobody needs.
        val trash = byKind[StationKind.TRASH]?.firstOrNull()?.placed?.cell
        val needs = customers.flatMap { it.missing }
        val useful = needs.flatMap { closure(it) }.toSet()
        if (trash != null && g.hands.any { it == Item.BURNT || it !in useful }) return Action.Use(trash)
        if (handsFree) for (s in g.stations.values) if (s.pots.any { it.item == Item.BURNT }) return Action.Use(s.placed.cell)
        // 3. Work towards the most urgent missing dishes.
        val stock = Stock(g)
        val onPlate = stock.onPlate.toList()
        plateStuck = onPlate.isNotEmpty() && needs.none { n -> Recipes.plated[n]?.let { Recipes.contains(it, onPlate) } == true }
        for (dish in needs) {
            val r = obtain(dish, stock, 0)
            if (r is Step.Do) return r.action
        }
        // 4. Hands full and nothing to do: drop an ingredient so the chef can move on.
        if (g.hands.size >= Game.HANDS && trash != null) return Action.Use(trash)
        return null
    }

    /** [item] and everything it is made from. */
    private fun closure(item: Item): List<Item> {
        val parts = Recipes.plated[item] ?: listOfNotNull(Recipes.stationFor(item)?.input)
        return listOf(item) + parts.flatMap { closure(it) }
    }

    private sealed interface Step {
        data class Do(val action: Action) : Step
        data object Wait : Step
        data object Have : Step
    }

    /** What is already made, cooking or held, so two needs never count on the same patty. */
    private class Stock(g: Game) {
        val inHands = g.hands.toMutableList()
        val readyAt = HashMap<Item, MutableList<Cell>>()
        val cooking = HashMap<Item, Int>()
        val onPlate = g.plate?.plate?.toMutableList() ?: mutableListOf()
        /** Set once one need has claimed the plate in this decision. */
        var plateClaimed = false

        init {
            for (s in g.stations.values) for (p in s.pots) {
                val item = p.item ?: continue
                if (item == Item.BURNT) continue
                if (s.isReady(p, g.now)) readyAt.getOrPut(item) { mutableListOf() } += s.placed.cell
                else cooking[item] = (cooking[item] ?: 0) + 1
            }
        }
    }

    private fun obtain(item: Item, st: Stock, depth: Int): Step {
        if (depth > 4) return Step.Wait
        if (st.inHands.remove(item)) return Step.Have
        // Keep one hand free for a finished dish, so the plate never gets stuck.
        val handsFree = g.hands.size < Game.HANDS - 1
        val canTakeDish = g.hands.size < Game.HANDS
        st.readyAt[item]?.let { cells ->
            if (cells.isNotEmpty()) { val c = cells.removeAt(0); return if (handsFree) Step.Do(Action.Use(c)) else Step.Wait }
        }
        val cooking = st.cooking[item] ?: 0
        if (cooking > 0) { st.cooking[item] = cooking - 1; return Step.Wait }

        val recipe = Recipes.plated[item]
        val plateCell = g.plate?.placed?.cell
        if (recipe != null) {
            plateCell ?: return Step.Wait
            val plate = st.onPlate
            val fits = Recipes.contains(recipe, plate)
            if (st.plateClaimed || !fits) {
                // The plate is busy with another dish. Take it off only when it fits nothing anyone wants,
                // otherwise just get this dish's parts cooking.
                if (!st.plateClaimed && plateStuck && (g.hands.isEmpty() || (Recipes.dishOf(plate) != null && canTakeDish))) { st.plateClaimed = true; return Step.Do(Action.Use(plateCell)) }
                for (part in recipe) {
                    val r = obtain(part, st, depth + 1)
                    if (r is Step.Do && (r.action as? Action.Use)?.cell != plateCell) return r
                }
                return Step.Wait
            }
            st.plateClaimed = true
            if (Recipes.sameItems(plate, recipe)) { plate.clear(); return if (canTakeDish) Step.Do(Action.Use(plateCell)) else Step.Wait }
            val missing = recipe.toMutableList().also { m -> plate.forEach { m.remove(it) } }
            plate.clear()
            var waiting = false
            for (part in missing) {
                when (val r = obtain(part, st, depth + 1)) {
                    is Step.Do -> return r
                    Step.Wait -> waiting = true
                    Step.Have -> return Step.Do(Action.Use(plateCell))
                }
            }
            return if (waiting) Step.Wait else Step.Do(Action.Use(plateCell))
        }

        val kind = Recipes.stationFor(item) ?: return Step.Wait
        val stations = byKind[kind] ?: return Step.Wait
        if (kind.isSource) return if (handsFree) Step.Do(Action.Use(stations.first().placed.cell)) else Step.Wait
        val free = stations.firstOrNull { s -> s.pots.any { it.item == null } } ?: return Step.Wait
        val input = kind.input ?: return Step.Do(Action.Use(free.placed.cell))
        return when (val r = obtain(input, st, depth + 1)) {
            Step.Have -> Step.Do(Action.Use(free.placed.cell))
            else -> r
        }
    }

    companion object {
        /** Plays a whole day and returns the finished game. */
        fun play(spec: DaySpec, dt: Double = 1.0 / 30): Game {
            val g = Game(spec)
            val bot = Bot(g)
            while (!g.over) {
                bot.act()
                g.step(dt)
                if (g.awaitingChance) g.finish()
            }
            return g
        }
    }
}
