package com.kitchenbuilder.cooking

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.kitchenbuilder.cooking.engine.Item
import com.kitchenbuilder.cooking.engine.StationKind
import kotlin.math.cos
import kotlin.math.sin

/**
 * All game art, painted in code with gradients, outlines and highlights, so the app stays small and every picture
 * is our own.
 */
object Art {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    private val path = Path()

    const val TEXT = 0xFF3B2A20.toInt()
    const val TOMATO = 0xFFE4572E.toInt()
    const val MUSTARD = 0xFFF2B33D.toInt()
    const val MINT = 0xFF7BC8A4.toInt()
    const val CREAM = 0xFFFFF4E0.toInt()
    const val INK = 0xFF4A2E1E.toInt()
    private const val BUN = 0xFFE39A45.toInt()
    private const val BUN_DARK = 0xFFB86F27.toInt()
    private const val STEEL = 0xFFB9C3CC.toInt()
    private const val STEEL_DARK = 0xFF7D8892.toInt()

    private fun c(color: Int) = fill.apply { shader = null; this.color = color; style = Paint.Style.FILL }
    private fun l(color: Int, w: Float) = line.apply { this.color = color; strokeWidth = w }

    fun oval(cv: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int) {
        r.set(cx - rx, cy - ry, cx + rx, cy + ry); cv.drawOval(r, c(color))
    }

    fun round(cv: Canvas, left: Float, top: Float, right: Float, bottom: Float, rad: Float, color: Int) {
        r.set(left, top, right, bottom); cv.drawRoundRect(r, rad, rad, c(color))
    }

    /** A rounded box with a vertical gradient from [top] to [bottom] colour and an optional ink outline. */
    fun box(cv: Canvas, left: Float, t: Float, right: Float, b: Float, rad: Float, top: Int, bottom: Int, outline: Float = 0f) {
        r.set(left, t, right, b)
        shade.shader = LinearGradient(0f, t, 0f, b, top, bottom, Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, rad, rad, shade)
        if (outline > 0f) cv.drawRoundRect(r, rad, rad, l(withAlpha(INK, 150), outline))
    }

    fun ovalShaded(cv: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, light: Int, dark: Int, outline: Float = 0f) {
        r.set(cx - rx, cy - ry, cx + rx, cy + ry)
        shade.shader = RadialGradient(cx - rx * 0.35f, cy - ry * 0.4f, maxOf(rx, ry) * 1.4f, light, dark, Shader.TileMode.CLAMP)
        cv.drawOval(r, shade)
        if (outline > 0f) cv.drawOval(r, l(withAlpha(INK, 150), outline))
    }

