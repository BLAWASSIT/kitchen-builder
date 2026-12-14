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
import com.kitchenbuilder.cooking.engine.Recipes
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
    /** When set, the pointer follows this: the next useful tap, asked a few times a second while the chef is idle. */
    var guide: (() -> Action?)? = null
    private var guideAt = -1f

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
    private var winTop = 0f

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
        cell = min(availW / l.width, availH / (l.height + 2.5f))
        gx = (width - cell * l.width) / 2
        // The street window takes the spare height, within limits, so tall phones show more of the restaurant front.
        val front = (availH - cell * (l.height + 0.45f)).coerceIn(cell * 2.05f, cell * 3.2f)
        val start = hudH + 8 * d + max(0f, availH - front - cell * (l.height + 0.45f)) / 2
        winTop = start + cell * 0.25f
        counterY = start + front
        custTop = counterY - cell * 2.0f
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
        drawCounter(cv, l)
        drawCustomers(cv, l, g)
        drawKitchen(cv, l, g)
        if (mode != Mode.EDIT && g != null) drawHud(cv, g)
        if (g != null && mode == Mode.PLAY) updateGuide(g)
        drawPointer(cv, l)
        drawFloats(cv)
        dragFrom?.let { from -> l.stationAt(from)?.let { Art.station(cv, it.kind, dragX - cell / 2, dragY - cell / 2, cell, it.level, clock) } }

        // The scene is always animated: grills flicker and customers breathe.
        postInvalidateOnAnimation()
    }

    private fun drawRoom(cv: Canvas, l: Layout) {
        val left = gx - cell * 0.3f; val right = gx + cell * (l.width + 0.3f)
        // Warm wall behind everything, brick walls on both sides of the kitchen.
        Art.box(cv, 0f, hudH, width.toFloat(), height.toFloat(), 0f, 0xFFF7E3C4.toInt(), 0xFFEBCFA6.toInt())
        Art.bricks(cv, 0f, counterY, left, height.toFloat(), cell * 0.18f)
        Art.bricks(cv, right, counterY, width.toFloat(), height.toFloat(), cell * 0.18f)
        // The service window: the street outside, a wooden frame and a striped awning.
        Art.round(cv, left - cell * 0.08f, winTop - cell * 0.08f, right + cell * 0.08f, counterY, cell * 0.12f, 0xFF8A5530.toInt())
        Art.street(cv, left, winTop, right, counterY)
        Art.awning(cv, left - cell * 0.1f, winTop - cell * 0.12f, right + cell * 0.1f, cell * 0.32f)
        // Below the kitchen: the cabinet base along the bottom.
        val gridBottom = gy + cell * l.height
        if (height - gridBottom > 2 * d) Art.box(cv, left, gridBottom, right, height.toFloat(), 0f, 0xFFB98A5E.toInt(), 0xFF8A5E3A.toInt())
    }

    private fun drawCounter(cv: Canvas, l: Layout) {
        val left = gx - cell * 0.35f; val right = gx + cell * (l.width + 0.35f)
        Art.box(cv, left, counterY - cell * 0.04f, right, counterY + cell * 0.42f, cell * 0.06f, 0xFFC27A42.toInt(), 0xFF7E4720.toInt(), cell * 0.02f)
        Art.box(cv, left - cell * 0.05f, counterY - cell * 0.14f, right + cell * 0.05f, counterY + cell * 0.04f, cell * 0.06f, 0xFFF0B27A.toInt(), 0xFFC98450.toInt(), cell * 0.02f)
        Art.round(cv, left + cell * 0.1f, counterY - cell * 0.12f, right - cell * 0.1f, counterY - cell * 0.09f, cell * 0.02f, 0x55FFFFFF)
    }

    private fun drawGrid(cv: Canvas, l: Layout) {
        for (y in 0 until l.height) for (x in 0 until l.width) {
            val c = Cell(x, y)
            val col = when {
                y == 0 -> if (x % 2 == 0) 0xFFD9B48A.toInt() else 0xFFCFA97E.toInt()
                else -> if ((x + y) % 2 == 0) 0xFFF4EEE4.toInt() else 0xFFBCD0DA.toInt()
            }
            Art.round(cv, cellLeft(x), cellTop(y), cellLeft(x) + cell, cellTop(y) + cell, 0f, col)
            if (c in l.pillars) {
                Art.box(cv, cellLeft(x) + cell * 0.18f, cellTop(y) - cell * 0.5f, cellLeft(x) + cell * 0.82f, cellTop(y) + cell * 0.95f, cell * 0.06f, 0xFFE8D2B4.toInt(), 0xFFB89A78.toInt(), cell * 0.02f)
                Art.round(cv, cellLeft(x) + cell * 0.12f, cellTop(y) - cell * 0.56f, cellLeft(x) + cell * 0.88f, cellTop(y) - cell * 0.44f, cell * 0.04f, 0xFFC9AE8C.toInt())
            }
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

    /** Stations row by row, with the chef drawn between the rows so nearer things cover farther ones. */
    private fun drawKitchen(cv: Canvas, l: Layout, g: Game?) {
        val chefRow = g?.let { val to = it.nextCell ?: it.chef; max(it.chef.y, to.y) } ?: Int.MAX_VALUE
        for (y in 0 until l.height) {
            for (p in l.stations) if (p.cell.y == y) drawStation(cv, p.cell, p.kind, p.level, g)
            if (y == chefRow && g != null) drawChef(cv, g)
        }
    }

    private fun drawStation(cv: Canvas, cellPos: Cell, kind: com.kitchenbuilder.cooking.engine.StationKind, level: Int, g: Game?) {
        if (cellPos == dragFrom) return
        val pulse = (0.5 + 0.5 * Math.sin(clock * 6.0)).toFloat()
        val x = cellLeft(cellPos.x); val y = cellTop(cellPos.y)
        if (glowCell == cellPos) Art.glow(cv, x + cell / 2, y + cell / 2, cell * (0.75f + 0.08f * pulse), Art.withAlpha(Art.MUSTARD, 230))
        Art.station(cv, kind, x, y, cell, level, clock)
        val st = g?.stations?.get(cellPos) ?: return
        // What lies on a plate: the finished dish, or the parts stacked so far.
        if (st.plate.isNotEmpty()) {
            val dish = Recipes.dishOf(st.plate)
            if (dish != null) Art.item(cv, dish, x + cell / 2, y + cell * 0.36f, cell * 0.5f)
            else st.plate.forEachIndexed { i, item -> Art.item(cv, item, x + cell * (0.5f + (i - (st.plate.size - 1) / 2f) * 0.22f), y + cell * (0.38f - i * 0.04f), cell * 0.34f) }
        }
        val n = st.pots.size
        st.pots.forEachIndexed { i, pot ->
            val item = pot.item ?: return@forEachIndexed
            val bx = x + cell * (0.5f + (i - (n - 1) / 2f) * (if (n > 2) 0.27f else 0.32f)); val by = y + cell * 0.34f
            val rad = cell * (if (n > 2) 0.13f else 0.16f)
            Art.oval(cv, bx, by, rad, rad, 0xF2FFFFFF.toInt())
            Art.item(cv, item, bx, by, rad * 1.45f)
            if (item == Item.BURNT) return@forEachIndexed
            val prog = st.progress(pot, g.now).toFloat()
            val burning = st.burnSeconds != null && g.now - pot.started > st.burnSeconds - 3.0
            stroke.strokeWidth = cell * 0.055f
            stroke.color = when { burning -> if (pulse > 0.5f) Art.TOMATO else 0xFF2B2522.toInt(); prog >= 1f -> 0xFF3FAE6A.toInt(); else -> Art.MUSTARD }
            rect.set(bx - rad, by - rad, bx + rad, by + rad)
            cv.drawArc(rect, -90f, 360f * min(1f, prog), false, stroke)
            if (prog >= 1f && !burning) Art.glow(cv, bx, by, rad * 1.6f, 0x553FAE6A)
        }
        val queued = g.queue.count { it is Action.Use && it.cell == cellPos }
        if (queued > 0) badge(cv, x + cell * 0.86f, y + cell * 0.1f, queued)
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
            Art.customer(cv, c.guest.hashCode() and 0x7fffffff, cx, counterY - cell * 0.03f, cell * 1.25f, mood, clock)
            // Order bubble.
            val n = c.missing.size
            val iw = cell * 0.36f
            val bw = max(cell * 0.6f, n * iw + cell * 0.14f)
            val top = custTop - cell * 0.05f
            Art.round(cv, cx - bw / 2 + cell * 0.02f, top + cell * 0.03f, cx + bw / 2 + cell * 0.02f, top + iw + cell * 0.15f, cell * 0.12f, 0x33000000)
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

    private fun drawChef(cv: Canvas, g: Game) {
        val from = g.chef
        val to = g.nextCell ?: from
        val t = g.stepProgress.toFloat()
        val cx = cellLeft(from.x) + cell / 2 + (to.x - from.x) * cell * t
        val feet = cellTop(from.y) + cell * 0.86f + (to.y - from.y) * cell * t
        val s = cell * 1.15f
        Art.chef(cv, cx, feet, s, to != from, clock)
        // What the chef carries, held in front of the apron.
        val n = g.hands.size
        g.hands.forEachIndexed { i, item ->
            val hx = cx + (i - (n - 1) / 2f) * cell * 0.3f
            val hy = feet - s * 0.5f - (if (n == 3 && i == 1) cell * 0.08f else 0f)
            Art.oval(cv, hx, hy, cell * 0.16f, cell * 0.16f, 0xE6FFFFFF.toInt())
            Art.item(cv, item, hx, hy, cell * 0.25f)
        }
    }

    private fun drawHud(cv: Canvas, g: Game) {
        val pad = 14 * d
        val midY = hudH / 2 + 6 * d
        Art.box(cv, 4 * d, 6 * d, width - 4 * d, hudH - 2 * d, 16 * d, 0xFFFFF8EC.toInt(), 0xFFF2DFC0.toInt(), 2 * d)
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

    private fun updateGuide(g: Game) {
        val gd = guide ?: return
        if (g.queue.isNotEmpty() || g.nextCell != null) { pointCell = null; pointPlace = null; return }
        if (clock - guideAt < 0.25f && (pointCell != null || pointPlace != null)) return
        guideAt = clock
        when (val a = gd()) {
            is Action.Use -> { pointCell = a.cell; pointPlace = null }
            is Action.Serve -> { pointCell = null; pointPlace = a.place }
            null -> { pointCell = null; pointPlace = null }
        }
    }

    private fun drawPointer(cv: Canvas, l: Layout) {
        val pulse = (0.5 + 0.5 * Math.sin(clock * 5.0)).toFloat()
        val target = pointCell?.let { cellLeft(it.x) + cell / 2 to cellTop(it.y) + cell / 2 }
            ?: pointPlace?.let { cellLeft(Paths.slotCell(l, it, places).x) + cell / 2 to counterY - cell * 0.6f }
            ?: return
        Art.glow(cv, target.first, target.second, cell * 0.7f, Art.withAlpha(0xFFFFE27A.toInt(), (120 + 80 * pulse).toInt()))
        stroke.color = Art.withAlpha(0xFFFFFFFF.toInt(), 230); stroke.strokeWidth = 4 * d
        cv.drawCircle(target.first, target.second, cell * (0.5f + 0.08f * pulse), stroke)
        // A pointing hand with an outline: the finger tip touches the target, the palm sits below it.
        val hx = target.first + cell * 0.12f; val hy = target.second + cell * (0.12f + 0.12f * pulse)
        val outline = 0xFF4A2E1E.toInt()
        Art.round(cv, hx - cell * 0.09f, hy - cell * 0.02f, hx + cell * 0.09f, hy + cell * 0.34f, cell * 0.09f, outline)
        Art.round(cv, hx - cell * 0.06f, hy + cell * 0.01f, hx + cell * 0.06f, hy + cell * 0.31f, cell * 0.06f, 0xFFFFFFFF.toInt())
        Art.round(cv, hx - cell * 0.2f, hy + cell * 0.2f, hx + cell * 0.24f, hy + cell * 0.56f, cell * 0.14f, outline)
        Art.round(cv, hx - cell * 0.17f, hy + cell * 0.23f, hx + cell * 0.21f, hy + cell * 0.53f, cell * 0.12f, 0xFFFFFFFF.toInt())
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
