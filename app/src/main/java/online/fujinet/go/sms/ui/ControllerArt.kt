package online.fujinet.go.sms.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.min
import online.fujinet.go.sms.core.Machine

/** The Control Pad and the console's buttons, drawn as the desktop app's
 *  Controllers window has them. */
class ControllerArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private fun c(rgb: Int) = 0xFF000000.toInt() or rgb
    private fun solid(rgb: Int): Paint { fill.shader = null; fill.color = c(rgb); return fill }
    private fun stroke(rgb: Int, w: Float): Paint { line.color = c(rgb); line.strokeWidth = w; return line }
    private fun Canvas.round(b: Box, r: Float, p: Paint) = drawRoundRect(b.x, b.y, b.right, b.bottom, r, r, p)

    // A scene's parts are few and stay put: what they are drawn with is made once.
    private val shaders = HashMap<Any, Shader>()
    fun forget() = shaders.clear()
    private fun shaded(b: Box, top: Int, bottom: Int): Paint {
        fill.color = Color.BLACK
        fill.shader = shaders.getOrPut(b to top) { LinearGradient(0f, b.y, 0f, b.bottom, c(top), c(bottom), Shader.TileMode.CLAMP) }
        return fill
    }

    private fun Canvas.label(s: String, b: Box, size: Float, rgb: Int) {
        text.color = c(rgb)
        text.textSize = 100f
        text.textSize = min(size, 100f * b.w / text.measureText(s))
        drawText(s, b.cx, b.cy + text.textSize * 0.36f, text)
    }

    fun body(canvas: Canvas, b: Body, dp: Float) = with(canvas) {
        val x = b.box
        when (b.art) {
            Art.STRIP -> {
                round(x, 7 * dp, solid(0x0B0B0C))
                round(x, 7 * dp, stroke(0x3C3C40, dp))
            }
            Art.PAD -> {
                val r = 20 * dp
                round(x, r, shaded(x, 0x303033, 0x171719))
                round(x, r, stroke(0x0A0A0B, dp))
                drawLine(x.x + r, x.y + 1.5f * dp, x.right - r, x.y + 1.5f * dp, stroke(0x505055, 1.5f * dp))
            }
        }
    }

    // the outline of the cross, for a D-pad with a radius of one
    private val cross = Path().apply {
        val h = 0.323f                                    // half an arm's width
        val e = 0.968f                                    // how far one reaches
        val at = listOf(-h to -e, h to -e, h to -h, e to -h, e to h, h to h, h to e, -h to e, -h to h, -e to h, -e to -h, -h to -h)
        at.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }
    private val arrow = Path().apply { moveTo(0f, -0.76f); lineTo(0.13f, -0.55f); lineTo(-0.13f, -0.55f); close() }
    private val arms = LinearGradient(0f, -0.968f, 0f, 0.968f, c(0x2A2A2D), c(0x151517), Shader.TileMode.CLAMP)

    /** The dish and the cross; [held] is a mask of the player's contacts. */
    fun dpad(canvas: Canvas, b: Box, held: Int, dp: Float) = with(canvas) {
        val r = b.w / 2
        val any = held and 15 != 0
        drawCircle(b.cx, b.cy, r - 1.5f * dp, solid(0x0C0C0D))
        drawCircle(b.cx, b.cy, r - 1.5f * dp, stroke(if (any) ACCENT else 0x2B2B2E, (if (any) 3f else 1.5f) * dp))
        val n = save()
        translate(b.cx, b.cy)
        scale(r * 0.93f, r * 0.93f)
        fill.color = Color.BLACK
        fill.shader = arms
        drawPath(cross, fill)
        drawPath(cross, stroke(0x4A4A4F, 1.2f * dp / r))
        intArrayOf(Machine.UP, Machine.RIGHT, Machine.DOWN, Machine.LEFT).forEach { way ->
            val lit = held shr way and 1 != 0
            if (lit) drawRoundRect(-0.29f, -0.935f, 0.29f, -0.34f, 0.05f, 0.05f, solid(ACCENT))
            drawPath(arrow, solid(if (lit) 0xFFFFFF else 0x777780))
            rotate(90f)
        }
        drawCircle(0f, 0f, 0.22f, solid(0x0C0C0D))
        drawCircle(0f, 0f, 0.075f, solid(0x050505))
        restoreToCount(n)
    }

    /** Buttons 1 and 2, with the mark over them where there is room. */
    fun buttons(canvas: Canvas, p: Part, held: Int, dp: Float) = with(canvas) {
        val (one, two) = buttonBoxes(p.box)
        key(one, "1", held shr Machine.ONE and 1 != 0, dp)
        key(two, "2", held shr Machine.TWO and 1 != 0, dp)
        val room = p.box.y - p.reach.y
        if (room > 24 * dp) {
            text.letterSpacing = 0.18f
            label("SEGA", Box(p.box.x, p.box.y - min(room, 40 * dp), p.box.w, 24 * dp), 15 * dp, 0x8E8E94)
            text.letterSpacing = 0f
        }
    }

    private fun Canvas.key(b: Box, name: String, lit: Boolean, dp: Float) {
        val r = b.w * 0.23f
        val top = b.copy(y = b.y + if (lit) 2 * dp else 0f, h = b.h - 4 * dp)
        round(b.below(4 * dp), r, solid(if (lit) ACCENT_DARK else 0x0A0A0B))
        round(top, r, if (lit) solid(ACCENT) else shaded(top, 0x2E2E32, 0x151517))
        round(top, r, stroke(if (lit) 0xFFFFFF else 0x4A4A4F, (if (lit) 2f else 1f) * dp))
        label(name, top, b.h * 0.42f, if (lit) 0xFFFFFF else 0xE6E6E6)
    }

    /** A button of the console's, or the one that changes the player. */
    fun cap(canvas: Canvas, p: Part, lit: Boolean, dp: Float) = with(canvas) {
        val b = p.box.copy(y = p.box.y + if (lit) 2 * dp else 0f, h = p.box.h - 3 * dp)
        round(p.box.below(3 * dp), 4 * dp, solid(if (lit) ACCENT_DARK else 0x000000))
        val mine = p.kind == Kind.PLAYER                  // the app's, not the console's
        round(b, 4 * dp, if (lit) solid(ACCENT) else if (mine) solid(0x0B0B0C) else shaded(b, 0x3A3A3E, 0x1C1C1F))
        round(b, 4 * dp, stroke(if (lit) 0xFFFFFF else 0x55555B, dp))
        label(p.label, b.inset(4 * dp), min(b.h * 0.5f, 15 * dp), if (lit) 0xFFFFFF else if (mine) 0xFF5A6E else 0xEDEDED)
    }

    /** The key or button a control has, over it. */
    fun tag(canvas: Canvas, x: Float, y: Float, s: String, dp: Float, widest: Float) {
        text.textSize = 11 * dp
        val w = min(text.measureText(s) + 10 * dp, widest)
        fill.shader = null
        fill.color = 0xD0000000.toInt()
        val b = Box(x - w / 2, y - 9 * dp, w, 18 * dp)
        canvas.round(b, 6 * dp, fill)
        canvas.label(s, Box(b.x + 4 * dp, b.y, b.w - 8 * dp, b.h), 11 * dp, 0xFFFFFF)
    }

    private companion object {
        const val ACCENT = 0xE4002B
        const val ACCENT_DARK = 0x890019
    }
}
