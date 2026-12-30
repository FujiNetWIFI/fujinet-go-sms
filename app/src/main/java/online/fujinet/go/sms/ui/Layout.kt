package online.fujinet.go.sms.ui

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import online.fujinet.go.sms.core.Machine

/*
 * Where the picture and the touch controls go, for any screen: plain numbers in,
 * plain numbers out, in pixels. The controls are the console's own: a Control Pad
 * (the D-pad in its dish at the left, 1 and 2 at the right) and the buttons of the
 * console's top. Held on its side, a phone has half the pad at each edge.
 */

data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right get() = x + w
    val bottom get() = y + h
    val cx get() = x + w / 2
    val cy get() = y + h / 2
    fun contains(px: Float, py: Float) = px >= x && px < right && py >= y && py < bottom
    fun inset(d: Float) = Box(x + d, y + d, w - 2 * d, h - 2 * d)
    fun top(height: Float) = copy(h = height)
    fun below(height: Float) = Box(x, y + height, w, h - height)
    fun left(width: Float) = copy(w = width)
    fun after(width: Float) = Box(x + width, y, w - width, h)
}

enum class Art { STRIP, PAD }
data class Body(val art: Art, val box: Box)

enum class Kind { DPAD, BUTTONS, SWITCH, PLAYER }

/** Something to touch: drawn in [box], and hit within [reach]. */
data class Part(
    val kind: Kind,
    val box: Box,
    val reach: Box,
    val player: Int = 0,
    /** A [Kind.SWITCH]'s: Pause or Reset. */
    val target: Int = -1,
    val label: String = "",
)

data class Scene(val picture: Box, val bodies: List<Body> = emptyList(), val parts: List<Part> = emptyList()) {
    /** The part under a finger. Where reaches overlap the nearest wins. */
    fun hit(x: Float, y: Float): Int {
        var best = -1
        var bestD = Float.MAX_VALUE
        parts.forEachIndexed { i, p ->
            if (p.reach.contains(x, y)) {
                val dx = max(0f, max(p.box.x - x, x - p.box.right))
                val dy = max(0f, max(p.box.y - y, y - p.box.bottom))
                val d = hypot(dx, dy)
                if (d < bestD) { bestD = d; best = i }
            }
        }
        return best
    }
}

/** The D-pad's contacts for a finger ([dx], [dy]) from its centre: eight
 *  45-degree sectors, nothing within a fifth of the reach. The sector that is
 *  [held] gives way a little late, so a thumb resting between two of them does
 *  not flicker. */
fun dpadBits(dx: Float, dy: Float, radius: Float, held: Int = 0): Int {
    if (hypot(dx, dy) < radius * if (held != 0) 0.16f else 0.2f) return 0
    val clockwise = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble()))
    val was = RING.indexOf(held)
    if (was >= 0 && abs(Math.IEEEremainder(clockwise - was * 45, 360.0)) < 27) return held
    return RING[Math.floorMod(Math.round(clockwise / 45).toInt(), 8)]
}

/** The D-pad's masks, clockwise from straight up. */
val RING = run {
    val u = 1 shl Machine.UP; val d = 1 shl Machine.DOWN; val l = 1 shl Machine.LEFT; val r = 1 shl Machine.RIGHT
    intArrayOf(u, u or r, r, d or r, d, d or l, l, u or l)
}

/** Buttons 1 and 2 in their part's box: two squares, a quarter of one apart. */
fun buttonBoxes(b: Box): Pair<Box, Box> = Box(b.x, b.y, b.h, b.h) to Box(b.right - b.h, b.y, b.h, b.h)

/** What a finger at [x] holds of the two buttons: one, or both where they meet,
 *  so that a thumb laid across holds the two and one rolled sideways changes
 *  between them. As with the D-pad, what is [held] gives way a little late. */
fun buttonBits(x: Float, b: Box, held: Int = 0): Int {
    val one = 1 shl Machine.ONE
    val two = 1 shl Machine.TWO
    val off = (x - b.cx) / b.h                          // in buttons
    val edge = 0.27f + when (held) { 0 -> 0f; one or two -> 0.05f; else -> -0.05f }
    return when { off < -edge -> one; off > edge -> two; else -> one or two }
}

data class LayoutOptions(
    /** 0, 1, or 2 for both, which only a tablet has the room for. */
    val player: Int = 0,
    val controls: Boolean = true,
    /** RESET, RAPID, or null on a console that has neither. */
    val second: String? = "RESET",
    /** The picture's width over its height. */
    val ratio: Float = 4f / 3f,
    val swapSides: Boolean = false,                     // the D-pad at the right
)

object Layout {
    private const val TABLET_DP = 600
    const val BOTH = 2

    /** The largest box in [area] with [ratio]. */
    fun fit(area: Box, ratio: Float): Box {
        val w = min(area.w, area.h * ratio)
        val h = w / ratio
        return Box(area.x + (area.w - w) / 2, area.y + (area.h - h) / 2, w, h)
    }

    /** Two pads fit side by side. */
    fun roomy(w: Float, h: Float, dp: Float) = min(w, h) >= TABLET_DP * dp

