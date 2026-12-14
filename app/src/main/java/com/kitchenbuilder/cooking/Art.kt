package com.kitchenbuilder.cooking

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.kitchenbuilder.cooking.engine.Item
import com.kitchenbuilder.cooking.engine.StationKind

/** All game art, drawn with shapes so the app stays small and every picture is original. */
object Art {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val r = RectF()
    private val path = Path()

    const val TEXT = 0xFF3B2A20.toInt()
    const val TOMATO = 0xFFE4572E.toInt()
    const val MUSTARD = 0xFFF2B33D.toInt()
    const val MINT = 0xFF7BC8A4.toInt()
    const val CREAM = 0xFFFFF4E0.toInt()
    private const val BUN = 0xFFE39A45.toInt()
    private const val MEAT = 0xFF7A4A2A.toInt()

    private fun c(color: Int) = fill.apply { this.color = color; style = Paint.Style.FILL }
    private fun l(color: Int, w: Float) = line.apply { this.color = color; strokeWidth = w }

    fun oval(cv: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int) {
        r.set(cx - rx, cy - ry, cx + rx, cy + ry); cv.drawOval(r, c(color))
    }

    fun round(cv: Canvas, left: Float, top: Float, right: Float, bottom: Float, rad: Float, color: Int) {
        r.set(left, top, right, bottom); cv.drawRoundRect(r, rad, rad, c(color))
    }

