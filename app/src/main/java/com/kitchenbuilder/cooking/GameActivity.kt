package com.kitchenbuilder.cooking

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.kitchenbuilder.cooking.engine.Days
import com.kitchenbuilder.cooking.engine.Event
import com.kitchenbuilder.cooking.engine.Game
import com.kitchenbuilder.cooking.engine.Item
import com.kitchenbuilder.cooking.engine.Layout
import com.kitchenbuilder.cooking.engine.StationKind

/** One day: build the kitchen (from day 3), play the service, then see the results and the walk map. */
class GameActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var view: KitchenView
    private lateinit var title: TextView
    private lateinit var hint: TextView
    private lateinit var buttons: LinearLayout
    private lateinit var overlay: FrameLayout
    private var day = 1
    private var layout: Layout? = null
    private var game: Game? = null
    private var tutorialServed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        day = intent.getIntExtra(EXTRA_DAY, prefs.unlocked).coerceIn(1, prefs.unlocked)

        val root = FrameLayout(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.padForSystemBars(dp(12), dp(8), dp(12), dp(12))
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title = label("", 20f, R.color.text, bold = true).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }
        top.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(kbButton(getString(R.string.menu), R.style.KbButton_Small) { finish() })
        column.addFull(top)
        view = KitchenView(this)
        column.addFull(view, 4, 1f, 0)
        hint = label("", 15f, R.color.text_dim)
        column.addFull(hint, 6)
        buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        column.addFull(buttons, 8)
        root.addView(column)
        overlay = FrameLayout(this).apply { visibility = View.GONE; setBackgroundColor(0x88000000.toInt()); isClickable = true }
        root.addView(overlay)
        setContentView(root)

        view.onLayoutChanged = { changed(it) }
        view.onEvents = { tutorial(it) }
        view.onDayEnd = { dayEnded() }
        begin()
    }

    private fun restaurantName(id: Int) = getString(when (id) { 0 -> R.string.r0; 1 -> R.string.r1; 2 -> R.string.r2; 3 -> R.string.r3; else -> R.string.r4 })

    private fun begin() {
        val r = Days.restaurantOf(day)
        title.text = getString(R.string.day_title, day, restaurantName(r.id))
        layout = prefs.layout(r.id)
        view.places = r.places
        overlay.visibility = View.GONE
        if (day >= Days.LAYOUT_DAY) startEdit() else startPlay()
    }

    private fun startEdit() {
        overlay.visibility = View.GONE
        val l = layout!!
        view.game = null
        view.layout = l
        view.mode = KitchenView.Mode.EDIT
        view.pointCell = null; view.pointPlace = null
        if (day == Days.LAYOUT_DAY && !prefs.seenLayoutTutorial) {
            view.glowCell = l.stations.firstOrNull { it.kind == StationKind.FRYER }?.cell
            hint.text = getString(R.string.layout_tutorial)
        } else {
            view.glowCell = null
            hint.text = getString(R.string.layout_hint)
        }
        buttons.removeAllViews()
        buttons.addView(kbButton(getString(R.string.reset_layout), R.style.KbButton_Small) {
            val r = Days.restaurantOf(day)
            val fresh = r.defaultLayout().let { d -> d.copy(stations = d.stations.map { it.copy(level = prefs.level(it.kind)) }) }
            view.layout = fresh
            changed(fresh)
        })
        val start = kbButton(getString(R.string.start_day), R.style.KbButton_Primary) { startPlay() }
        buttons.addView(start, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) })
        changed(l)
    }

    private fun changed(l: Layout) {
        layout = l
        val ok = l.problems().isEmpty()
        if (ok) prefs.saveLayout(Days.restaurantOf(day).id, l)
        if (view.glowCell == null && day == Days.LAYOUT_DAY && !prefs.seenLayoutTutorial) prefs.seenLayoutTutorial = true
        if (!ok) hint.text = getString(R.string.layout_problem)
        else if (view.glowCell == null) hint.text = getString(R.string.layout_hint)
        (buttons.getChildAt(1) as? View)?.isEnabled = ok
        (buttons.getChildAt(1) as? View)?.alpha = if (ok) 1f else 0.5f
    }

    private fun startPlay() {
        overlay.visibility = View.GONE
        buttons.removeAllViews()
        view.glowCell = null
        val spec = Days.spec(day, layout)
        val g = Game(spec, patienceBonus = prefs.comfort * 3.0)
        game = g
        view.places = spec.counterPlaces
        view.game = g
        view.mode = KitchenView.Mode.PLAY
        tutorialServed = false
        if (day == 1) {
            hint.text = getString(R.string.tutorial_burger)
            view.pointCell = g.layout.stations.first { it.kind == StationKind.GRILL }.cell
        } else hint.text = ""
    }

    private fun tutorial(events: List<Event>) {
        if (day != 1 || tutorialServed) return
        val g = game ?: return
        for (e in events) when (e) {
            is Event.PickedUp -> if (e.item == Item.PATTY) {
                hint.text = getString(R.string.tutorial_bun)
                view.pointCell = g.layout.stations.first { it.kind == StationKind.BUN_BOARD }.cell
            }
            is Event.Assembled -> {
                hint.text = getString(R.string.tutorial_serve)
                view.pointCell = null
                view.pointPlace = g.customers().firstOrNull { Item.BURGER in it.missing }?.place
            }
            is Event.Paid -> {
                tutorialServed = true
                view.pointCell = null; view.pointPlace = null; hint.text = ""
            }
            else -> {}
        }
    }

    private fun dayEnded() {
        val g = game ?: return
        if (g.awaitingChance) showChance(g) else showResults(g)
    }

    private fun panel(): LinearLayout {
        overlay.removeAllViews()
        overlay.visibility = View.VISIBLE
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            background = GradientDrawable().apply { setColor(getColor(R.color.cream)); cornerRadius = dp(24).toFloat() }
        }
        overlay.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            setMargins(dp(24), 0, dp(24), 0)
        })
        return card
    }

    private fun showChance(g: Game) {
        val card = panel()
        card.addFull(label(getString(R.string.out_of_time), 26f, R.color.text, bold = true))
        card.addFull(kbButton(getString(R.string.second_chance), R.style.KbButton_Primary) {
            val shown = Ads.showRewarded(this, onReward = { g.secondChance() }, onClosed = {
                overlay.visibility = View.GONE
                if (g.awaitingChance) g.finish()
                view.invalidate()
                if (g.over) showResults(g)
            })
            if (!shown) Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
        }, 18)
        card.addFull(kbButton(getString(R.string.give_up), R.style.KbButton) { g.finish(); showResults(g) }, 10)
        Ads.preload()
    }

    private fun showResults(g: Game) {
        if (!g.over) g.finish()
        view.mode = KitchenView.Mode.REVIEW
        view.pointCell = null; view.pointPlace = null
        val stars = g.stars
        val won = stars > 0
        prefs.coins = prefs.coins + g.coins
        if (won) {
            prefs.recordStars(day, stars)
            if (day + 1 > prefs.unlocked) prefs.unlocked = day + 1
            prefs.daysSinceAd = prefs.daysSinceAd + 1
        }
        hint.text = getString(R.string.walk_map)

        val card = panel()
        card.addFull(label(getString(if (won) R.string.day_won else R.string.day_lost), 26f, R.color.text, bold = true))
        val starText = TextView(this).apply {
            text = "★".repeat(stars) + "☆".repeat(3 - stars)
            textSize = 40f; gravity = Gravity.CENTER; setTextColor(Color.rgb(242, 160, 29))
        }
        card.addFull(starText, 6)
        card.addFull(label(getString(R.string.results, g.coins, g.served, g.lost), 16f, R.color.text), 6)
        g.spec.targets.firstOrNull { it > g.coins }?.let { card.addFull(label(getString(R.string.target_next, it), 14f, R.color.text_dim), 4) }

        if (won && g.coins > 0) {
            var doubleButton: View? = null
            doubleButton = kbButton(getString(R.string.double_coins), R.style.KbButton) {
                val shown = Ads.showRewarded(this, onReward = {
                    prefs.coins = prefs.coins + g.coins
                    Toast.makeText(this, R.string.doubled, Toast.LENGTH_SHORT).show()
                    doubleButton?.visibility = View.GONE
                }, onClosed = {})
                if (!shown) Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
            }
            card.addFull(doubleButton, 14)
        }
        if (won && day < Days.TOTAL) {
            card.addFull(kbButton(getString(R.string.next_day), R.style.KbButton_Primary) {
                Ads.maybeShowInterstitial(this, prefs, day) { day += 1; begin() }
            }, 12)
        } else {
            card.addFull(kbButton(getString(R.string.retry), R.style.KbButton_Primary) { begin() }, 12)
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (day >= Days.LAYOUT_DAY) row.addView(kbButton(getString(R.string.edit_kitchen), R.style.KbButton_Small) { startEdit() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        row.addView(kbButton(getString(R.string.menu), R.style.KbButton_Small) { finish() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addFull(row, 10)
        // Let the walk map show behind a lighter veil.
        overlay.setBackgroundColor(0x55000000)
        Ads.preload()
    }

    companion object {
        const val EXTRA_DAY = "day"
        fun start(a: Activity, day: Int) = a.startActivity(Intent(a, GameActivity::class.java).putExtra(EXTRA_DAY, day))
    }
}
