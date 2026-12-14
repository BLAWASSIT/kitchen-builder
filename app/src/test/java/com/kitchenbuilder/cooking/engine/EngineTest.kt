package com.kitchenbuilder.cooking.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    private fun run(g: Game, seconds: Double) { repeat((seconds * 60).toInt()) { g.step(1.0 / 60) } }

    private fun burgerDay(guests: List<Guest> = listOf(Guest(0.0, listOf(Item.BURGER), 60.0))) =
        DaySpec(1, 0, Days.restaurants[0].defaultLayout(), guests, 120.0, listOf(5, 10, 15))

    @Test fun everyDayHasAPlayableLayoutAndScript() {
        for (day in 1..Days.TOTAL) {
            val r = Days.restaurantOf(day)
            assertEquals("day $day", emptyList<String>(), r.defaultLayout().problems())
            val menu = Days.menuOf(day)
            for (item in menu) {
                val kind = Recipes.assembledFrom(item)?.second ?: Recipes.cookerFor(item)!!
                assertTrue("day $day needs $kind", r.start.containsKey(kind))
                Recipes.assembledFrom(item)?.let { assertTrue(r.start.containsKey(Recipes.cookerFor(it.first)!!)) }
            }
            assertTrue(Days.guests(day).all { g -> g.order.all { it in menu } })
        }
    }

    @Test fun botServesMostGuestsEveryDay() {
        val weak = mutableListOf<String>()
        for (day in 1..Days.TOTAL) {
            val spec = Days.spec(day)
            val g = Bot.play(spec)
            val share = g.served.toDouble() / spec.guests.size
            if (share < 0.6) weak += "day $day served ${g.served}/${spec.guests.size}"
            assertTrue("day $day targets ${spec.targets}", spec.targets[0] in 1..spec.targets[1] && spec.targets[1] <= spec.targets[2])
            assertEquals(spec.guests.size, g.served + g.lost)
        }
        assertEquals(emptyList<String>(), weak)
    }

    @Test fun aBurgerIsGrilledAssembledAndServed() {
        val g = Game(burgerDay())
        val grill = Cell(1, 1); val bun = Cell(2, 1)
        run(g, 0.1)
        assertTrue(g.tap(Action.Use(grill)))
        run(g, 5.0)
        assertTrue(g.tap(Action.Use(grill)))
        run(g, 2.0)
        assertEquals(listOf(Item.PATTY), g.hands)
        g.tap(Action.Use(bun)); run(g, 2.0)
        assertEquals(listOf(Item.BURGER), g.hands)
        val place = g.customers().single().place
        g.tap(Action.Serve(place)); run(g, 3.0)
        assertEquals(1, g.served)
        assertTrue(g.coins > Item.BURGER.price)
        assertTrue(g.over)
    }

    @Test fun pattiesBurnWhenLeftTooLong() {
        val g = Game(burgerDay())
        g.tap(Action.Use(Cell(1, 1)))
        run(g, 12.0)
        assertEquals(1, g.burnt)
        g.tap(Action.Use(Cell(1, 1))); run(g, 2.0)
        assertEquals(listOf(Item.BURNT), g.hands)
        g.tap(Action.Use(Cell(3, 1))); run(g, 2.0)
        assertTrue(g.hands.isEmpty())
    }

    @Test fun theQueueHoldsFourTaps() {
        val g = Game(burgerDay())
        repeat(4) { assertTrue(g.tap(Action.Use(Cell(1, 1)))) }
        assertFalse(g.tap(Action.Use(Cell(1, 1))))
        assertFalse(Game(burgerDay()).tap(Action.Use(Cell(0, 0))))
    }

    @Test fun layoutProblemsAreFound() {
        val base = Days.restaurants[0].defaultLayout()
        assertTrue(base.moved(StationKind.FRYER, Cell(4, 0)).problems().isNotEmpty())
        assertTrue(base.moved(StationKind.FRYER, Cell(1, 1)).problems().isNotEmpty())
        // Walling the drinks machine in with the fryer and the grill.
        val walled = base.moved(StationKind.DRINKS, Cell(0, 3)).moved(StationKind.FRYER, Cell(0, 2)).moved(StationKind.GRILL, Cell(1, 3))
        assertTrue(walled.problems().any { "DRINKS" in it })
        assertTrue(base.swapped(Cell(4, 3), Cell(4, 1)).problems().isEmpty())
    }

    @Test fun aBetterLayoutMeansLessWalking() {
        val far = Bot.play(Days.spec(5))
        val nearLayout = Days.restaurants[0].defaultLayout().moved(StationKind.FRYER, Cell(4, 1)).moved(StationKind.DRINKS, Cell(0, 1))
        assertTrue(nearLayout.problems().isEmpty())
        val near = Bot.play(Days.spec(5, nearLayout))
        assertTrue("steps ${near.stepsWalked} vs ${far.stepsWalked}", near.stepsWalked < far.stepsWalked)
        assertTrue("coins ${near.coins} vs ${far.coins}", near.coins >= far.coins)
    }

    @Test fun secondChanceGivesMoreTime() {
        val spec = burgerDay(listOf(Guest(0.0, listOf(Item.BURGER), 200.0))).copy(seconds = 10.0)
        val g = Game(spec)
        run(g, 11.0)
        assertTrue(g.awaitingChance)
        assertFalse(g.over)
        g.secondChance(30.0)
        g.tap(Action.Use(Cell(1, 1))); run(g, 5.0)
        g.tap(Action.Use(Cell(1, 1))); g.tap(Action.Use(Cell(2, 1))); g.tap(Action.Serve(g.customers().single().place))
        run(g, 8.0)
        assertEquals(1, g.served)
        assertTrue(g.over)
    }

    @Test fun daysAreTheSameEveryTime() {
        assertEquals(Days.spec(37), Days.spec(37))
        assertEquals(Bot.play(Days.spec(37)).coins, Bot.play(Days.spec(37)).coins)
    }

    @Test fun upgradesCookFaster() {
        val s0 = StationState(Placed(StationKind.GRILL, Cell(1, 1), 0))
        val s2 = StationState(Placed(StationKind.GRILL, Cell(1, 1), 2))
        assertTrue(s2.cookSeconds < s0.cookSeconds)
        assertEquals(s0.pots.size + 1, s2.pots.size)
        assertTrue(s2.burnSeconds!! - s2.cookSeconds > s0.burnSeconds!! - s0.cookSeconds)
    }
}