    fun compute(w: Float, h: Float, dp: Float, o: LayoutOptions): Scene {
        val all = Box(0f, 0f, w, h)
        if (!o.controls) return Scene(all)
        return Builder(dp, o, roomy(w, h, dp)).run { if (h >= w) portrait(all) else landscape(all) }
    }

    private class Builder(val dp: Float, val o: LayoutOptions, val tablet: Boolean) {
        val bodies = ArrayList<Body>()
        val parts = ArrayList<Part>()
        val both = tablet && o.player == BOTH
        val first = if (both) 0 else o.player.coerceAtMost(1)

        fun portrait(all: Box): Scene {
            val picture = Box(0f, 0f, all.w, min(all.w / o.ratio, max(120 * dp, all.h - 380 * dp)))
            val rest = all.below(picture.h).inset(4 * dp)
            val row = min(52 * dp, rest.h * 0.14f)
            strip(rest.top(row), listOf(PLAYER, RESET, PAUSE))
            val pads = rest.below(row + 6 * dp)
            if (both) pair(pads) else {
                val high = min(pads.h, max(pads.w * 0.62f, 300 * dp))
                pad(Box(pads.x, pads.y + (pads.h - high) / 2, pads.w, high), first)
            }
            return Scene(picture, bodies, parts)
        }

        private fun pair(area: Box) {
            val w = area.w / 2 - 4 * dp
            val h = min(area.h, w * 0.75f)
            pad(Box(area.x, area.bottom - h, w, h), 0)
            pad(Box(area.right - w, area.bottom - h, w, h), 1)
        }

        /** A whole Control Pad. */
        private fun pad(box: Box, player: Int) {
            bodies += Body(Art.PAD, box)
            val inner = box.inset(8 * dp)
            val move = inner.w * 0.53f
            dpad(if (o.swapSides) inner.after(inner.w - move) else inner.left(move), player)
            buttons(if (o.swapSides) inner.left(inner.w - move) else inner.after(move), player)
        }

        fun landscape(all: Box): Scene {
            val menu = 44 * dp                              // the menu button, top right
            val row = min(44 * dp, all.h * 0.12f)
            if (both) {
                val low = min(all.h * 0.4f, 320 * dp)
                val upper = all.top(all.h - low)
                val margin = max((all.w - upper.h * o.ratio) / 2, 100 * dp)
                pair(all.below(upper.h).inset(4 * dp))
                val left = upper.left(margin).inset(6 * dp)
                val right = upper.after(all.w - margin).below(menu).inset(6 * dp)
                strip(left.top(row), listOf(PLAYER, RESET))
                strip(right.top(row), listOf(PAUSE))
                return Scene(fit(Box(margin, 0f, all.w - 2 * margin, upper.h), o.ratio), bodies, parts)
            }
            val margin = max((all.w - all.h * o.ratio) / 2, max(min(all.w * 0.23f, 220 * dp), 126 * dp))
            val picture = fit(Box(margin, 0f, all.w - 2 * margin, all.h), o.ratio).let { if (tablet) it else it.copy(y = 0f) }
            val left = Box(0f, 0f, margin, all.h).inset(4 * dp)
            val right = Box(all.w - margin, 0f, margin, all.h).inset(4 * dp).below(menu)
            strip(left.top(row), listOf(PLAYER, RESET))
            strip(right.top(row), listOf(PAUSE))
            for ((side, moves) in listOf(left to !o.swapSides, right to o.swapSides)) {
                val room = side.below(row + 6 * dp)
                val high = min(room.h, room.w * 1.3f)
                val half = Box(room.x, room.bottom - high, room.w, high)
                bodies += Body(Art.PAD, half)
                if (moves) dpad(half.inset(6 * dp), first) else buttons(half.inset(6 * dp), first)
            }
            return Scene(picture, bodies, parts)
        }

        private fun dpad(area: Box, player: Int) {
            val r = min(min(area.w, area.h) / 2, 130 * dp)
            parts += Part(Kind.DPAD, Box(area.cx - r, area.cy - r, 2 * r, 2 * r), area, player)
        }

        private fun buttons(area: Box, player: Int) {
            val s = min(min((area.w - 4 * dp) / 2.25f, area.h * 0.7f), 110 * dp)
            parts += Part(Kind.BUTTONS, Box(area.cx - s * 1.125f, area.cy - s / 2, s * 2.25f, s), area, player)
        }

        /** The console's top, with those of its buttons that it has. */
        private fun strip(box: Box, wanted: List<Int>) {
            bodies += Body(Art.STRIP, box)
            val all = wanted.filter { it != RESET || o.second != null }
            val each = box.w / all.size
            all.forEachIndexed { i, what ->
                val r = Box(box.x + i * each, box.y, each, box.h)
                val b = r.inset(5 * dp)
                parts += when (what) {
                    PLAYER -> Part(Kind.PLAYER, b, r, label = if (both) "P1 + P2" else "P${first + 1}")
                    RESET -> Part(Kind.SWITCH, b, r, target = Machine.RESET, label = o.second!!)
                    else -> Part(Kind.SWITCH, b, r, target = Machine.PAUSE, label = "PAUSE")
                }
            }
        }
    }

    private const val PLAYER = 0
    private const val RESET = 1
    private const val PAUSE = 2
}