    /** Draws [item] centered on (cx, cy), about [s] pixels wide. */
    fun item(cv: Canvas, item: Item, cx: Float, cy: Float, s: Float) {
        val h = s / 2
        when (item) {
            Item.PATTY -> { oval(cv, cx, cy, h * 0.8f, h * 0.45f, MEAT); l(0xFF5A3418.toInt(), s * 0.05f)
                for (i in -1..1) cv.drawLine(cx - h * 0.4f + i * h * 0.3f, cy - h * 0.2f, cx - h * 0.2f + i * h * 0.3f, cy + h * 0.2f, line) }
            Item.BURNT -> { oval(cv, cx, cy, h * 0.8f, h * 0.45f, 0xFF2B2522.toInt())
                oval(cv, cx - h * 0.3f, cy - h * 0.7f, h * 0.2f, h * 0.2f, 0x99888888.toInt())
                oval(cv, cx + h * 0.1f, cy - h * 0.95f, h * 0.25f, h * 0.25f, 0x77888888) }
            Item.BURGER -> {
                round(cv, cx - h * 0.85f, cy + h * 0.25f, cx + h * 0.85f, cy + h * 0.65f, h * 0.2f, BUN)
                round(cv, cx - h * 0.9f, cy - h * 0.05f, cx + h * 0.9f, cy + h * 0.3f, h * 0.15f, MEAT)
                round(cv, cx - h * 0.95f, cy - h * 0.15f, cx + h * 0.95f, cy + h * 0.02f, h * 0.08f, MINT)
                r.set(cx - h * 0.85f, cy - h * 0.8f, cx + h * 0.85f, cy + h * 0.35f); cv.drawArc(r, 180f, 180f, true, c(BUN))
                for (i in -1..1) oval(cv, cx + i * h * 0.35f, cy - h * 0.45f + (if (i == 0) -h * 0.1f else 0f), h * 0.07f, h * 0.05f, CREAM)
            }
            Item.FRIES -> {
                for (i in -2..2) round(cv, cx + i * h * 0.18f - h * 0.06f, cy - h * 0.85f + (i * i) * h * 0.06f, cx + i * h * 0.18f + h * 0.06f, cy, h * 0.03f, MUSTARD)
                path.reset(); path.moveTo(cx - h * 0.6f, cy - h * 0.25f); path.lineTo(cx + h * 0.6f, cy - h * 0.25f)
                path.lineTo(cx + h * 0.45f, cy + h * 0.8f); path.lineTo(cx - h * 0.45f, cy + h * 0.8f); path.close()
                cv.drawPath(path, c(TOMATO)); oval(cv, cx, cy + h * 0.25f, h * 0.18f, h * 0.18f, CREAM)
            }
            Item.COLA -> {
                l(0xFFFFFFFF.toInt(), s * 0.06f); cv.drawLine(cx + h * 0.1f, cy - h * 0.6f, cx + h * 0.35f, cy - h * 0.95f, line)
                path.reset(); path.moveTo(cx - h * 0.5f, cy - h * 0.55f); path.lineTo(cx + h * 0.5f, cy - h * 0.55f)
                path.lineTo(cx + h * 0.38f, cy + h * 0.85f); path.lineTo(cx - h * 0.38f, cy + h * 0.85f); path.close()
                cv.drawPath(path, c(0xFFD7322B.toInt()))
                round(cv, cx - h * 0.55f, cy - h * 0.7f, cx + h * 0.55f, cy - h * 0.5f, h * 0.08f, 0xFFF5F5F5.toInt())
                round(cv, cx - h * 0.45f, cy + h * 0.05f, cx + h * 0.45f, cy + h * 0.25f, 0f, CREAM)
            }
            Item.PIZZA -> {
                oval(cv, cx, cy, h * 0.9f, h * 0.9f, 0xFFE8B25A.toInt()); oval(cv, cx, cy, h * 0.72f, h * 0.72f, TOMATO)
                for (a in 0 until 5) { val ang = a * 1.256; oval(cv, cx + (Math.cos(ang) * h * 0.42).toFloat(), cy + (Math.sin(ang) * h * 0.42).toFloat(), h * 0.14f, h * 0.14f, 0xFF9C2A1A.toInt()) }
                oval(cv, cx, cy, h * 0.16f, h * 0.16f, 0xFFFFE08A.toInt())
            }
            Item.SUSHI -> {
                round(cv, cx - h * 0.8f, cy - h * 0.2f, cx + h * 0.8f, cy + h * 0.55f, h * 0.3f, 0xFFFAFAF5.toInt())
                round(cv, cx - h * 0.85f, cy - h * 0.55f, cx + h * 0.85f, cy + h * 0.05f, h * 0.3f, 0xFFF08A5D.toInt())
                l(0xFFFFC0A0.toInt(), s * 0.04f); for (i in -1..1) cv.drawLine(cx + i * h * 0.4f - h * 0.1f, cy - h * 0.45f, cx + i * h * 0.4f + h * 0.1f, cy - h * 0.05f, line)
                round(cv, cx - h * 0.12f, cy - h * 0.6f, cx + h * 0.12f, cy + h * 0.58f, h * 0.04f, 0xFF203A2C.toInt())
            }
            Item.TEA, Item.COFFEE -> {
                oval(cv, cx, cy + h * 0.65f, h * 0.9f, h * 0.2f, 0xFFE9E2D8.toInt())
                l(if (item == Item.TEA) MINT else 0xFFFFFFFF.toInt(), s * 0.08f); r.set(cx + h * 0.35f, cy - h * 0.25f, cx + h * 0.85f, cy + h * 0.25f); cv.drawArc(r, -90f, 180f, false, line)
                round(cv, cx - h * 0.6f, cy - h * 0.45f, cx + h * 0.6f, cy + h * 0.6f, h * 0.25f, if (item == Item.TEA) MINT else 0xFFFFFFFF.toInt())
                oval(cv, cx, cy - h * 0.42f, h * 0.55f, h * 0.15f, if (item == Item.TEA) 0xFFB5772E.toInt() else 0xFF5B3A22.toInt())
                l(0x88B0A090.toInt(), s * 0.04f); cv.drawLine(cx - h * 0.2f, cy - h * 0.7f, cx - h * 0.1f, cy - h * 0.95f, line); cv.drawLine(cx + h * 0.15f, cy - h * 0.7f, cx + h * 0.25f, cy - h * 0.95f, line)
            }
            Item.CROISSANT -> {
                for (i in -2..2) {
                    val k = 1f - Math.abs(i) * 0.2f
                    oval(cv, cx + i * h * 0.32f, cy + Math.abs(i) * h * 0.18f, h * 0.24f * k + h * 0.08f, h * 0.38f * k, if (i % 2 == 0) 0xFFE0A04A.toInt() else 0xFFC9812F.toInt())
                }
            }
            Item.STEAK -> {
                oval(cv, cx, cy + h * 0.15f, h * 0.95f, h * 0.55f, 0xFFF2EEE8.toInt())
                oval(cv, cx, cy, h * 0.7f, h * 0.45f, 0xFF8A3F22.toInt())
                l(0xFFF0D5B8.toInt(), s * 0.06f); r.set(cx - h * 0.55f, cy - h * 0.35f, cx + h * 0.2f, cy + h * 0.3f); cv.drawArc(r, 180f, 90f, false, line)
                l(0xFF5E2812.toInt(), s * 0.04f); for (i in -1..1) cv.drawLine(cx + i * h * 0.3f - h * 0.1f, cy - h * 0.15f, cx + i * h * 0.3f + h * 0.1f, cy + h * 0.15f, line)
            }
        }
    }

