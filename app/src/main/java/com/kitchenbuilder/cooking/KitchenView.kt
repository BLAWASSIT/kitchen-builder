package com.kitchenbuilder.cooking

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import com.kitchenbuilder.cooking.engine.Action
import com.kitchenbuilder.cooking.engine.Cell
import com.kitchenbuilder.cooking.engine.Event
import com.kitchenbuilder.cooking.engine.Game
import com.kitchenbuilder.cooking.engine.Item
import com.kitchenbuilder.cooking.engine.Layout
import com.kitchenbuilder.cooking.engine.Paths
import kotlin.math.max
import kotlin.math.min

/** Draws the counter, the customers and the kitchen grid, and turns touches into taps or station drags. */
class KitchenView(context: Context) : View(context) {
    enum class Mode { EDIT, PLAY, REVIEW }

    var mode = Mode.EDIT
        set(v) { field = v; invalidate() }
    var layout: Layout? = null
        set(v) { field = v; invalidate() }
    var game: Game? = null
        set(v) { field = v; lastNanos = 0L; endReported = false; floats.clear(); invalidate() }
    var places = 4

    /** Called after the player moves a station in EDIT mode. */
    var onLayoutChanged: ((Layout) -> Unit)? = null
    /** Called on every engine event while playing. */
    var onEvents: ((List<Event>) -> Unit)? = null
    /** Called once when time runs out or the day is over. */
    var onDayEnd: (() -> Unit)? = null

    /** Tutorial pointer: a station cell or a counter place to circle. */
    var pointCell: Cell? = null
        set(v) { field = v; invalidate() }
    var pointPlace: Int? = null
        set(v) { field = v; invalidate() }
    /** A station that should glow in EDIT mode, for the layout tutorial. */
    var glowCell: Cell? = null

    private val d = resources.displayMetrics.density
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-black", Typeface.NORMAL); textAlign = Paint.Align.CENTER }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val rect = RectF()

    private var cell = 0f
    private var gx = 0f
    private var gy = 0f
    private var hudH = 0f
    private var custTop = 0f
    private var counterY = 0f

    private var lastNanos = 0L
    private var clock = 0f
    private var endReported = false
    private data class Float_(val text: String, val x: Float, val y: Float, val color: Int, val born: Float)
    private val floats = ArrayList<Float_>()

    private var dragFrom: Cell? = null
    private var dragX = 0f
    private var dragY = 0f

    private fun current(): Layout? = game?.layout ?: layout

    private fun measure(l: Layout) {
        hudH = if (mode == Mode.EDIT) 8 * d else 56 * d
        val availW = width - 24 * d
        val availH = height - hudH - 16 * d
        cell = min(availW / l.width, availH / (l.height + 2.1f))
        gx = (width - cell * l.width) / 2
        val total = cell * (l.height + 2.1f)
        custTop = hudH + max(0f, (availH - total) / 2)
        counterY = custTop + cell * 1.65f
        gy = counterY + cell * 0.45f
        if (BuildConfig.DEBUG && "$cell $gx $gy" != loggedGeom) {
            loggedGeom = "$cell $gx $gy"
            val loc = IntArray(2).also { getLocationOnScreen(it) }
            android.util.Log.d("KitchenGeom", "geom $cell ${gx + loc[0]} ${gy + loc[1]} $width")
        }
    }
    private var loggedGeom = ""

    private fun cellLeft(x: Int) = gx + x * cell
    private fun cellTop(y: Int) = gy + y * cell

    override fun onDraw(cv: Canvas) {
        val l = current() ?: return
        measure(l)
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1e9f).coerceAtMost(0.05f)
        lastNanos = now
        clock += dt
        val g = game
        if (g != null && mode == Mode.PLAY) {
            var left = dt.toDouble()
            while (left > 1e-6) { val step = min(left, 1.0 / 60); g.step(step); left -= step }
            val ev = g.drainEvents()
            if (ev.isNotEmpty()) { addFloats(g, ev); onEvents?.invoke(ev) }
            if ((g.over || g.awaitingChance) && !endReported) { endReported = true; post { onDayEnd?.invoke() } }
        }

        drawRoom(cv, l)
        drawGrid(cv, l)
        if (mode == Mode.REVIEW && g != null) drawHeat(cv, l, g)
        drawStations(cv, l, g)
        drawCustomers(cv, l, g)
        if (g != null) drawChef(cv, l, g)
        if (mode != Mode.EDIT && g != null) drawHud(cv, g)
        drawPointer(cv, l)
        drawFloats(cv)
        dragFrom?.let { from -> l.stationAt(from)?.let { Art.station(cv, it.kind, dragX - cell / 2, dragY - cell / 2, cell, it.level) } }