    fun glow(cv: Canvas, cx: Float, cy: Float, rad: Float, color: Int) {
        if (rad <= 0f) return
        shade.shader = RadialGradient(cx, cy, rad, color, withAlpha(color, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, rad, shade)
    }

    // ---------------------------------------------------------------- food

    /** Draws [item] centered on (cx, cy), about [s] pixels wide. */
    fun item(cv: Canvas, item: Item, cx: Float, cy: Float, s: Float) {
        val h = s / 2
        val o = s * 0.035f
        when (item) {
            Item.PATTY -> {
                ovalShaded(cv, cx, cy, h * 0.85f, h * 0.45f, 0xFF9A6038.toInt(), 0xFF5A3418.toInt(), o)
                l(0xFF3E220E.toInt(), s * 0.05f)
                for (i in -1..1) cv.drawLine(cx - h * 0.45f + i * h * 0.32f, cy - h * 0.18f, cx - h * 0.2f + i * h * 0.32f, cy + h * 0.18f, line)
            }
            Item.BURNT -> {
                ovalShaded(cv, cx, cy, h * 0.85f, h * 0.45f, 0xFF4A403A.toInt(), 0xFF141110.toInt(), o)
                oval(cv, cx - h * 0.3f, cy - h * 0.75f, h * 0.22f, h * 0.22f, 0x99888888.toInt())
                oval(cv, cx + h * 0.12f, cy - h * 1.0f, h * 0.28f, h * 0.28f, 0x77888888)
            }
            Item.TOAST -> {
                r.set(cx - h * 0.85f, cy - h * 0.7f, cx + h * 0.85f, cy + h * 0.5f)
                shade.shader = LinearGradient(0f, cy - h * 0.7f, 0f, cy + h * 0.2f, 0xFFF0B868.toInt(), BUN_DARK, Shader.TileMode.CLAMP)
                cv.drawArc(r, 180f, 180f, true, shade); cv.drawArc(r, 180f, 180f, true, l(withAlpha(INK, 150), o))
                box(cv, cx - h * 0.85f, cy + h * 0.05f, cx + h * 0.85f, cy + h * 0.55f, h * 0.2f, 0xFFE8A04E.toInt(), BUN_DARK, o)
                for (i in -1..1) oval(cv, cx + i * h * 0.35f, cy - h * 0.38f + (if (i == 0) -h * 0.1f else 0f), h * 0.07f, h * 0.05f, CREAM)
            }
            Item.CHEESE -> {
                path.reset(); path.moveTo(cx - h * 0.85f, cy + h * 0.45f); path.lineTo(cx + h * 0.85f, cy + h * 0.45f)
                path.lineTo(cx + h * 0.85f, cy - h * 0.05f); path.lineTo(cx - h * 0.55f, cy - h * 0.5f); path.close()
                shade.shader = LinearGradient(0f, cy - h * 0.5f, 0f, cy + h * 0.45f, 0xFFFFE07A.toInt(), 0xFFF2A81D.toInt(), Shader.TileMode.CLAMP)
                cv.drawPath(path, shade); cv.drawPath(path, l(withAlpha(INK, 150), o))
                oval(cv, cx - h * 0.1f, cy + h * 0.1f, h * 0.12f, h * 0.1f, 0xFFE3961A.toInt())
                oval(cv, cx + h * 0.45f, cy + h * 0.2f, h * 0.08f, h * 0.07f, 0xFFE3961A.toInt())
            }
            Item.BURGER, Item.CHEESEBURGER -> {
                box(cv, cx - h * 0.85f, cy + h * 0.3f, cx + h * 0.85f, cy + h * 0.7f, h * 0.2f, 0xFFE8A04E.toInt(), BUN_DARK, o)
                box(cv, cx - h * 0.92f, cy - h * 0.02f, cx + h * 0.92f, cy + h * 0.34f, h * 0.16f, 0xFF8E5630.toInt(), 0xFF4E2C14.toInt(), o)
                if (item == Item.CHEESEBURGER) {
                    path.reset(); path.moveTo(cx - h * 0.95f, cy - h * 0.05f); path.lineTo(cx + h * 0.95f, cy - h * 0.05f)
                    path.lineTo(cx + h * 0.7f, cy + h * 0.2f); path.lineTo(cx + h * 0.45f, cy + h * 0.02f); path.lineTo(cx - h * 0.2f, cy + h * 0.22f)
                    path.lineTo(cx - h * 0.5f, cy + h * 0.02f); path.close(); cv.drawPath(path, c(0xFFFFC93C.toInt()))
                }
                // Wavy lettuce and two tomato slices.
                path.reset(); path.moveTo(cx - h * 0.98f, cy - h * 0.05f)
                for (i in 0..8) path.lineTo(cx - h * 0.98f + i * h * 0.245f, cy - h * 0.12f + (if (i % 2 == 0) h * 0.12f else 0f))
                path.lineTo(cx + h * 0.98f, cy - h * 0.2f); path.lineTo(cx - h * 0.98f, cy - h * 0.2f); path.close()
                cv.drawPath(path, c(0xFF6CC24A.toInt()))
                oval(cv, cx - h * 0.35f, cy - h * 0.16f, h * 0.22f, h * 0.07f, 0xFFE4472E.toInt())
                oval(cv, cx + h * 0.3f, cy - h * 0.16f, h * 0.22f, h * 0.07f, 0xFFE4472E.toInt())
                r.set(cx - h * 0.88f, cy - h * 0.85f, cx + h * 0.88f, cy + h * 0.25f)
                shade.shader = LinearGradient(0f, cy - h * 0.85f, 0f, cy - h * 0.1f, 0xFFF6BE6C.toInt(), BUN, Shader.TileMode.CLAMP)
                cv.drawArc(r, 180f, 180f, true, shade); cv.drawArc(r, 180f, 180f, true, l(withAlpha(INK, 150), o))
                oval(cv, cx - h * 0.3f, cy - h * 0.6f, h * 0.22f, h * 0.08f, 0x55FFFFFF)
                for (i in -2..2) oval(cv, cx + i * h * 0.28f, cy - h * 0.45f - (2 - Math.abs(i)) * h * 0.06f, h * 0.06f, h * 0.04f, CREAM)
            }
            Item.FRIES -> {
                for (i in -3..3) {
                    val x = cx + i * h * 0.15f
                    box(cv, x - h * 0.07f, cy - h * 0.9f + (i * i) * h * 0.04f, x + h * 0.07f, cy, h * 0.03f, 0xFFFFE07A.toInt(), 0xFFF2B33D.toInt())
                }
                path.reset(); path.moveTo(cx - h * 0.65f, cy - h * 0.3f); path.quadTo(cx, cy - h * 0.1f, cx + h * 0.65f, cy - h * 0.3f)
                path.lineTo(cx + h * 0.48f, cy + h * 0.85f); path.lineTo(cx - h * 0.48f, cy + h * 0.85f); path.close()
                shade.shader = LinearGradient(cx - h * 0.6f, 0f, cx + h * 0.6f, 0f, 0xFFF0644A.toInt(), 0xFFC23A20.toInt(), Shader.TileMode.CLAMP)
                cv.drawPath(path, shade); cv.drawPath(path, l(withAlpha(INK, 150), o))
                l(CREAM, s * 0.05f); r.set(cx - h * 0.22f, cy + h * 0.1f, cx + h * 0.22f, cy + h * 0.5f); cv.drawArc(r, 200f, 140f, false, line)
            }
            Item.COLA -> {
                l(0xFFFFFFFF.toInt(), s * 0.06f); cv.drawLine(cx + h * 0.1f, cy - h * 0.62f, cx + h * 0.35f, cy - h * 1.0f, line)
                l(TOMATO, s * 0.02f); cv.drawLine(cx + h * 0.1f, cy - h * 0.62f, cx + h * 0.35f, cy - h * 1.0f, line)
                path.reset(); path.moveTo(cx - h * 0.5f, cy - h * 0.55f); path.lineTo(cx + h * 0.5f, cy - h * 0.55f)
                path.lineTo(cx + h * 0.38f, cy + h * 0.85f); path.lineTo(cx - h * 0.38f, cy + h * 0.85f); path.close()
                shade.shader = LinearGradient(cx - h * 0.5f, 0f, cx + h * 0.5f, 0f, 0xFFF04A3E.toInt(), 0xFFA8221A.toInt(), Shader.TileMode.CLAMP)
                cv.drawPath(path, shade); cv.drawPath(path, l(withAlpha(INK, 150), o))
                box(cv, cx - h * 0.56f, cy - h * 0.72f, cx + h * 0.56f, cy - h * 0.5f, h * 0.08f, 0xFFFFFFFF.toInt(), 0xFFDADADA.toInt(), o)
                round(cv, cx - h * 0.44f, cy + h * 0.02f, cx + h * 0.44f, cy + h * 0.26f, 0f, CREAM)
                round(cv, cx - h * 0.3f, cy - h * 0.45f, cx - h * 0.18f, cy + h * 0.7f, h * 0.05f, 0x44FFFFFF)
            }
            Item.DOUGH -> {
                ovalShaded(cv, cx, cy + h * 0.1f, h * 0.8f, h * 0.55f, 0xFFFFF3DA.toInt(), 0xFFE2C79A.toInt(), o)
                oval(cv, cx - h * 0.25f, cy - h * 0.1f, h * 0.2f, h * 0.1f, 0x66FFFFFF)
            }
            Item.PIZZA -> {
                ovalShaded(cv, cx, cy, h * 0.92f, h * 0.92f, 0xFFF2C67A.toInt(), 0xFFC98A3A.toInt(), o)
                ovalShaded(cv, cx, cy, h * 0.74f, h * 0.74f, 0xFFF05A36.toInt(), 0xFFB8321A.toInt())
                for (a in 0 until 7) { val ang = a * 0.9; oval(cv, cx + (cos(ang) * h * 0.42).toFloat(), cy + (sin(ang) * h * 0.42).toFloat(), h * 0.16f, h * 0.12f, 0xFFFFE7A0.toInt()) }
                for (a in 0 until 5) { val ang = a * 1.256 + 0.4; ovalShaded(cv, cx + (cos(ang) * h * 0.35).toFloat(), cy + (sin(ang) * h * 0.35).toFloat(), h * 0.13f, h * 0.13f, 0xFFC0392B.toInt(), 0xFF7A1A10.toInt()) }
                l(withAlpha(INK, 90), s * 0.02f)
                for (a in 0 until 3) { val ang = a * Math.PI / 3; cv.drawLine(cx - (cos(ang) * h * 0.74).toFloat(), cy - (sin(ang) * h * 0.74).toFloat(), cx + (cos(ang) * h * 0.74).toFloat(), cy + (sin(ang) * h * 0.74).toFloat(), line) }
            }
            Item.RICE -> {
                r.set(cx - h * 0.85f, cy - h * 0.2f, cx + h * 0.85f, cy + h * 0.85f)
                shade.shader = LinearGradient(0f, cy, 0f, cy + h * 0.85f, 0xFF5B8DEF.toInt(), 0xFF2E5BB8.toInt(), Shader.TileMode.CLAMP)
                cv.drawArc(r, 0f, 180f, true, shade)
                ovalShaded(cv, cx, cy + h * 0.25f, h * 0.85f, h * 0.2f, 0xFFFFFFFF.toInt(), 0xFFE6E6E6.toInt())
                r.set(cx - h * 0.7f, cy - h * 0.45f, cx + h * 0.7f, cy + h * 0.5f); cv.drawArc(r, 180f, 180f, true, c(0xFFFBFBF6.toInt()))
                for (i in 0 until 6) oval(cv, cx - h * 0.4f + i * h * 0.16f, cy - h * 0.1f + (i % 2) * h * 0.08f, h * 0.05f, h * 0.03f, 0xFFE0E0D8.toInt())
            }
            Item.FISH -> {
                path.reset(); path.moveTo(cx - h * 0.85f, cy + h * 0.1f); path.quadTo(cx - h * 0.2f, cy - h * 0.65f, cx + h * 0.85f, cy - h * 0.15f)
                path.quadTo(cx + h * 0.2f, cy + h * 0.6f, cx - h * 0.85f, cy + h * 0.1f); path.close()
                shade.shader = LinearGradient(0f, cy - h * 0.5f, 0f, cy + h * 0.4f, 0xFFFFA07A.toInt(), 0xFFF06A3C.toInt(), Shader.TileMode.CLAMP)
                cv.drawPath(path, shade); cv.drawPath(path, l(withAlpha(INK, 150), o))
                l(0xFFFFD6C2.toInt(), s * 0.04f); for (i in 0 until 4) cv.drawLine(cx - h * 0.5f + i * h * 0.3f, cy - h * 0.3f, cx - h * 0.35f + i * h * 0.3f, cy + h * 0.2f, line)
            }
            Item.SUSHI -> {
                for (k in listOf(-0.45f, 0.45f)) {
                    val x = cx + k * h
                    box(cv, x - h * 0.42f, cy - h * 0.15f, x + h * 0.42f, cy + h * 0.55f, h * 0.25f, 0xFFFFFFFF.toInt(), 0xFFE3E3DA.toInt(), o)
                    box(cv, x - h * 0.46f, cy - h * 0.5f, x + h * 0.46f, cy + h * 0.05f, h * 0.25f, 0xFFFFA07A.toInt(), 0xFFF06A3C.toInt(), o)
                    l(0xFFFFD6C2.toInt(), s * 0.03f); cv.drawLine(x - h * 0.15f, cy - h * 0.4f, x, cy - h * 0.05f, line); cv.drawLine(x + h * 0.15f, cy - h * 0.4f, x + h * 0.25f, cy - h * 0.08f, line)
                    round(cv, x - h * 0.08f, cy - h * 0.52f, x + h * 0.08f, cy + h * 0.57f, h * 0.03f, 0xFF203A2C.toInt())
                }
            }
            Item.TEA, Item.COFFEE -> {
                ovalShaded(cv, cx, cy + h * 0.68f, h * 0.95f, h * 0.2f, 0xFFFFFFFF.toInt(), 0xFFD8D2C8.toInt(), o)
                val cup = if (item == Item.TEA) 0xFF8FD3B0.toInt() else 0xFFFFFFFF.toInt()
                val cupDark = if (item == Item.TEA) 0xFF4FA07A.toInt() else 0xFFCFC8BE.toInt()
                l(cupDark, s * 0.08f); r.set(cx + h * 0.35f, cy - h * 0.25f, cx + h * 0.85f, cy + h * 0.3f); cv.drawArc(r, -90f, 180f, false, line)
                box(cv, cx - h * 0.62f, cy - h * 0.45f, cx + h * 0.62f, cy + h * 0.62f, h * 0.28f, cup, cupDark, o)
                oval(cv, cx, cy - h * 0.42f, h * 0.56f, h * 0.15f, if (item == Item.TEA) 0xFFC28A3A.toInt() else 0xFF5B3A22.toInt())
                if (item == Item.COFFEE) oval(cv, cx, cy - h * 0.42f, h * 0.25f, h * 0.06f, 0xFFD9B48A.toInt())
                l(0x88B0A090.toInt(), s * 0.04f)
                path.reset(); path.moveTo(cx - h * 0.2f, cy - h * 0.65f); path.quadTo(cx - h * 0.35f, cy - h * 0.8f, cx - h * 0.15f, cy - h * 1.0f); cv.drawPath(path, line)
                path.reset(); path.moveTo(cx + h * 0.15f, cy - h * 0.65f); path.quadTo(cx, cy - h * 0.8f, cx + h * 0.2f, cy - h * 1.0f); cv.drawPath(path, line)
            }
            Item.CROISSANT -> {
                for (i in -2..2) {
                    val k = 1f - Math.abs(i) * 0.2f
                    ovalShaded(cv, cx + i * h * 0.32f, cy + Math.abs(i) * h * 0.18f, h * 0.24f * k + h * 0.09f, h * 0.4f * k, 0xFFF2BC62.toInt(), 0xFFB8722A.toInt(), o)
                }
                oval(cv, cx - h * 0.05f, cy - h * 0.2f, h * 0.12f, h * 0.07f, 0x66FFFFFF)
            }
            Item.STEAK, Item.STEAK_FRIES -> {
                ovalShaded(cv, cx, cy + h * 0.15f, h * 0.98f, h * 0.58f, 0xFFFFFFFF.toInt(), 0xFFD8D2C8.toInt(), o)
                val sx = if (item == Item.STEAK_FRIES) cx - h * 0.2f else cx
                ovalShaded(cv, sx, cy, h * 0.62f, h * 0.42f, 0xFFA45230.toInt(), 0xFF5E2812.toInt(), o)
                l(0xFFF0D5B8.toInt(), s * 0.06f); r.set(sx - h * 0.5f, cy - h * 0.32f, sx + h * 0.2f, cy + h * 0.3f); cv.drawArc(r, 180f, 90f, false, line)
                l(0xFF3E1608.toInt(), s * 0.04f); for (i in -1..1) cv.drawLine(sx + i * h * 0.28f - h * 0.1f, cy - h * 0.15f, sx + i * h * 0.28f + h * 0.1f, cy + h * 0.15f, line)
                if (item == Item.STEAK_FRIES) for (i in 0 until 4) {
                    val x = cx + h * 0.48f + i * h * 0.09f
                    box(cv, x - h * 0.05f, cy - h * 0.2f + i * h * 0.05f, x + h * 0.05f, cy + h * 0.45f, h * 0.02f, 0xFFFFE07A.toInt(), 0xFFF2B33D.toInt())
                }
                oval(cv, cx + h * 0.55f, cy - h * 0.25f, h * 0.12f, h * 0.08f, 0xFF6CC24A.toInt())
            }
        }
    }

    // ---------------------------------------------------------------- appliances

    /** A counter block with an appliance on it, filling the square at (x, y) with side [s]. */
    fun station(cv: Canvas, kind: StationKind, x: Float, y: Float, s: Float, level: Int, clock: Float = 0f) {
        val p = s * 0.05f
        val o = s * 0.02f
        // Shadow, then the cabinet: a top surface and a darker front face.
        round(cv, x + p, y + p + s * 0.08f, x + s - p, y + s - p + s * 0.06f, s * 0.12f, 0x44000000)
        val wood = kind == StationKind.PLATE || kind == StationKind.DOUGH_TRAY || kind == StationKind.TOASTER || kind == StationKind.TEA_POT || kind == StationKind.COFFEE_MACHINE
        val topA = if (wood) 0xFFE2A66A.toInt() else 0xFFDDE3E8.toInt()
        val topB = if (wood) 0xFFC07F45.toInt() else 0xFFAEB8C1.toInt()
        val frontA = if (wood) 0xFFB06A33.toInt() else 0xFF8D99A4.toInt()
        val frontB = if (wood) 0xFF7E4720.toInt() else 0xFF5E6A75.toInt()
        val split = y + s * 0.72f
        box(cv, x + p, split - s * 0.05f, x + s - p, y + s - p, s * 0.1f, frontA, frontB, o)
        box(cv, x + p, y + p, x + s - p, split, s * 0.12f, topA, topB, o)
        if (wood) { l(withAlpha(INK, 40), s * 0.012f); for (i in 1..3) cv.drawLine(x + p * 2, y + p + i * s * 0.16f, x + s - p * 2, y + p + i * s * 0.16f + s * 0.02f, line) }
        round(cv, x + s * 0.35f, y + s * 0.82f, x + s * 0.65f, y + s * 0.86f, s * 0.02f, withAlpha(0xFFFFFFFF.toInt(), 150))

        val cx = x + s / 2
        val top = y + p
        when (kind) {
            StationKind.GRILL, StationKind.STEAK_GRILL -> {
                box(cv, x + s * 0.12f, top + s * 0.06f, x + s * 0.88f, split - s * 0.06f, s * 0.06f, 0xFF3A3E46.toInt(), 0xFF1C1E22.toInt(), o)
                val flick = (0.5 + 0.5 * sin(clock * 9.0 + x)).toFloat()
                glow(cv, cx, (top + split) / 2, s * 0.38f, withAlpha(if (kind == StationKind.STEAK_GRILL) 0xFFFF6A2A.toInt() else 0xFFFF8A3A.toInt(), (80 + 60 * flick).toInt()))
                l(0xFF8D939C.toInt(), s * 0.03f)
                for (i in 1..4) cv.drawLine(x + s * 0.17f, top + s * (0.06f + i * 0.12f), x + s * 0.83f, top + s * (0.06f + i * 0.12f), line)
                for (i in 0 until 3) oval(cv, x + s * (0.3f + i * 0.2f), y + s * 0.78f, s * 0.04f, s * 0.04f, 0xFF2B2E33.toInt())
            }
            StationKind.TOASTER -> {
                box(cv, x + s * 0.18f, top + s * 0.12f, x + s * 0.82f, split - s * 0.02f, s * 0.14f, 0xFFF4F7F9.toInt(), 0xFF9FB0BD.toInt(), o)
                round(cv, x + s * 0.27f, top + s * 0.16f, x + s * 0.47f, top + s * 0.22f, s * 0.02f, 0xFF3A3E46.toInt())
                round(cv, x + s * 0.53f, top + s * 0.16f, x + s * 0.73f, top + s * 0.22f, s * 0.02f, 0xFF3A3E46.toInt())
                round(cv, x + s * 0.8f, top + s * 0.3f, x + s * 0.88f, top + s * 0.36f, s * 0.02f, 0xFF3A3E46.toInt())
                oval(cv, x + s * 0.32f, top + s * 0.36f, s * 0.05f, s * 0.1f, 0x88FFFFFF.toInt())
            }
            StationKind.FRIDGE -> {
                box(cv, x + s * 0.14f, y + s * 0.02f, x + s * 0.86f, y + s * 0.95f, s * 0.08f, 0xFFE9FBF3.toInt(), 0xFF9FD8C0.toInt(), o)
                l(withAlpha(INK, 90), s * 0.02f); cv.drawLine(x + s * 0.14f, y + s * 0.36f, x + s * 0.86f, y + s * 0.36f, line)
                round(cv, x + s * 0.72f, y + s * 0.12f, x + s * 0.77f, y + s * 0.3f, s * 0.02f, STEEL_DARK)
                round(cv, x + s * 0.72f, y + s * 0.45f, x + s * 0.77f, y + s * 0.7f, s * 0.02f, STEEL_DARK)
                item(cv, Item.CHEESE, x + s * 0.42f, y + s * 0.58f, s * 0.32f)
            }
            StationKind.PLATE -> {
                ovalShaded(cv, cx, (top + split) / 2, s * 0.36f, s * 0.24f, 0xFFFFFFFF.toInt(), 0xFFD6D0C6.toInt(), o)
                oval(cv, cx, (top + split) / 2, s * 0.24f, s * 0.15f, 0xFFF4F0EA.toInt())
            }
            StationKind.FRYER -> {
                box(cv, x + s * 0.12f, top + s * 0.08f, x + s * 0.88f, split - s * 0.04f, s * 0.06f, STEEL, STEEL_DARK, o)
                box(cv, x + s * 0.2f, top + s * 0.15f, x + s * 0.8f, split - s * 0.12f, s * 0.04f, 0xFFF6C94A.toInt(), 0xFFC98A1A.toInt())
                for (i in 0 until 4) oval(cv, x + s * (0.3f + i * 0.13f), top + s * (0.25f + (i % 2) * 0.12f), s * 0.025f, s * 0.025f, 0xAAFFF3C0.toInt())
                l(0xFF3A3E46.toInt(), s * 0.03f); cv.drawLine(cx, top + s * 0.2f, cx, top - s * 0.02f, line)
            }
            StationKind.DRINKS -> {
                box(cv, x + s * 0.16f, y + s * 0.02f, x + s * 0.84f, split + s * 0.05f, s * 0.08f, 0xFF4F9CD6.toInt(), 0xFF2A5E9E.toInt(), o)
                box(cv, x + s * 0.24f, y + s * 0.1f, x + s * 0.76f, y + s * 0.3f, s * 0.04f, 0xFFF04A3E.toInt(), 0xFFA8221A.toInt())
                round(cv, x + s * 0.24f, y + s * 0.38f, x + s * 0.76f, split - s * 0.02f, s * 0.04f, 0xFF1E3E66.toInt())
                for (i in 0 until 2) round(cv, x + s * (0.34f + i * 0.24f), y + s * 0.38f, x + s * (0.42f + i * 0.24f), y + s * 0.46f, s * 0.01f, STEEL)
            }
            StationKind.DOUGH_TRAY -> {
                box(cv, x + s * 0.12f, top + s * 0.1f, x + s * 0.88f, split - s * 0.06f, s * 0.05f, 0xFFD9A066.toInt(), 0xFFA8683A.toInt(), o)
                for (i in 0 until 3) item(cv, Item.DOUGH, x + s * (0.3f + i * 0.2f), top + s * 0.32f, s * 0.2f)
                for (i in 0 until 2) item(cv, Item.DOUGH, x + s * (0.4f + i * 0.2f), top + s * 0.46f, s * 0.2f)
            }
            StationKind.OVEN -> {
                path.reset(); path.moveTo(x + s * 0.1f, split + s * 0.04f); path.lineTo(x + s * 0.1f, top + s * 0.35f)
                path.quadTo(cx, top - s * 0.25f, x + s * 0.9f, top + s * 0.35f); path.lineTo(x + s * 0.9f, split + s * 0.04f); path.close()
                shade.shader = LinearGradient(0f, top, 0f, split, 0xFFD9774A.toInt(), 0xFF9C4224.toInt(), Shader.TileMode.CLAMP)
                cv.drawPath(path, shade); cv.drawPath(path, l(withAlpha(INK, 150), o))
                l(withAlpha(0xFF6E2A12.toInt(), 120), s * 0.015f); for (i in 1..3) cv.drawLine(x + s * 0.14f, top + s * (0.25f + i * 0.13f), x + s * 0.86f, top + s * (0.25f + i * 0.13f), line)
                r.set(x + s * 0.26f, top + s * 0.28f, x + s * 0.74f, split + s * 0.1f); cv.drawArc(r, 180f, 180f, true, c(0xFF1E120C.toInt()))
                glow(cv, cx, split - s * 0.04f, s * 0.22f, withAlpha(0xFFFFA43A.toInt(), (140 + 60 * sin(clock * 7.0)).toInt()))
            }
            StationKind.RICE_COOKER -> {
                ovalShaded(cv, cx, top + s * 0.38f, s * 0.34f, s * 0.28f, 0xFFFFFFFF.toInt(), 0xFFC9CED3.toInt(), o)
                ovalShaded(cv, cx, top + s * 0.2f, s * 0.26f, s * 0.1f, 0xFFF4F7F9.toInt(), 0xFFAEB8C1.toInt(), o)
                oval(cv, cx, top + s * 0.14f, s * 0.05f, s * 0.03f, 0xFF3A3E46.toInt())
                round(cv, cx - s * 0.08f, top + s * 0.44f, cx + s * 0.08f, top + s * 0.5f, s * 0.02f, MINT)
            }
            StationKind.FISH_BOX -> {
                box(cv, x + s * 0.12f, top + s * 0.08f, x + s * 0.88f, split - s * 0.02f, s * 0.06f, 0xFFE9F6FF.toInt(), 0xFF9CC9E6.toInt(), o)
                for (i in 0 until 6) oval(cv, x + s * (0.22f + (i % 3) * 0.25f), top + s * (0.2f + (i / 3) * 0.22f), s * 0.07f, s * 0.05f, 0xCCFFFFFF.toInt())
                item(cv, Item.FISH, cx, top + s * 0.32f, s * 0.42f)
            }
            StationKind.TEA_POT -> {
                oval(cv, cx, split - s * 0.06f, s * 0.3f, s * 0.07f, 0xFF3A3E46.toInt())
                ovalShaded(cv, cx, top + s * 0.38f, s * 0.26f, s * 0.22f, 0xFFA8E6C8.toInt(), 0xFF4FA07A.toInt(), o)
                l(0xFF4FA07A.toInt(), s * 0.05f); cv.drawLine(cx + s * 0.22f, top + s * 0.4f, cx + s * 0.38f, top + s * 0.22f, line)
                l(INK, s * 0.03f); r.set(cx - s * 0.16f, top + s * 0.02f, cx + s * 0.16f, top + s * 0.3f); cv.drawArc(r, 200f, 140f, false, line)
            }
            StationKind.COFFEE_MACHINE -> {
                box(cv, x + s * 0.16f, y + s * 0.02f, x + s * 0.84f, split, s * 0.08f, 0xFF7A5642.toInt(), 0xFF3E2A1E.toInt(), o)
                box(cv, x + s * 0.22f, y + s * 0.08f, x + s * 0.78f, y + s * 0.26f, s * 0.04f, STEEL, STEEL_DARK)
                round(cv, cx - s * 0.06f, y + s * 0.26f, cx + s * 0.06f, y + s * 0.36f, s * 0.02f, 0xFF2B2E33.toInt())
                oval(cv, x + s * 0.32f, y + s * 0.17f, s * 0.035f, s * 0.035f, TOMATO)
            }
            StationKind.PASTRY_OVEN -> {
                box(cv, x + s * 0.12f, y + s * 0.04f, x + s * 0.88f, split + s * 0.04f, s * 0.08f, STEEL, STEEL_DARK, o)
                box(cv, x + s * 0.2f, y + s * 0.2f, x + s * 0.8f, split - s * 0.06f, s * 0.05f, 0xFF3A2A20.toInt(), 0xFF1E120C.toInt())
                glow(cv, cx, (y + s * 0.2f + split) / 2, s * 0.26f, withAlpha(0xFFFFA43A.toInt(), 150))
                round(cv, x + s * 0.25f, y + s * 0.09f, x + s * 0.75f, y + s * 0.14f, s * 0.02f, 0xFF2B2E33.toInt())
            }
            StationKind.TRASH -> {
                box(cv, x + s * 0.26f, top + s * 0.2f, x + s * 0.74f, y + s * 0.92f, s * 0.06f, 0xFF8E9AA3.toInt(), 0xFF56616A.toInt(), o)
                l(withAlpha(INK, 70), s * 0.015f); for (i in 0 until 3) cv.drawLine(x + s * (0.38f + i * 0.12f), top + s * 0.3f, x + s * (0.38f + i * 0.12f), y + s * 0.85f, line)
                box(cv, x + s * 0.2f, top + s * 0.1f, x + s * 0.8f, top + s * 0.22f, s * 0.04f, 0xFF6D7880.toInt(), 0xFF4A535A.toInt(), o)
                round(cv, cx - s * 0.06f, top + s * 0.05f, cx + s * 0.06f, top + s * 0.1f, s * 0.02f, 0xFF4A535A.toInt())
            }
        }
        for (i in 0 until level) star(cv, x + s * 0.17f + i * s * 0.14f, y + s * 0.9f, s * 0.06f, MUSTARD)
    }

    // ---------------------------------------------------------------- people

    private val skins = intArrayOf(0xFFF6D3B3.toInt(), 0xFFE7B48A.toInt(), 0xFFC68B5E.toInt(), 0xFF8A5A3A.toInt(), 0xFF5E3A24.toInt())
    private val hairs = intArrayOf(0xFF3B2A20.toInt(), 0xFF8A4B22.toInt(), 0xFFE8C058.toInt(), 0xFF1E1A18.toInt(), 0xFFB03A2E.toInt(), 0xFFB8B8B8.toInt())
    private val shirts = intArrayOf(0xFF5B8DEF.toInt(), 0xFF4FB38A.toInt(), 0xFFB57BE0.toInt(), 0xFFF2B33D.toInt(), 0xFF4FB3C9.toInt(), 0xFFEF7FA6.toInt(), 0xFF2E3A59.toInt(), 0xFFE4572E.toInt())

    private fun darker(c: Int, f: Float = 0.7f) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

    /**
     * A customer from the waist up, leaning on the counter, with [bottom] at the counter top. [mood] 1 is happy and
     * 0 is about to leave.
     */
    fun customer(cv: Canvas, seed: Int, cx: Float, bottom: Float, s: Float, mood: Double, clock: Float) {
        val skin = skins[seed % skins.size]
        val hair = hairs[(seed / 5) % hairs.size]
        val shirt = shirts[(seed / 3) % shirts.size]
        val style = (seed / 11) % 6
        val o = s * 0.022f
        val bob = (sin(clock * 2.0 + seed) * s * 0.012).toFloat()
        val angry = mood < 0.3
        // Body and arms resting on the counter.
        box(cv, cx - s * 0.36f, bottom - s * 0.5f + bob, cx + s * 0.36f, bottom + s * 0.1f, s * 0.2f, shirt, darker(shirt), o)
        path.reset(); path.moveTo(cx - s * 0.1f, bottom - s * 0.5f + bob); path.lineTo(cx, bottom - s * 0.38f + bob); path.lineTo(cx + s * 0.1f, bottom - s * 0.5f + bob); path.close()
        cv.drawPath(path, c(if (style % 2 == 0) 0xFFFFFFFF.toInt() else darker(shirt, 0.55f)))
        ovalShaded(cv, cx - s * 0.3f, bottom - s * 0.02f, s * 0.13f, s * 0.08f, skin, darker(skin, 0.85f), o)
        ovalShaded(cv, cx + s * 0.3f, bottom - s * 0.02f, s * 0.13f, s * 0.08f, skin, darker(skin, 0.85f), o)
        // Neck and head.
        round(cv, cx - s * 0.07f, bottom - s * 0.6f + bob, cx + s * 0.07f, bottom - s * 0.46f + bob, s * 0.03f, darker(skin, 0.88f))
        val hy = bottom - s * 0.78f + bob
        if (style == 1 || style == 4) box(cv, cx - s * 0.27f, hy - s * 0.15f, cx + s * 0.27f, hy + s * 0.3f, s * 0.14f, hair, darker(hair), o)
        oval(cv, cx - s * 0.235f, hy + s * 0.02f, s * 0.045f, s * 0.06f, darker(skin, 0.9f))
        oval(cv, cx + s * 0.235f, hy + s * 0.02f, s * 0.045f, s * 0.06f, darker(skin, 0.9f))
        ovalShaded(cv, cx, hy, s * 0.23f, s * 0.25f, if (angry) blend(skin, TOMATO, 0.35f) else skin, darker(skin, 0.86f), o)
        when (style) {
            0, 1, 4 -> {
                r.set(cx - s * 0.25f, hy - s * 0.3f, cx + s * 0.25f, hy + s * 0.05f); cv.drawArc(r, 180f, 180f, true, c(hair))
                path.reset(); path.moveTo(cx - s * 0.24f, hy - s * 0.08f); path.quadTo(cx - s * 0.05f, hy - s * 0.02f, cx + s * 0.05f, hy - s * 0.2f)
                path.lineTo(cx - s * 0.2f, hy - s * 0.2f); path.close(); cv.drawPath(path, c(hair))
            }
            2 -> for (i in -3..3) oval(cv, cx + i * s * 0.07f, hy - s * 0.2f + Math.abs(i) * s * 0.03f, s * 0.08f, s * 0.08f, hair)
            3 -> {
                box(cv, cx - s * 0.22f, hy - s * 0.4f, cx + s * 0.22f, hy - s * 0.12f, s * 0.06f, 0xFF4A4E57.toInt(), 0xFF2B2E33.toInt(), o)
                round(cv, cx - s * 0.32f, hy - s * 0.16f, cx + s * 0.32f, hy - s * 0.1f, s * 0.03f, 0xFF2B2E33.toInt())
                round(cv, cx - s * 0.22f, hy - s * 0.2f, cx + s * 0.22f, hy - s * 0.16f, 0f, TOMATO)
            }
            5 -> {
                r.set(cx - s * 0.25f, hy - s * 0.3f, cx + s * 0.25f, hy + s * 0.02f); cv.drawArc(r, 180f, 180f, true, c(hair))
                oval(cv, cx, hy - s * 0.32f, s * 0.1f, s * 0.09f, hair)
            }
        }
        // Face.
        val ey = hy + s * 0.01f
        if (style == 4) {
            l(INK, o * 1.2f)
            r.set(cx - s * 0.17f, ey - s * 0.05f, cx - s * 0.03f, ey + s * 0.05f); cv.drawRoundRect(r, s * 0.02f, s * 0.02f, line)
            r.set(cx + s * 0.03f, ey - s * 0.05f, cx + s * 0.17f, ey + s * 0.05f); cv.drawRoundRect(r, s * 0.02f, s * 0.02f, line)
            cv.drawLine(cx - s * 0.03f, ey, cx + s * 0.03f, ey, line)
        }
        oval(cv, cx - s * 0.09f, ey, s * 0.04f, s * 0.045f, 0xFFFFFFFF.toInt()); oval(cv, cx + s * 0.09f, ey, s * 0.04f, s * 0.045f, 0xFFFFFFFF.toInt())
        oval(cv, cx - s * 0.085f, ey + s * 0.005f, s * 0.022f, s * 0.028f, INK); oval(cv, cx + s * 0.095f, ey + s * 0.005f, s * 0.022f, s * 0.028f, INK)
        l(darker(hair, 0.8f), o * 1.1f)
        if (angry) { cv.drawLine(cx - s * 0.14f, ey - s * 0.1f, cx - s * 0.04f, ey - s * 0.06f, line); cv.drawLine(cx + s * 0.14f, ey - s * 0.1f, cx + s * 0.04f, ey - s * 0.06f, line) }
        else { cv.drawLine(cx - s * 0.13f, ey - s * 0.08f, cx - s * 0.05f, ey - s * 0.09f, line); cv.drawLine(cx + s * 0.13f, ey - s * 0.08f, cx + s * 0.05f, ey - s * 0.09f, line) }
        oval(cv, cx, ey + s * 0.06f, s * 0.025f, s * 0.02f, darker(skin, 0.8f))
        if (mood > 0.6) { oval(cv, cx - s * 0.15f, ey + s * 0.08f, s * 0.04f, s * 0.025f, 0x55FF6A6A); oval(cv, cx + s * 0.15f, ey + s * 0.08f, s * 0.04f, s * 0.025f, 0x55FF6A6A) }
        l(INK, o * 1.3f)
        when {
            mood > 0.6 -> { r.set(cx - s * 0.08f, ey + s * 0.06f, cx + s * 0.08f, ey + s * 0.15f); cv.drawArc(r, 15f, 150f, false, line) }
            mood > 0.3 -> cv.drawLine(cx - s * 0.06f, ey + s * 0.12f, cx + s * 0.06f, ey + s * 0.12f, line)
            else -> {
                r.set(cx - s * 0.08f, ey + s * 0.1f, cx + s * 0.08f, ey + s * 0.19f); cv.drawArc(r, 200f, 140f, false, line)
                // Steam puffs from an angry customer.
                val t = (clock * 2f) % 1f
                val puff = withAlpha(0xFFFFFFFF.toInt(), (200 * (1 - t)).toInt())
                oval(cv, cx - s * 0.3f, hy - s * 0.25f - t * s * 0.15f, s * 0.05f + t * s * 0.03f, s * 0.05f + t * s * 0.03f, puff)
                oval(cv, cx + s * 0.3f, hy - s * 0.25f - t * s * 0.15f, s * 0.05f + t * s * 0.03f, s * 0.05f + t * s * 0.03f, puff)
            }
        }
    }

    /** The chef, standing with feet at (cx, feet); [s] is about the chef's height. */
    fun chef(cv: Canvas, cx: Float, feet: Float, s: Float, walking: Boolean, t: Float) {
        val o = s * 0.02f
        val step = if (walking) (sin(t * 16.0) * s * 0.05).toFloat() else 0f
        val bob = if (walking) Math.abs(sin(t * 16.0) * s * 0.02).toFloat() else 0f
        oval(cv, cx, feet, s * 0.26f, s * 0.07f, 0x44000000)
        box(cv, cx - s * 0.13f, feet - s * 0.28f - bob, cx - s * 0.02f, feet - s * 0.02f + step, s * 0.03f, 0xFF3B4A66.toInt(), 0xFF26304A.toInt(), o)
        box(cv, cx + s * 0.02f, feet - s * 0.28f - bob, cx + s * 0.13f, feet - s * 0.02f - step, s * 0.03f, 0xFF3B4A66.toInt(), 0xFF26304A.toInt(), o)
        oval(cv, cx - s * 0.08f, feet + step, s * 0.08f, s * 0.04f, 0xFF2B1E16.toInt())
        oval(cv, cx + s * 0.08f, feet - step, s * 0.08f, s * 0.04f, 0xFF2B1E16.toInt())
        val by = feet - s * 0.26f - bob
        box(cv, cx - s * 0.22f, by - s * 0.42f, cx + s * 0.22f, by + s * 0.02f, s * 0.12f, 0xFFFFFFFF.toInt(), 0xFFD9DEE3.toInt(), o)
        box(cv, cx - s * 0.17f, by - s * 0.28f, cx + s * 0.17f, by + s * 0.1f, s * 0.05f, TOMATO, 0xFFB23A1C.toInt(), o)
        round(cv, cx - s * 0.1f, by - s * 0.2f, cx + s * 0.1f, by - s * 0.1f, s * 0.03f, 0x33FFFFFF)
        for (i in 0 until 2) oval(cv, cx + (i * 2 - 1) * s * 0.08f, by - s * 0.34f, s * 0.018f, s * 0.018f, 0xFF9AA6B1.toInt())
        box(cv, cx - s * 0.32f, by - s * 0.4f, cx - s * 0.2f, by - s * 0.12f, s * 0.06f, 0xFFFFFFFF.toInt(), 0xFFD9DEE3.toInt(), o)
        box(cv, cx + s * 0.2f, by - s * 0.4f, cx + s * 0.32f, by - s * 0.12f, s * 0.06f, 0xFFFFFFFF.toInt(), 0xFFD9DEE3.toInt(), o)
        oval(cv, cx - s * 0.26f, by - s * 0.1f, s * 0.05f, s * 0.05f, 0xFFF6D3B3.toInt())
        oval(cv, cx + s * 0.26f, by - s * 0.1f, s * 0.05f, s * 0.05f, 0xFFF6D3B3.toInt())
        path.reset(); path.moveTo(cx - s * 0.1f, by - s * 0.42f); path.lineTo(cx + s * 0.1f, by - s * 0.42f); path.lineTo(cx, by - s * 0.32f); path.close()
        cv.drawPath(path, c(0xFF3FA06A.toInt()))
        val hy = by - s * 0.56f
        ovalShaded(cv, cx, hy, s * 0.17f, s * 0.17f, 0xFFF9DEC2.toInt(), 0xFFE2B48E.toInt(), o)
        oval(cv, cx - s * 0.06f, hy, s * 0.022f, s * 0.028f, INK); oval(cv, cx + s * 0.06f, hy, s * 0.022f, s * 0.028f, INK)
        oval(cv, cx - s * 0.11f, hy + s * 0.05f, s * 0.03f, s * 0.018f, 0x55FF6A6A); oval(cv, cx + s * 0.11f, hy + s * 0.05f, s * 0.03f, s * 0.018f, 0x55FF6A6A)
        l(0xFF5A3418.toInt(), s * 0.03f); path.reset(); path.moveTo(cx - s * 0.08f, hy + s * 0.07f); path.quadTo(cx, hy + s * 0.04f, cx + s * 0.08f, hy + s * 0.07f); cv.drawPath(path, line)
        l(INK, o * 1.3f); r.set(cx - s * 0.05f, hy + s * 0.06f, cx + s * 0.05f, hy + s * 0.12f); cv.drawArc(r, 20f, 140f, false, line)
        box(cv, cx - s * 0.15f, hy - s * 0.2f, cx + s * 0.15f, hy - s * 0.1f, s * 0.03f, 0xFFFFFFFF.toInt(), 0xFFE6E9EC.toInt(), o)
        for ((dx, dy, rr) in listOf(Triple(-0.1f, -0.27f, 0.1f), Triple(0.1f, -0.27f, 0.1f), Triple(0f, -0.33f, 0.12f))) {
            ovalShaded(cv, cx + dx * s, hy + dy * s, rr * s, rr * s * 0.9f, 0xFFFFFFFF.toInt(), 0xFFDDE2E6.toInt(), o)
        }
    }

    // ---------------------------------------------------------------- scenery and small things

    fun star(cv: Canvas, cx: Float, cy: Float, rad: Float, color: Int) {
        path.reset()
        for (i in 0 until 10) {
            val a = Math.PI / 2 + i * Math.PI / 5
            val rr = if (i % 2 == 0) rad else rad * 0.45f
            val px = cx + (cos(a) * rr).toFloat(); val py = cy - (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close(); cv.drawPath(path, c(color)); cv.drawPath(path, l(withAlpha(INK, 120), rad * 0.12f))
    }

    fun coin(cv: Canvas, cx: Float, cy: Float, rad: Float) {
        ovalShaded(cv, cx, cy, rad, rad, 0xFFFFD86A.toInt(), 0xFFD08A1A.toInt(), rad * 0.1f)
        oval(cv, cx, cy, rad * 0.6f, rad * 0.6f, 0x33FFFFFF)
    }

    fun withAlpha(color: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun blend(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )

    /** The view through the service window: sky, clouds, a street of shops, a tree and the pavement. */
    fun street(cv: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val w = right - left; val h = bottom - top
        box(cv, left, top, right, bottom, 0f, 0xFF9ED8F2.toInt(), 0xFFE6F6FB.toInt())
        oval(cv, left + w * 0.2f, top + h * 0.2f, w * 0.08f, h * 0.06f, 0xCCFFFFFF.toInt()); oval(cv, left + w * 0.27f, top + h * 0.18f, w * 0.07f, h * 0.07f, 0xCCFFFFFF.toInt())
        oval(cv, left + w * 0.75f, top + h * 0.14f, w * 0.06f, h * 0.05f, 0xCCFFFFFF.toInt())
        val colors = intArrayOf(0xFFF2B5A0.toInt(), 0xFFF7D9A0.toInt(), 0xFFB8D8C0.toInt(), 0xFFD5C1E8.toInt(), 0xFFF2C4C4.toInt(), 0xFFA8C8E8.toInt())
        var x = left - w * 0.02f; var i = 0
        while (x < right) {
            val bw = w * (0.16f + (i % 3) * 0.04f)
            val bt = top + h * (0.28f + (i % 4) * 0.07f)
            val col = colors[i % colors.size]
            box(cv, x, bt, x + bw, bottom, 0f, col, darker(col, 0.85f))
            round(cv, x - w * 0.005f, bt - h * 0.03f, x + bw + w * 0.005f, bt + h * 0.01f, 0f, darker(col, 0.7f))
            for (row in 0 until 3) for (k in 0 until 2) {
                val wx = x + bw * (0.18f + k * 0.42f); val wy = bt + h * (0.08f + row * 0.14f)
                if (wy + h * 0.08f < bottom - h * 0.15f) round(cv, wx, wy, wx + bw * 0.24f, wy + h * 0.08f, w * 0.005f, 0xFF6FA8C8.toInt())
            }
            x += bw; i++
        }
        round(cv, left + w * 0.62f, top + h * 0.55f, left + w * 0.645f, bottom, 0f, 0xFF7A5232.toInt())
        ovalShaded(cv, left + w * 0.632f, top + h * 0.48f, w * 0.08f, h * 0.15f, 0xFF8ED07A.toInt(), 0xFF3F8A4A.toInt())
        box(cv, left, bottom - h * 0.12f, right, bottom, 0f, 0xFFD8CFC4.toInt(), 0xFFB8AEA2.toInt())
    }

    /** A striped awning along the top of the window. */
    fun awning(cv: Canvas, left: Float, top: Float, right: Float, height: Float) {
        val n = 10
        val w = (right - left) / n
        for (i in 0 until n) {
            val col = if (i % 2 == 0) TOMATO else CREAM
            path.reset(); path.moveTo(left + i * w, top); path.lineTo(left + (i + 1) * w, top)
            path.lineTo(left + (i + 1) * w, top + height * 0.75f); path.quadTo(left + (i + 0.5f) * w, top + height * 1.15f, left + i * w, top + height * 0.75f); path.close()
            cv.drawPath(path, c(col))
        }
        box(cv, left, top, right, top + height * 0.18f, 0f, 0x55000000, 0x00000000)
    }

    /** A hanging lamp with a warm glow below it. */
    fun lamp(cv: Canvas, cx: Float, top: Float, bottom: Float, s: Float) {
        l(0xFF2B2E33.toInt(), s * 0.03f); cv.drawLine(cx, top, cx, bottom - s * 0.2f, line)
        glow(cv, cx, bottom + s * 0.25f, s * 1.1f, 0x40FFE7A0)
        path.reset(); path.moveTo(cx - s * 0.32f, bottom); path.lineTo(cx - s * 0.12f, bottom - s * 0.22f); path.lineTo(cx + s * 0.12f, bottom - s * 0.22f); path.lineTo(cx + s * 0.32f, bottom); path.close()
        shade.shader = LinearGradient(0f, bottom - s * 0.22f, 0f, bottom, 0xFF3A4A3E.toInt(), 0xFF1E2A22.toInt(), Shader.TileMode.CLAMP)
        cv.drawPath(path, shade)
        oval(cv, cx, bottom, s * 0.14f, s * 0.07f, 0xFFFFF2B0.toInt())
    }

    /** Brick wall filling the rectangle, for the kitchen's side walls. */
    fun bricks(cv: Canvas, left: Float, top: Float, right: Float, bottom: Float, brick: Float) {
        round(cv, left, top, right, bottom, 0f, 0xFF8E4A30.toInt())
        var y = top; var row = 0
        while (y < bottom) {
            var x = left - (if (row % 2 == 0) 0f else brick)
            var k = 0
            while (x < right) {
                r.set(maxOf(left, x + brick * 0.06f), y + brick * 0.06f, minOf(right, x + brick * 2 - brick * 0.06f), minOf(bottom, y + brick - brick * 0.06f))
                if (r.width() > 0 && r.height() > 0) cv.drawRect(r, c(if ((row + k) % 3 == 0) 0xFFC97A58.toInt() else 0xFFB0603F.toInt()))
                x += brick * 2; k++
            }
            y += brick; row++
        }
    }
}
