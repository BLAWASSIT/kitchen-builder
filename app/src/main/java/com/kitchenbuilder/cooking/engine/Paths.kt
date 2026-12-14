package com.kitchenbuilder.cooking.engine

/** Grid pathfinding for the chef. The chef walks on free cells, 4 directions, one cell per step. */
object Paths {
    /** Free cells connected to the walkway. */
    fun reachable(layout: Layout): Set<Cell> {
        val start = (0 until layout.width).map { Cell(it, 0) }.filter { layout.walkable(it) }
        val seen = HashSet<Cell>(start)
        val queue = ArrayDeque(start)
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            for (n in c.neighbors()) if (layout.walkable(n) && seen.add(n)) queue.add(n)
        }
        return seen
    }

    /**
     * Shortest path from [from] to the nearest cell of [goals], excluding [from] itself, as the list of cells to walk
     * through. Empty when the chef is already on a goal, null when no goal can be reached.
     */
    fun path(layout: Layout, from: Cell, goals: Set<Cell>): List<Cell>? {
        if (from in goals) return emptyList()
        val prev = HashMap<Cell, Cell>()
        val queue = ArrayDeque(listOf(from))
        val seen = hashSetOf(from)
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            for (n in c.neighbors()) {
                if (!layout.walkable(n) || !seen.add(n)) continue
                prev[n] = c
                if (n in goals) {
                    val out = ArrayList<Cell>()
                    var cur = n
                    while (cur != from) { out.add(cur); cur = prev.getValue(cur) }
                    return out.reversed()
                }
                queue.add(n)
            }
        }
        return null
    }

    /** Cells from which the chef can use the station at [cell]. */
    fun useCells(layout: Layout, cell: Cell): Set<Cell> = cell.neighbors().filter { layout.walkable(it) }.toSet()

    /** Walkway cell under customer place [slot]. Places are spread evenly along the counter. */
    fun slotCell(layout: Layout, slot: Int, slots: Int): Cell {
        if (slots <= 1) return Cell(layout.width / 2, 0)
        val x = Math.round(slot * (layout.width - 1).toDouble() / (slots - 1)).toInt()
        return Cell(x, 0)
    }
}
