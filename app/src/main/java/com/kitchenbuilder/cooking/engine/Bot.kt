package com.kitchenbuilder.cooking.engine

/**
 * A simple greedy player. It sets the star targets of each day and checks in tests that every day can be played.
 * It only taps when the chef is idle, so a quick human who queues taps can beat it.
 */
class Bot(private val g: Game) {
    private val byKind = g.stations.values.groupBy { it.placed.kind }

    fun act() {
        if (g.queue.isNotEmpty() || g.nextCell != null) return
        decide()?.let { g.tap(it) }
    }

    private fun decide(): Action? {
        val now = g.now
        val customers = g.customers().sortedBy { it.patienceLeft(now) }
        // 0. Save food that is about to burn.
        if (g.hands.size < Game.HANDS) for (s in g.stations.values) for (p in s.pots) {
            val burn = s.burnSeconds ?: continue
            if (p.item != null && p.item != Item.BURNT && s.isReady(p, now) && now - p.started > burn - 4.0) return Action.Use(s.placed.cell)
        }
        // 1. Hand over anything a customer is waiting for.
        for (c in customers) if (g.hands.any { it in c.missing }) return Action.Serve(c.place)
        // 2. Get rid of burnt or useless food.
        val needed = customers.flatMap { it.missing }
        val useless = g.hands.firstOrNull { h -> h == Item.BURNT || (h != Item.PATTY && h !in needed) }
        if (useless != null) byKind[StationKind.TRASH]?.firstOrNull()?.let { return Action.Use(it.placed.cell) }
        if (g.hands.contains(Item.PATTY) && Item.BURGER in needed) station(StationKind.BUN_BOARD)?.let { return it }
        // 3. Pick up ready food that is needed, or burnt food blocking a pot.
        val wanted = needed.map { Recipes.assembledFrom(it)?.first ?: it }
        if (g.hands.size < Game.HANDS) {
            for (s in g.stations.values) for (p in s.pots) {
                val item = p.item ?: continue
                if (item == Item.BURNT && byKind[StationKind.TRASH] != null) return Action.Use(s.placed.cell)
                if (s.isReady(p, now) && item in wanted && countOf(item) <= wanted.count { it == item }) return Action.Use(s.placed.cell)
            }
        }
        // 4. Start cooking what is short.
        for (item in wanted.distinct()) {
            val have = g.inPots(item) + g.hands.count { it == item || Recipes.assembledFrom(it)?.first == item }
            if (have >= wanted.count { it == item }) continue
            val kind = Recipes.cookerFor(item) ?: continue
            val s = byKind[kind]?.firstOrNull { st -> st.pots.any { it.item == null } } ?: continue
            return Action.Use(s.placed.cell)
        }
        return null
    }

    private fun countOf(item: Item) = g.hands.count { it == item }

    private fun station(kind: StationKind) = byKind[kind]?.firstOrNull()?.let { Action.Use(it.placed.cell) }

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