        if (mode == Mode.PLAY || floats.isNotEmpty() || pointCell != null || pointPlace != null || glowCell != null) postInvalidateOnAnimation()
    }

    private fun drawRoom(cv: Canvas, l: Layout) {
        // Back wall with a window strip, then the counter.
        Art.round(cv, gx - cell * 0.2f, custTop - cell * 0.1f, gx + cell * (l.width + 0.2f), counterY, cell * 0.2f, 0xFFF9E6C8.toInt())
        Art.round(cv, gx, custTop + cell * 0.05f, gx + cell * l.width, custTop + cell * 0.55f, cell * 0.12f, 0xFFBFE3F0.toInt())
        Art.round(cv, gx - cell * 0.25f, counterY - cell * 0.12f, gx + cell * (l.width + 0.25f), counterY + cell * 0.38f, cell * 0.1f, 0xFFB5713D.toInt())
        Art.round(cv, gx - cell * 0.25f, counterY - cell * 0.12f, gx + cell * (l.width + 0.25f), counterY + cell * 0.08f, cell * 0.1f, 0xFFD9925A.toInt())
    }

    private fun drawGrid(cv: Canvas, l: Layout) {
        for (y in 0 until l.height) for (x in 0 until l.width) {
            val c = Cell(x, y)
            val col = when {
                c in l.pillars -> 0xFF9B8B7A.toInt()
                y == 0 -> if ((x + y) % 2 == 0) 0xFFF0DFC2.toInt() else 0xFFE8D4B2.toInt()
                else -> if ((x + y) % 2 == 0) 0xFFF6E9D3.toInt() else 0xFFEEDCBE.toInt()
            }
            Art.round(cv, cellLeft(x), cellTop(y), cellLeft(x) + cell, cellTop(y) + cell, 0f, col)
            if (c in l.pillars) Art.round(cv, cellLeft(x) + cell * 0.2f, cellTop(y) + cell * 0.2f, cellLeft(x) + cell * 0.8f, cellTop(y) + cell * 0.8f, cell * 0.1f, 0xFF7D6E60.toInt())
        }
        if (mode == Mode.EDIT && dragFrom != null) {
            // Show where a station may go.
            for (y in 1 until l.height) for (x in 0 until l.width) if (Cell(x, y) !in l.pillars) {
                stroke.color = 0x55E4572E; stroke.strokeWidth = 2 * d
                rect.set(cellLeft(x) + 3 * d, cellTop(y) + 3 * d, cellLeft(x) + cell - 3 * d, cellTop(y) + cell - 3 * d)
                cv.drawRoundRect(rect, cell * 0.12f, cell * 0.12f, stroke)
            }
        }
    }

    private fun drawHeat(cv: Canvas, l: Layout, g: Game) {
        val maxHeat = g.heat.maxOrNull()?.takeIf { it > 0 } ?: return
        for (y in 0 until l.height) for (x in 0 until l.width) {
            val h = g.heat[y * l.width + x]
            if (h == 0) continue
            val a = (60 + 170 * h / maxHeat).coerceAtMost(230)
            val col = if (h * 3 > maxHeat * 2) Art.TOMATO else Art.MUSTARD
            Art.oval(cv, cellLeft(x) + cell / 2, cellTop(y) + cell / 2, cell * 0.38f, cell * 0.38f, Art.withAlpha(col, a))
        }
    }

    private fun drawStations(cv: Canvas, l: Layout, g: Game?) {
        val pulse = (0.5 + 0.5 * Math.sin(clock * 6.0)).toFloat()
        for (p in l.stations) {
            if (p.cell == dragFrom) continue
            val x = cellLeft(p.cell.x); val y = cellTop(p.cell.y)
            if (glowCell == p.cell) Art.oval(cv, x + cell / 2, y + cell / 2, cell * (0.6f + 0.06f * pulse), cell * (0.6f + 0.06f * pulse), Art.withAlpha(Art.MUSTARD, 140))
            Art.station(cv, p.kind, x, y, cell, p.level)
            val st = g?.stations?.get(p.cell) ?: continue
            st.pots.forEachIndexed { i, pot ->
                val item = pot.item ?: return@forEachIndexed
                val bx = x + cell * (0.28f + 0.44f * (i % 2)); val by = y + cell * (0.3f + 0.42f * (i / 2))
                val rad = cell * 0.19f
                Art.oval(cv, bx, by, rad, rad, 0xFFFFFFFF.toInt())
                Art.item(cv, item, bx, by, rad * 1.4f)
                if (item == Item.BURNT) return@forEachIndexed
                val prog = st.progress(pot, g.now).toFloat()
                val burning = st.burnSeconds != null && g.now - pot.started > st.burnSeconds - 3.0
                stroke.strokeWidth = cell * 0.06f
                stroke.color = when { burning -> if (pulse > 0.5f) Art.TOMATO else 0xFF2B2522.toInt(); prog >= 1f -> 0xFF3FAE6A.toInt(); else -> Art.MUSTARD }
                rect.set(bx - rad, by - rad, bx + rad, by + rad)
                cv.drawArc(rect, -90f, 360f * min(1f, prog), false, stroke)
            }
            val queued = g.queue.count { it is Action.Use && it.cell == p.cell }
            if (queued > 0) badge(cv, x + cell * 0.85f, y + cell * 0.12f, queued)
        }
    }

    private fun badge(cv: Canvas, x: Float, y: Float, n: Int) {
        Art.oval(cv, x, y, cell * 0.13f, cell * 0.13f, Art.TOMATO)
        text.color = 0xFFFFFFFF.toInt(); text.textSize = cell * 0.17f
        cv.drawText(n.toString(), x, y + cell * 0.06f, text)
    }

    private fun drawCustomers(cv: Canvas, l: Layout, g: Game?) {
        g ?: return
        for (c in g.customers()) {
            val cx = cellLeft(Paths.slotCell(l, c.place, places).x) + cell / 2
            val mood = c.mood(g.now)
            Art.customer(cv, c.guest.hashCode() and 0x7fffffff, cx, counterY - cell * 0.1f, cell * 1.05f, mood)
            // Order bubble.
            val n = c.missing.size
            val iw = cell * 0.36f
            val bw = max(cell * 0.6f, n * iw + cell * 0.14f)
            val top = custTop - cell * 0.05f
            Art.round(cv, cx - bw / 2, top, cx + bw / 2, top + iw + cell * 0.12f, cell * 0.12f, 0xFFFFFFFF.toInt())
            c.missing.forEachIndexed { i, item -> Art.item(cv, item, cx - (n - 1) * iw / 2 + i * iw, top + cell * 0.06f + iw / 2, iw * 0.85f) }
            // Patience bar.
            val by = top + iw + cell * 0.18f
            Art.round(cv, cx - cell * 0.32f, by, cx + cell * 0.32f, by + cell * 0.07f, cell * 0.035f, 0x55000000)
            val col = if (mood > 0.5) 0xFF3FAE6A.toInt() else if (mood > 0.25) Art.MUSTARD else Art.TOMATO
            Art.round(cv, cx - cell * 0.32f, by, cx - cell * 0.32f + cell * 0.64f * mood.toFloat(), by + cell * 0.07f, cell * 0.035f, col)
            val queued = g.queue.count { it is Action.Serve && it.place == c.place }
            if (queued > 0) badge(cv, cx + cell * 0.38f, counterY - cell * 0.5f, queued)
        }
    }

    private fun drawChef(cv: Canvas, l: Layout, g: Game) {
        val from = g.chef
        val to = g.nextCell ?: from
        val t = g.stepProgress.toFloat()
        val cx = cellLeft(from.x) + cell / 2 + (to.x - from.x) * cell * t
        val cy = cellTop(from.y) + cell / 2 + (to.y - from.y) * cell * t
        Art.chef(cv, cx, cy, cell * 0.95f, to != from, clock)
        g.hands.forEachIndexed { i, item ->
            val hx = cx + (i - (g.hands.size - 1) / 2f) * cell * 0.34f
            Art.oval(cv, hx, cy - cell * 0.72f, cell * 0.17f, cell * 0.17f, 0xEEFFFFFF.toInt())
            Art.item(cv, item, hx, cy - cell * 0.72f, cell * 0.26f)
        }
    }

    private fun drawHud(cv: Canvas, g: Game) {
        val pad = 14 * d
        val midY = hudH / 2 + 6 * d
        Art.coin(cv, pad + 12 * d, midY, 11 * d)
        text.textAlign = Paint.Align.LEFT; text.color = Art.TEXT; text.textSize = 20 * d
        cv.drawText(g.coins.toString(), pad + 28 * d, midY + 7 * d, text)
        // Star progress bar.
        val left = width * 0.33f; val right = width * 0.76f
        val maxT = g.spec.targets.last().toFloat() * 1.1f
        Art.round(cv, left, midY - 6 * d, right, midY + 6 * d, 6 * d, 0x33000000)
        Art.round(cv, left, midY - 6 * d, left + (right - left) * min(1f, g.coins / maxT), midY + 6 * d, 6 * d, Art.MUSTARD)
        for (t in g.spec.targets) {
            val sx = left + (right - left) * (t / maxT)
            Art.star(cv, sx, midY, 11 * d, if (g.coins >= t) 0xFFF2A01D.toInt() else 0xFFFFFFFF.toInt())
        }
        // Clock.
        val secs = Math.ceil(g.timeLeft).toInt()
        text.textAlign = Paint.Align.RIGHT; text.color = if (secs <= 10) Art.TOMATO else Art.TEXT
        cv.drawText("%d:%02d".format(secs / 60, secs % 60), width - pad, midY + 7 * d, text)
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawPointer(cv: Canvas, l: Layout) {
        val pulse = (0.5 + 0.5 * Math.sin(clock * 5.0)).toFloat()
        val target = pointCell?.let { cellLeft(it.x) + cell / 2 to cellTop(it.y) + cell / 2 }
            ?: pointPlace?.let { cellLeft(Paths.slotCell(l, it, places).x) + cell / 2 to counterY - cell * 0.6f }
            ?: return
        stroke.color = Art.TOMATO; stroke.strokeWidth = 4 * d
        val rad = cell * (0.55f + 0.08f * pulse)
        cv.drawCircle(target.first, target.second, rad, stroke)
        // A simple pointing hand: a round fingertip and a palm below it.
        val hx = target.first + cell * 0.35f; val hy = target.second + cell * (0.4f + 0.1f * pulse)
        Art.round(cv, hx - cell * 0.07f, hy - cell * 0.18f, hx + cell * 0.07f, hy + cell * 0.12f, cell * 0.07f, 0xFFFFFFFF.toInt())
        Art.round(cv, hx - cell * 0.16f, hy, hx + cell * 0.18f, hy + cell * 0.3f, cell * 0.1f, 0xFFFFFFFF.toInt())
    }

    private fun addFloats(g: Game, events: List<Event>) {
        val l = g.layout
        for (e in events) when (e) {
            is Event.Paid -> {
                val x = cellLeft(Paths.slotCell(l, e.place, places).x) + cell / 2
                floats += Float_("+${e.coins + e.tip}", x, counterY - cell * 0.9f, 0xFFE0A02A.toInt(), clock)
            }
            is Event.Burnt -> floats += Float_("!", cellLeft(e.station.x) + cell / 2, cellTop(e.station.y), Art.TOMATO, clock)
            is Event.Left -> {
                val x = cellLeft(Paths.slotCell(l, e.place, places).x) + cell / 2
                if (!g.over) floats += Float_("☹", x, counterY - cell * 0.9f, Art.TOMATO, clock)
            }
            else -> {}
        }
    }

    private fun drawFloats(cv: Canvas) {
        val it = floats.iterator()
        text.textSize = cell * 0.34f
        while (it.hasNext()) {
            val f = it.next()
            val age = clock - f.born
            if (age > 1.2f) { it.remove(); continue }
            text.color = Art.withAlpha(f.color, (255 * (1 - age / 1.2f)).toInt())
            cv.drawText(f.text, f.x, f.y - age * cell * 0.6f, text)
        }
    }

    private fun cellAt(x: Float, y: Float, l: Layout): Cell? {
        if (x < gx || y < gy) return null
        val c = Cell(((x - gx) / cell).toInt(), ((y - gy) / cell).toInt())
        return if (l.inside(c)) c else null
    }

    private fun placeAt(x: Float, y: Float, l: Layout): Int? {
        if (y < custTop - cell * 0.2f || y > gy + cell * 0.3f) return null
        var best: Int? = null; var bestD = Float.MAX_VALUE
        for (i in 0 until places) {
            val cx = cellLeft(Paths.slotCell(l, i, places).x) + cell / 2
            val dd = Math.abs(cx - x)
            if (dd < bestD && dd < cell * 0.75f) { bestD = dd; best = i }
        }
        return best
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val l = current() ?: return false
        when (mode) {
            Mode.PLAY -> if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                val g = game ?: return false
                val c = cellAt(e.x, e.y, l)
                if (c != null && c.y >= 1 && l.stationAt(c) != null) { g.tap(Action.Use(c)); invalidate(); return true }
                // Stations on row 1 sit right under the counter; a tap on the walkway near them still counts as a counter tap.
                val p = placeAt(e.x, e.y, l)
                if (p != null && g.places[p] != null) { g.tap(Action.Serve(p)); invalidate(); return true }
            }
            Mode.EDIT -> when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val c = cellAt(e.x, e.y, l) ?: return false
                    if (l.stationAt(c) == null) return false
                    dragFrom = c; dragX = e.x; dragY = e.y; invalidate()
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                MotionEvent.ACTION_MOVE -> { if (dragFrom != null) { dragX = e.x; dragY = e.y; invalidate() }; return true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val from = dragFrom ?: return true
                    dragFrom = null
                    val to = cellAt(e.x, e.y, l)
                    if (e.actionMasked == MotionEvent.ACTION_UP && to != null && to != from && to.y >= 1 && to !in l.pillars) {
                        val moved = if (l.stationAt(to) != null) l.swapped(from, to) else l.moved(l.stationAt(from)!!.kind, to)
                        layout = moved
                        if (glowCell == from) glowCell = null
                        onLayoutChanged?.invoke(moved)
                    }
                    invalidate()
                    return true
                }
            }
            Mode.REVIEW -> {}
        }
        return true
    }
}
