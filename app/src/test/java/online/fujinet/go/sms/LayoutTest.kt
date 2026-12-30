package online.fujinet.go.sms

import online.fujinet.go.sms.core.Machine
import online.fujinet.go.sms.ui.Box
import online.fujinet.go.sms.ui.Kind
import online.fujinet.go.sms.ui.Layout
import online.fujinet.go.sms.ui.LayoutOptions
import online.fujinet.go.sms.ui.RING
import online.fujinet.go.sms.ui.Scene
import online.fujinet.go.sms.ui.buttonBits
import online.fujinet.go.sms.ui.buttonBoxes
import online.fujinet.go.sms.ui.dpadBits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTest {
    private data class Device(val name: String, val w: Float, val h: Float, val dp: Float)
    private val devices = listOf(
        Device("phone", 1080f, 2140f, 2.625f), Device("phone on its side", 2300f, 1080f, 2.625f),
        Device("small phone", 720f, 1180f, 2f), Device("small phone on its side", 1280f, 670f, 2f),
        Device("cover screen", 1056f, 900f, 2.6f), Device("tablet", 1600f, 2400f, 2f),
        Device("tablet on its side", 2560f, 1500f, 2f), Device("split screen", 1080f, 1000f, 2.625f),
    )
    private fun roomy(d: Device) = Layout.roomy(d.w, d.h, d.dp)
    private fun all(test: (String, Device, LayoutOptions, Scene) -> Unit) {
        for (d in devices) for (player in 0..2) for (second in listOf("RESET", "RAPID", null))
            for (ratio in listOf(1.196f, 1.367f, 1.548f)) for (swap in listOf(true, false)) {
                val o = LayoutOptions(player, true, second, ratio, swap)
                test("${d.name} $o", d, o, Layout.compute(d.w, d.h, d.dp, o))
            }
    }
    private fun Box.inside(o: Box) = x >= o.x - 1 && y >= o.y - 1 && right <= o.right + 1 && bottom <= o.bottom + 1
    private fun Box.meets(o: Box) = x < o.right - 1 && o.x < right - 1 && y < o.bottom - 1 && o.y < bottom - 1

    @Test fun everythingIsOnTheScreenAndApart() = all { name, d, _, s ->
        val screen = Box(0f, 0f, d.w, d.h)
        assertTrue(name, s.picture.inside(screen) && s.picture.w > 0)
        val menu = Box(d.w - 44 * d.dp, 0f, 44 * d.dp, 44 * d.dp)
        for (b in s.bodies) assertTrue("$name $b", b.box.inside(screen) && !b.box.meets(s.picture))
        for (p in s.parts) {
            assertTrue("$name $p", p.box.inside(screen) && p.box.w > 0 && p.box.h > 0 && p.box.inside(p.reach))
            assertTrue("$name $p on the picture", !p.reach.meets(s.picture))
            if (d.w > d.h) assertTrue("$name $p under the menu button", !p.reach.meets(menu))
        }
        for ((i, a) in s.parts.withIndex()) for (b in s.parts.drop(i + 1)) assertTrue("$name $a $b", !a.reach.meets(b.reach))
    }

    @Test fun everyControlIsThereAndAnswers() = all { name, d, o, s ->
        val players = if (o.player == Layout.BOTH) if (roomy(d)) listOf(0, 1) else listOf(1) else listOf(o.player)
        for (kind in listOf(Kind.DPAD, Kind.BUTTONS)) assertEquals(name, players, s.parts.filter { it.kind == kind }.map { it.player })
        val switches = s.parts.filter { it.kind == Kind.SWITCH }.associate { it.target to it.label }
        assertEquals(name, "PAUSE", switches[Machine.PAUSE])
        assertEquals(name, o.second, switches[Machine.RESET])
        assertEquals(name, 1, s.parts.count { it.kind == Kind.PLAYER })
        s.parts.forEachIndexed { i, p -> assertEquals("$name ${p.label}", i, s.hit(p.box.cx, p.box.cy)) }
    }

    @Test fun fingersFit() = all { name, d, _, s ->
        for (p in s.parts) {
            val (w, h) = when (p.kind) { Kind.DPAD -> 100 to 100; Kind.BUTTONS -> 100 to 46; else -> 40 to 34 }
            assertTrue("$name $p", p.box.w >= (w - 10) * d.dp && p.reach.w >= w * d.dp && p.reach.h >= h * d.dp)
        }
    }

    @Test fun withoutControlsThePictureHasItAll() {
        val s = Layout.compute(1920f, 1080f, 2f, LayoutOptions(controls = false))
        assertEquals(Box(0f, 0f, 1920f, 1080f), s.picture)
        assertTrue(s.parts.isEmpty())
    }

    @Test fun theDpadHasEightWays() {
        val u = 1 shl Machine.UP; val d = 1 shl Machine.DOWN; val l = 1 shl Machine.LEFT; val r = 1 shl Machine.RIGHT
        assertEquals(0, dpadBits(5f, 5f, 100f))
        assertEquals(u, dpadBits(10f, -90f, 100f))
        assertEquals(u or r, dpadBits(70f, -70f, 100f))
        assertEquals(r, dpadBits(400f, 20f, 100f))
        assertEquals(d or r, dpadBits(60f, 70f, 100f))
        assertEquals(d, dpadBits(0f, 50f, 100f))
        assertEquals(d or l, dpadBits(-70f, 70f, 100f))
        assertEquals(l, dpadBits(-50f, 0f, 100f))
        assertEquals(u or l, dpadBits(-70f, -60f, 100f))
    }

    @Test fun slidingRoundTheDpadGoesThroughAllEightAndNeverLetsGo() {
        var held = 0
        val seen = ArrayList<Int>()
        for (deg in 0..360) {
            val a = Math.toRadians(deg.toDouble())
            held = dpadBits((Math.sin(a) * 70).toFloat(), (-Math.cos(a) * 70).toFloat(), 100f, held)
            if (seen.lastOrNull() != held) seen += held
        }
        assertEquals(RING.toList() + RING[0], seen)
    }

    @Test fun aThumbBetweenTwoWaysDoesNotFlicker() {
        fun at(deg: Double, held: Int) = Math.toRadians(deg).let { dpadBits((Math.sin(it) * 70).toFloat(), (-Math.cos(it) * 70).toFloat(), 100f, held) }
        var held = at(20.0, 0)
        val first = held
        for (i in 0..50) { held = at(22.5 + if (i % 2 == 0) 3 else -3, held); assertEquals(first, held) }
    }

    @Test fun oneThumbHoldsBothButtons() {
        val b = Box(100f, 50f, 225f, 100f)
        val one = 1 shl Machine.ONE; val two = 1 shl Machine.TWO
        val (first, second) = buttonBoxes(b)
        assertEquals(one, buttonBits(first.cx, b))
        assertEquals(two, buttonBits(second.cx, b))
        assertEquals(one or two, buttonBits(b.cx, b))
        // rolled across: 1, both, 2, and never neither
        var held = 0
        val seen = ArrayList<Int>()
        for (x in 0..400) { held = buttonBits(x.toFloat(), b, held); if (seen.lastOrNull() != held) seen += held }
        assertEquals(listOf(one, one or two, two), seen)
        // resting on the line between them
        val line = b.cx - 27f
        held = buttonBits(line - 1, b)
        val was = held
        for (i in 0..50) { held = buttonBits(line + if (i % 2 == 0) 3 else -3, b, held); assertEquals(was, held) }
    }
}
