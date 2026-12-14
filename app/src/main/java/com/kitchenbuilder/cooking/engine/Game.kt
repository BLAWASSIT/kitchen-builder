package com.kitchenbuilder.cooking.engine

import kotlin.math.pow
import kotlin.math.roundToInt

/** A customer of the day, as planned by the day's script. */
data class Guest(val arrive: Double, val order: List<Item>, val patience: Double)

/** Everything needed to play one day. */
data class DaySpec(
    val day: Int,
    val restaurant: Int,
    val layout: Layout,
    val guests: List<Guest>,
    val seconds: Double,
    /** Coins needed for 1, 2 and 3 stars. */
    val targets: List<Int>,
    val counterPlaces: Int = 4,
    val chefSpeed: Double = 3.2,
)

sealed interface Action {
    data class Use(val cell: Cell) : Action
    data class Serve(val place: Int) : Action
}

sealed interface Event {
    data class Started(val station: Cell, val item: Item) : Event
    data class PickedUp(val item: Item) : Event
    data class Burnt(val station: Cell) : Event
    data class Plated(val station: Cell, val item: Item) : Event
    data class Trashed(val item: Item) : Event
    data class Gave(val place: Int, val item: Item) : Event
    data class Paid(val place: Int, val coins: Int, val tip: Int) : Event
    data class Left(val place: Int) : Event
    data class Arrived(val place: Int) : Event
    data object Refused : Event
    data object DayOver : Event
}

/** One cooking slot of a station. */
class Pot(var item: Item? = null, var started: Double = 0.0)

class StationState(val placed: Placed) {
    val cookSeconds = placed.kind.cookSeconds * 0.85.pow(placed.level)
    val burnSeconds = placed.kind.burnSeconds?.let { it * 0.85.pow(placed.level) + 1.5 * placed.level }
    val pots = List(if (!placed.kind.isCooker) 0 else placed.kind.slots + if (placed.level >= 2) 1 else 0) { Pot() }
    /** What lies on a plate station. */
    val plate = ArrayList<Item>(3)

    fun progress(p: Pot, now: Double): Double = if (p.item == null) 0.0 else (now - p.started) / cookSeconds
    fun isReady(p: Pot, now: Double) = p.item != null && now - p.started >= cookSeconds
    fun isBurnt(p: Pot, now: Double) = p.item != null && burnSeconds != null && now - p.started >= burnSeconds
}

class Customer(val guest: Guest, val place: Int, val seated: Double, val patience: Double) {
    val missing: MutableList<Item> = guest.order.toMutableList()
    var left = 0.0
    fun patienceLeft(now: Double) = (patience - (now - seated)).coerceAtLeast(0.0)
    fun mood(now: Double) = patienceLeft(now) / patience
}

/**
 * The simulation of one day. It is deterministic: the same spec and the same taps at the same times give the same
 * result. Call [step] with small time steps and [tap] when the player taps a station or a customer.
 */
class Game(val spec: DaySpec, val patienceBonus: Double = 0.0) {
    val layout = spec.layout
    var now = 0.0; private set
    var chef: Cell = Paths.slotCell(layout, spec.counterPlaces / 2, spec.counterPlaces); private set
    /** 0 until 1 progress towards the next cell of the path, for smooth drawing. */
    var stepProgress = 0.0; private set
    val hands = ArrayList<Item>(2)
    val queue = ArrayDeque<Action>()
    private var path: List<Cell> = emptyList()
    private var pathIndex = 0
    val stations: Map<Cell, StationState> = layout.stations.associate { it.cell to StationState(it) }
    val places = arrayOfNulls<Customer>(spec.counterPlaces)
    private val waiting = ArrayDeque<Guest>()
    private var nextGuest = 0
    var coins = 0; private set
    var tips = 0; private set
    var served = 0; private set
    var lost = 0; private set
    var burnt = 0; private set
    var over = false; private set
    val events = ArrayList<Event>()
    /** How many times the chef stepped on each cell, for the walk map. */
    val heat = IntArray(layout.width * layout.height)
    var stepsWalked = 0; private set

    val nextCell: Cell? get() = if (pathIndex < path.size) path[pathIndex] else null
    val guestsTotal get() = spec.guests.size
    val stars get() = spec.targets.count { coins >= it }
    val timeLeft get() = (deadline - now).coerceAtLeast(0.0)

    fun drainEvents(): List<Event> = ArrayList(events).also { events.clear() }

    /** Queue an action. Returns false when the queue is full or the target is not a station or a counter place. */
    fun tap(action: Action): Boolean {
        if (over || queue.size >= MAX_QUEUE) return false
        when (action) {
            is Action.Use -> if (action.cell !in stations) return false
            is Action.Serve -> if (action.place !in places.indices) return false
        }
        queue.addLast(action)
        return true
    }

    /** End of the day, moved later by a Second chance. */
    var deadline = spec.seconds; private set
    /** True when time ran out below 1 star and a Second chance can still be offered. */
    var awaitingChance = false; private set
    var usedChance = false; private set

    fun step(dt: Double) {
        if (over || awaitingChance) return
        now += dt
        admitGuests()
        tickCustomers()
        moveChef(dt)
        val allDone = nextGuest >= spec.guests.size && waiting.isEmpty() && places.all { it == null }
        if (allDone) finish()
        else if (now >= deadline) {
            if (stars == 0 && !usedChance) awaitingChance = true else finish()
        }
    }

    /** Rewarded Second chance: more time and full patience for everyone at the counter. */
    fun secondChance(seconds: Double = 20.0) {
        if (!awaitingChance) return
        awaitingChance = false; usedChance = true
        deadline = now + seconds
        for (i in places.indices) places[i]?.let { places[i] = Customer(it.guest, i, now, it.patience).also { n -> n.missing.clear(); n.missing += it.missing } }
    }