    fun stationColor(kind: StationKind): Int = when (kind) {
        StationKind.GRILL, StationKind.STEAK_GRILL -> 0xFF4A4E57.toInt()
        StationKind.BUN_BOARD, StationKind.SUSHI_BOARD -> 0xFFC98B55.toInt()
        StationKind.FRYER -> 0xFFB8C2CC.toInt()
        StationKind.DRINKS -> 0xFF5DA9D6.toInt()
        StationKind.OVEN -> 0xFFB5552F.toInt()
        StationKind.TEA_POT -> 0xFF6FB596.toInt()
        StationKind.COFFEE_MACHINE -> 0xFF6B4A35.toInt()
        StationKind.PASTRY_CASE -> 0xFFE8D8C0.toInt()
        StationKind.TRASH -> 0xFF8E9AA3.toInt()
    }

    /** A station tile filling the square at (x, y) with side [s]. */
    fun station(cv: Canvas, kind: StationKind, x: Float, y: Float, s: Float, level: Int) {
        val p = s * 0.06f
        round(cv, x + p, y + p + s * 0.05f, x + s - p, y + s - p + s * 0.05f, s * 0.14f, 0x33000000)
        round(cv, x + p, y + p, x + s - p, y + s - p, s * 0.14f, stationColor(kind))
        val cx = x + s / 2; val cy = y + s / 2
        when (kind) {
            StationKind.GRILL, StationKind.STEAK_GRILL -> { l(0xFF8D939C.toInt(), s * 0.035f); for (i in 1..4) cv.drawLine(x + s * 0.2f, y + s * (0.15f + i * 0.14f), x + s * 0.8f, y + s * (0.15f + i * 0.14f), line) }
            StationKind.FRYER -> { round(cv, x + s * 0.18f, y + s * 0.25f, x + s * 0.82f, y + s * 0.8f, s * 0.08f, 0xFFE4B54A.toInt()) }
            StationKind.OVEN -> { round(cv, x + s * 0.2f, y + s * 0.3f, x + s * 0.8f, y + s * 0.78f, s * 0.25f, 0xFF2B1A12.toInt()); oval(cv, cx, y + s * 0.65f, s * 0.2f, s * 0.07f, 0xFFF2B33D.toInt()) }
            StationKind.TRASH -> {
                round(cv, x + s * 0.28f, y + s * 0.3f, x + s * 0.72f, y + s * 0.82f, s * 0.06f, 0xFF5E6870.toInt())
                round(cv, x + s * 0.22f, y + s * 0.22f, x + s * 0.78f, y + s * 0.32f, s * 0.04f, 0xFF4A535A.toInt())
            }
            StationKind.BUN_BOARD -> item(cv, Item.BURGER, cx, cy, s * 0.55f)
            StationKind.PASTRY_CASE -> { round(cv, x + s * 0.15f, y + s * 0.2f, x + s * 0.85f, y + s * 0.8f, s * 0.08f, 0x66FFFFFF) }
            else -> {}
        }
        kind.produces?.let { item(cv, it, cx, cy - s * 0.02f, s * 0.42f) }
        for (i in 0 until level) oval(cv, x + s * 0.2f + i * s * 0.13f, y + s * 0.14f, s * 0.05f, s * 0.05f, MUSTARD)
    }

    private val skins = intArrayOf(0xFFF6D3B3.toInt(), 0xFFE0AC7E.toInt(), 0xFFB97A4F.toInt(), 0xFF7E5034.toInt())
    private val hair = intArrayOf(0xFF3B2A20.toInt(), 0xFF8A4B22.toInt(), 0xFFE0B04A.toInt(), 0xFF222222.toInt(), 0xFFB03A2E.toInt())
    private val shirts = intArrayOf(0xFF5B8DEF.toInt(), MINT, 0xFFB57BE0.toInt(), MUSTARD, 0xFF4FB3C9.toInt(), 0xFFEF7FA6.toInt())

