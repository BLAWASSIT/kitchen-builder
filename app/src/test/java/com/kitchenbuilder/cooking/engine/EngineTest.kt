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
            for (item in menu) for (kind in Recipes.stationsFor(item)) assertTrue("day $day needs $kind", r.start.containsKey(kind))
            assertTrue(Days.guests(day).all { g -> g.order.all { it in menu } })
        }
    }

    @Test fun botServesMostGuestsEveryDay() {
        val weak = mutableListOf<String>()
        for (day in 1..Days.TOTAL) {
            val spec = Days.spec(day)
            val g = Bot.play(spec)
            val share = g.served.toDouble() / spec.guests.size
            if (share < 0.5) weak += "day $day served ${g.served}/${spec.guests.size}"
            assertTrue("day $day targets ${spec.targets}", spec.targets[0] in 1..spec.targets[1] && spec.targets[1] <= spec.targets[2])
            assertEquals(spec.guests.size, g.served + g.lost)
        }
        assertEquals(emptyList<String>(), weak)
    }

    private val grill = Cell(1, 1)
    private val plate = Cell(2, 1)
    private val toaster = Cell(3, 1)
    private val fridge = Cell(4, 2)
    private val trash = Cell(2, 3)

    @Test fun aBurgerIsToastedGrilledPlatedAndServed() {
        val g = Game(burgerDay())
        run(g, 0.1)
        g.tap(Action.Use(toaster)); g.tap(Action.Use(grill))
        run(g, 5.0)
        g.tap(Action.Use(toaster)); g.tap(Action.Use(grill))
        run(g, 3.0)
        assertEquals(setOf(Item.TOAST, Item.PATTY), g.hands.toSet())
        g.tap(Action.Use(plate)); run(g, 2.0)
        assertTrue(g.hands.isEmpty())
        assertEquals(Item.BURGER, Recipes.dishOf(g.plate!!.plate))
        g.tap(Action.Use(plate)); run(g, 1.0)
        assertEquals(listOf(Item.BURGER), g.hands)
        g.tap(Action.Serve(g.customers().single().place)); run(g, 3.0)
        assertEquals(1, g.served)
        assertTrue(g.coins > Item.BURGER.price)
        assertTrue(g.over)
    }

    @Test fun cheeseTurnsABurgerIntoACheeseburger() {
        val g = Game(burgerDay(listOf(Guest(0.0, listOf(Item.CHEESEBURGER), 90.0))))
        g.tap(Action.Use(toaster)); g.tap(Action.Use(grill)); run(g, 6.0)
        g.tap(Action.Use(toaster)); g.tap(Action.Use(grill)); g.tap(Action.Use(plate)); run(g, 4.0)
        g.tap(Action.Use(fridge)); g.tap(Action.Use(plate)); run(g, 4.0)
        assertEquals(Item.CHEESEBURGER, Recipes.dishOf(g.plate!!.plate))
        // More cheese fits no recipe, so tapping the plate picks the finished dish up instead.
        g.tap(Action.Use(fridge)); g.tap(Action.Use(plate)); run(g, 4.0)
        assertEquals(listOf(Item.CHEESE, Item.CHEESEBURGER), g.hands)
    }

    @Test fun theOvenNeedsDough() {
        val spec = Days.spec(21)
        val g = Game(spec)
        val oven = g.layout.stations.first { it.kind == StationKind.OVEN }.cell
        val dough = g.layout.stations.first { it.kind == StationKind.DOUGH_TRAY }.cell
        g.tap(Action.Use(oven)); run(g, 3.0)
        assertTrue(g.stations.getValue(oven).pots.all { it.item == null })
        g.tap(Action.Use(dough)); g.tap(Action.Use(oven)); run(g, 4.0)
        assertTrue(g.stations.getValue(oven).pots.any { it.item == Item.PIZZA })
    }

    @Test fun pattiesBurnWhenLeftTooLong() {
        val g = Game(burgerDay())
        g.tap(Action.Use(grill))
        run(g, 12.0)
        assertEquals(1, g.burnt)
        g.tap(Action.Use(grill)); run(g, 2.0)
        assertEquals(listOf(Item.BURNT), g.hands)
        g.tap(Action.Use(trash)); run(g, 3.0)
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
        // Wall the drinks machine in, in the bottom-left corner.
        val walled = base.moved(StationKind.FRYER, Cell(0, 2)).moved(StationKind.TRASH, Cell(1, 3))
        assertTrue(walled.problems().any { "DRINKS" in it })
        assertTrue(base.swapped(Cell(4, 3), Cell(4, 1)).problems().isEmpty())
    }

    @Test fun aBetterLayoutMeansLessWalking() {
        val far = Bot.play(Days.spec(4))
        // Swap the fryer with the fridge, so the fryer sits one step closer to the counter.
        val nearLayout = Days.restaurants[0].defaultLayout().swapped(Cell(4, 3), Cell(4, 2))
        assertTrue(nearLayout.problems().isEmpty())
        val near = Bot.play(Days.spec(4, nearLayout))
        assertTrue("steps ${near.stepsWalked} vs ${far.stepsWalked}", near.stepsWalked < far.stepsWalked)
        assertTrue("coins ${near.coins} vs ${far.coins}", near.coins >= far.coins)
    }

    @Test fun secondChanceGivesMoreTime() {
        val spec = burgerDay(listOf(Guest(0.0, listOf(Item.COLA), 200.0))).copy(seconds = 10.0)
        val g = Game(spec)
        run(g, 11.0)
        assertTrue(g.awaitingChance)
        assertFalse(g.over)
        g.secondChance(30.0)
        val drinks = Cell(0, 3)
        g.tap(Action.Use(drinks)); run(g, 6.0)
        g.tap(Action.Use(drinks)); g.tap(Action.Serve(g.customers().single().place))
        run(g, 8.0)
        assertEquals(1, g.served)
        assertTrue(g.over)
    }

    @Test fun theBotPointsAtTheFirstStepOfDayOne() {
        val g = Game(Days.spec(1))
        run(g, 1.5)
        val a = Bot(g).suggest()
        assertTrue("$a", a == Action.Use(toaster) || a == Action.Use(grill))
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