    /** Close the day: whoever is still waiting leaves without paying. */
    fun finish() {
        if (over) return
        awaitingChance = false
        for (i in places.indices) places[i]?.let { lost++; places[i] = null; events += Event.Left(i) }
        lost += waiting.size + (spec.guests.size - nextGuest)
        waiting.clear(); nextGuest = spec.guests.size
        over = true
        events += Event.DayOver
    }

    private fun admitGuests() {
        while (nextGuest < spec.guests.size && spec.guests[nextGuest].arrive <= now) waiting.addLast(spec.guests[nextGuest++])
        while (waiting.isNotEmpty()) {
            val free = places.indexOfFirst { it == null }
            if (free < 0) break
            val g = waiting.removeFirst()
            places[free] = Customer(g, free, now, g.patience + patienceBonus)
            events += Event.Arrived(free)
        }
    }

    private fun tickCustomers() {
        for (i in places.indices) {
            val c = places[i] ?: continue
            if (c.patienceLeft(now) <= 0.0) { places[i] = null; lost++; events += Event.Left(i) }
        }
        for (s in stations.values) for (p in s.pots) {
            if (p.item != null && p.item != Item.BURNT && s.isBurnt(p, now)) {
                p.item = Item.BURNT; burnt++; events += Event.Burnt(s.placed.cell)
            }
        }
    }

    private fun moveChef(dt: Double) {
        if (pathIndex >= path.size) {
            val a = queue.firstOrNull() ?: return
            val goals = when (a) {
                is Action.Use -> Paths.useCells(layout, a.cell)
                is Action.Serve -> setOf(Paths.slotCell(layout, a.place, spec.counterPlaces))
            }
            val p = Paths.path(layout, chef, goals)
            if (p == null) { queue.removeFirst(); events += Event.Refused; return }
            path = p; pathIndex = 0; stepProgress = 0.0
            if (p.isEmpty()) { perform(queue.removeFirst()); return }
        }
        stepProgress += dt * spec.chefSpeed
        while (stepProgress >= 1.0 && pathIndex < path.size) {
            stepProgress -= 1.0
            chef = path[pathIndex++]
            stepsWalked++
            heat[chef.y * layout.width + chef.x]++
        }
        if (pathIndex >= path.size) {
            stepProgress = 0.0
            queue.removeFirstOrNull()?.let { perform(it) }
        }
    }

    private fun perform(a: Action) {
        when (a) {
            is Action.Serve -> serve(a.place)
            is Action.Use -> use(stations.getValue(a.cell))
        }
    }

    private fun serve(place: Int) {
        val c = places[place] ?: return run { events += Event.Refused }
        var gave = false
        val it = hands.iterator()
        while (it.hasNext()) {
            val item = it.next()
            if (c.missing.remove(item)) { it.remove(); gave = true; events += Event.Gave(place, item) }
        }
        if (!gave) { events += Event.Refused; return }
        if (c.missing.isEmpty()) {
            val price = c.guest.order.sumOf { it.price }
            val tip = (price * 0.5 * c.mood(now)).roundToInt()
            coins += price + tip; tips += tip; served++
            places[place] = null
            events += Event.Paid(place, price, tip)
        }
    }

    private fun use(s: StationState) {
        when (s.placed.kind) {
            StationKind.TRASH -> {
                val drop = hands.firstOrNull { it == Item.BURNT } ?: hands.firstOrNull()
                if (drop == null) events += Event.Refused else { hands.remove(drop); events += Event.Trashed(drop) }
            }
            StationKind.PLATE -> {
                var added = false
                for (item in ArrayList(hands)) {
                    if (Recipes.canGrow(s.plate + item)) { s.plate += item; hands.remove(item); added = true; events += Event.Plated(s.placed.cell, item) }
                }
                if (added) return
                val dish = Recipes.dishOf(s.plate)
                when {
                    dish != null && hands.size < HANDS -> { s.plate.clear(); hands += dish; events += Event.PickedUp(dish) }
                    // With empty hands, a tap takes the last ingredient back, to undo a mistake.
                    s.plate.isNotEmpty() && hands.isEmpty() -> { val back = s.plate.removeAt(s.plate.lastIndex); hands += back; events += Event.PickedUp(back) }
                    else -> events += Event.Refused
                }
            }
            else -> {
                val kind = s.placed.kind
                if (kind.isSource) {
                    if (hands.size < HANDS) { hands += kind.produces!!; events += Event.PickedUp(kind.produces) } else events += Event.Refused
                    return
                }
                val done = s.pots.firstOrNull { it.item != null && it.item != Item.BURNT && s.isReady(it, now) }
                    ?: s.pots.firstOrNull { it.item == Item.BURNT }
                if (done != null && hands.size < HANDS) {
                    hands += done.item!!; events += Event.PickedUp(done.item!!); done.item = null
                    return
                }
                val empty = s.pots.firstOrNull { it.item == null }
                if (empty != null && (kind.input == null || hands.remove(kind.input))) {
                    empty.item = kind.produces; empty.started = now
                    events += Event.Started(s.placed.cell, empty.item!!)
                } else events += Event.Refused
            }
        }
    }

    /** The plate station, if the kitchen has one. */
    val plate: StationState? get() = stations.values.firstOrNull { it.placed.kind == StationKind.PLATE }

    /** Items that are cooking or ready at all stations, not burnt. */
    fun inPots(item: Item): Int = stations.values.sumOf { s -> s.pots.count { it.item == item } }

    fun customers(): List<Customer> = places.filterNotNull()

    companion object {
        const val MAX_QUEUE = 4
        const val HANDS = 3
    }
}
