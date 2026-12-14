package com.kitchenbuilder.cooking.engine

/** A cell of the kitchen grid. Row 0 is the walkway along the counter. */
data class Cell(val x: Int, val y: Int) {
    fun neighbors() = listOf(Cell(x + 1, y), Cell(x - 1, y), Cell(x, y + 1), Cell(x, y - 1))
}

/** Things the chef can hold or hand to a customer. Price 0 means an ingredient, not a dish. */
enum class Item(val price: Int) {
    PATTY(0), TOAST(0), CHEESE(0), DOUGH(0), RICE(0), FISH(0), BURNT(0),
    BURGER(9), CHEESEBURGER(12), FRIES(4), COLA(3),
    PIZZA(12), SUSHI(11), TEA(3), COFFEE(4), CROISSANT(6), STEAK(14), STEAK_FRIES(19);

    val isDish get() = price > 0
}

enum class StationKind(
    /** Item the station makes, or null for the plate and the trash. */
    val produces: Item?,
    val cookSeconds: Double,
    /** Seconds after which a finished item burns, or null when it never burns. */
    val burnSeconds: Double?,
    val slots: Int,
    /** Ingredient the chef must bring to start cooking, if any. */
    val input: Item? = null,
) {
    GRILL(Item.PATTY, 4.0, 10.0, 2),
    TOASTER(Item.TOAST, 2.5, 9.0, 2),
    FRIDGE(Item.CHEESE, 0.0, null, 0),
    PLATE(null, 0.0, null, 0),
    FRYER(Item.FRIES, 5.0, null, 2),
    DRINKS(Item.COLA, 2.5, null, 1),
    DOUGH_TRAY(Item.DOUGH, 0.0, null, 0),
    OVEN(Item.PIZZA, 7.0, 15.0, 2, input = Item.DOUGH),
    RICE_COOKER(Item.RICE, 3.0, null, 2),
    FISH_BOX(Item.FISH, 0.0, null, 0),
    TEA_POT(Item.TEA, 3.0, null, 1),
    COFFEE_MACHINE(Item.COFFEE, 3.5, null, 1),
    PASTRY_OVEN(Item.CROISSANT, 4.0, 11.0, 2, input = Item.DOUGH),
    STEAK_GRILL(Item.STEAK, 6.0, 13.0, 2),
    TRASH(null, 0.0, null, 0);

    /** A source hands out its item at once and never runs out, like the fridge. */
    val isSource get() = produces != null && cookSeconds == 0.0
    val isCooker get() = produces != null && cookSeconds > 0.0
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

object Recipes {
    /** Dishes put together on the plate, from the ingredients listed. */
    val plated: Map<Item, List<Item>> = mapOf(
        Item.BURGER to listOf(Item.TOAST, Item.PATTY),
        Item.CHEESEBURGER to listOf(Item.TOAST, Item.PATTY, Item.CHEESE),
        Item.SUSHI to listOf(Item.RICE, Item.FISH),
        Item.STEAK_FRIES to listOf(Item.STEAK, Item.FRIES),
    )

    fun stationFor(item: Item): StationKind? = StationKind.entries.firstOrNull { it.produces == item }

    /** Station kinds needed to make [item], including everything it is made from. */
    fun stationsFor(item: Item): Set<StationKind> {
        plated[item]?.let { parts -> return parts.flatMap { stationsFor(it) }.toSet() + StationKind.PLATE }
        val k = stationFor(item) ?: return emptySet()
        return setOf(k) + (k.input?.let { stationsFor(it) } ?: emptySet())
    }

    /** True when [contents] can still grow into some plated dish. */
    fun canGrow(contents: List<Item>): Boolean = plated.values.any { contains(it, contents) }

    /** The plated dish that [contents] makes exactly, if any. */
    fun dishOf(contents: List<Item>): Item? = plated.entries.firstOrNull { sameItems(it.value, contents) }?.key

    fun contains(big: List<Item>, small: List<Item>): Boolean {
        val left = big.toMutableList()
        return small.all { left.remove(it) }
    }

    fun sameItems(a: List<Item>, b: List<Item>) = a.size == b.size && contains(a, b)
}
