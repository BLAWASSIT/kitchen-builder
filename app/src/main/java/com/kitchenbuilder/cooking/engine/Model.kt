package com.kitchenbuilder.cooking.engine

/** A cell of the kitchen grid. Row 0 is the walkway along the counter. */
data class Cell(val x: Int, val y: Int) {
    fun neighbors() = listOf(Cell(x + 1, y), Cell(x - 1, y), Cell(x, y + 1), Cell(x, y - 1))
}

/** Things the chef can hold or hand to a customer. */
enum class Item(val price: Int) {
    PATTY(0), BURNT(0), BURGER(8), FRIES(4), COLA(3),
    PIZZA(12), SUSHI(10), TEA(3), COFFEE(4), CROISSANT(5), STEAK(15)
}

enum class StationKind(
    /** Item produced by a cooker, or null for stations that work on what the chef holds. */
    val produces: Item?,
    val cookSeconds: Double,
    /** Seconds after which a finished item burns, or null when it never burns. */
    val burnSeconds: Double?,
    val slots: Int,
) {
    GRILL(Item.PATTY, 4.0, 9.0, 2),
    BUN_BOARD(null, 0.0, null, 0),
    FRYER(Item.FRIES, 5.0, null, 2),
    DRINKS(Item.COLA, 2.5, null, 1),
    OVEN(Item.PIZZA, 8.0, 16.0, 2),
    SUSHI_BOARD(Item.SUSHI, 3.0, null, 1),
    TEA_POT(Item.TEA, 3.0, null, 1),
    COFFEE_MACHINE(Item.COFFEE, 3.5, null, 1),
    PASTRY_CASE(Item.CROISSANT, 1.5, null, 1),
    STEAK_GRILL(Item.STEAK, 7.0, 13.0, 2),
    TRASH(null, 0.0, null, 0),
}

/** A station placed on the grid. [level] comes from upgrades: each level cooks 15% faster and adds a slot at level 2. */
data class Placed(val kind: StationKind, val cell: Cell, val level: Int = 0)

/** Grid of [width] x [height] cells. Row 0 is walkway; stations may only sit in rows 1 until height-1. */
data class Layout(
    val width: Int,
    val height: Int,
    val stations: List<Placed>,
    /** Cells that are blocked by pillars and can hold nothing. */
    val pillars: Set<Cell> = emptySet(),
) {
    fun inside(c: Cell) = c.x in 0 until width && c.y in 0 until height
    fun stationAt(c: Cell) = stations.firstOrNull { it.cell == c }
    fun walkable(c: Cell) = inside(c) && c !in pillars && stationAt(c) == null

    fun moved(kind: StationKind, to: Cell): Layout =
        copy(stations = stations.map { if (it.kind == kind) it.copy(cell = to) else it })

    fun swapped(a: Cell, b: Cell): Layout = copy(stations = stations.map {
        when (it.cell) { a -> it.copy(cell = b); b -> it.copy(cell = a); else -> it }
    })

    /** Problems with this layout, empty when it can be played. */
    fun problems(): List<String> {
        val out = mutableListOf<String>()
        val seen = HashSet<Cell>()
        for (s in stations) {
            if (!inside(s.cell)) out += "${s.kind} is outside the kitchen"
            if (s.cell.y == 0) out += "${s.kind} blocks the walkway"
            if (s.cell in pillars) out += "${s.kind} is on a pillar"
            if (!seen.add(s.cell)) out += "two stations share ${s.cell}"
        }
        if (out.isNotEmpty()) return out
        val reach = Paths.reachable(this)
        for (s in stations) if (s.cell.neighbors().none { it in reach }) out += "the chef can't reach ${s.kind}"
        return out
    }
}

/** One recipe step for an item: which station makes it and, for assembled items, what the chef must bring. */
object Recipes {
    /** Items the chef must hold to assemble [item] at a holder-type station, e.g. a burger is a patty at the bun board. */
    fun assembledFrom(item: Item): Pair<Item, StationKind>? = when (item) {
        Item.BURGER -> Item.PATTY to StationKind.BUN_BOARD
        else -> null
    }

    fun cookerFor(item: Item): StationKind? = StationKind.entries.firstOrNull { it.produces == item }
}