    /** A customer seen from the front; [mood] 1 is happy, 0 is about to leave. */
    fun customer(cv: Canvas, seed: Int, cx: Float, bottom: Float, s: Float, mood: Double) {
        val skin = skins[seed % skins.size]
        round(cv, cx - s * 0.32f, bottom - s * 0.45f, cx + s * 0.32f, bottom + s * 0.2f, s * 0.2f, shirts[(seed / 3) % shirts.size])
        val hy = bottom - s * 0.66f
        oval(cv, cx, hy - s * 0.05f, s * 0.28f, s * 0.27f, hair[(seed / 7) % hair.size])
        oval(cv, cx, hy, s * 0.25f, s * 0.26f, skin)
        r.set(cx - s * 0.27f, hy - s * 0.33f, cx + s * 0.27f, hy - s * 0.02f); cv.drawArc(r, 180f, 180f, true, c(hair[(seed / 7) % hair.size]))
        oval(cv, cx - s * 0.09f, hy + s * 0.02f, s * 0.03f, s * 0.04f, TEXT)
        oval(cv, cx + s * 0.09f, hy + s * 0.02f, s * 0.03f, s * 0.04f, TEXT)
        l(TEXT, s * 0.035f)
        when {
            mood > 0.6 -> { r.set(cx - s * 0.1f, hy + s * 0.04f, cx + s * 0.1f, hy + s * 0.16f); cv.drawArc(r, 20f, 140f, false, line) }
            mood > 0.3 -> cv.drawLine(cx - s * 0.08f, hy + s * 0.13f, cx + s * 0.08f, hy + s * 0.13f, line)
            else -> { r.set(cx - s * 0.1f, hy + s * 0.11f, cx + s * 0.1f, hy + s * 0.22f); cv.drawArc(r, 200f, 140f, false, line)
                cv.drawLine(cx - s * 0.15f, hy - s * 0.1f, cx - s * 0.04f, hy - s * 0.06f, line); cv.drawLine(cx + s * 0.15f, hy - s * 0.1f, cx + s * 0.04f, hy - s * 0.06f, line) }
        }
    }

    /** The chef seen from above at an angle, standing at (cx, cy). */
    fun chef(cv: Canvas, cx: Float, cy: Float, s: Float, walking: Boolean, t: Float) {
        val bob = if (walking) (Math.sin(t * 18.0) * s * 0.03).toFloat() else 0f
        oval(cv, cx, cy + s * 0.32f, s * 0.3f, s * 0.1f, 0x33000000)
        round(cv, cx - s * 0.26f, cy - s * 0.05f + bob, cx + s * 0.26f, cy + s * 0.32f + bob, s * 0.14f, 0xFFFFFFFF.toInt())
        round(cv, cx - s * 0.05f, cy + bob, cx + s * 0.05f, cy + s * 0.3f + bob, 0f, 0xFFE9E2D8.toInt())
        oval(cv, cx, cy - s * 0.18f + bob, s * 0.2f, s * 0.2f, 0xFFF6D3B3.toInt())
        oval(cv, cx - s * 0.07f, cy - s * 0.17f + bob, s * 0.025f, s * 0.03f, TEXT)
        oval(cv, cx + s * 0.07f, cy - s * 0.17f + bob, s * 0.025f, s * 0.03f, TEXT)
        l(TEXT, s * 0.025f); r.set(cx - s * 0.07f, cy - s * 0.14f + bob, cx + s * 0.07f, cy - s * 0.06f + bob); cv.drawArc(r, 20f, 140f, false, line)
        round(cv, cx - s * 0.17f, cy - s * 0.38f + bob, cx + s * 0.17f, cy - s * 0.3f + bob, s * 0.03f, 0xFFFFFFFF.toInt())
        oval(cv, cx - s * 0.1f, cy - s * 0.45f + bob, s * 0.11f, s * 0.1f, 0xFFFFFFFF.toInt())
        oval(cv, cx + s * 0.1f, cy - s * 0.45f + bob, s * 0.11f, s * 0.1f, 0xFFFFFFFF.toInt())
        oval(cv, cx, cy - s * 0.5f + bob, s * 0.12f, s * 0.11f, 0xFFFFFFFF.toInt())
    }

    fun star(cv: Canvas, cx: Float, cy: Float, rad: Float, color: Int) {
        path.reset()
        for (i in 0 until 10) {
            val a = Math.PI / 2 + i * Math.PI / 5
            val rr = if (i % 2 == 0) rad else rad * 0.45f
            val px = cx + (Math.cos(a) * rr).toFloat(); val py = cy - (Math.sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close(); cv.drawPath(path, c(color))
    }

    fun coin(cv: Canvas, cx: Float, cy: Float, rad: Float) {
        oval(cv, cx, cy, rad, rad, 0xFFE0A02A.toInt()); oval(cv, cx, cy, rad * 0.72f, rad * 0.72f, MUSTARD)
    }

    fun withAlpha(color: Int, a: Int) = Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
}
