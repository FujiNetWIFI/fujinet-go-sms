package online.fujinet.go.sms

import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.cos
import kotlin.math.sin
import online.fujinet.go.sms.core.Controls
import online.fujinet.go.sms.core.Machine
import online.fujinet.go.sms.core.Native
import online.fujinet.go.sms.ui.ControlsView
import online.fujinet.go.sms.ui.Kind
import online.fujinet.go.sms.ui.Part
import online.fujinet.go.sms.ui.RING
import online.fujinet.go.sms.ui.buttonBoxes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fingers and keys, all the way to the machine. */
@RunWith(AndroidJUnit4::class)
class MachineTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: ControlsView
    // a TV has no touch controls, whatever it says about its screen
    private val touch = !inst.targetContext.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    private var player = 0

    @Before fun start() {
        inst.runOnMainSync { player = Prefs.player; Prefs.player = 0; Prefs.controls.on = true }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("running") { Session.state.value == Session.State.RUNNING }
        Session.resetToConfig()
        waitFor("CONFIG") { state().run { running && crc == 0 } }
        SystemClock.sleep(500)
        if (touch) waitFor("a controls view") {
            var found: ControlsView? = null
            scenario.onActivity { found = find(it.window.decorView) }
            found?.let { view = it }
            found != null && found!!.scene.parts.isNotEmpty()
        }
    }

    @After fun end() {
        inst.runOnMainSync { Prefs.player = player }
        scenario.close()
    }

    private fun find(v: View): ControlsView? = when (v) {
        is ControlsView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    private fun waitFor(what: String, ok: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 20_000
        while (!ok()) { assertTrue("no $what", SystemClock.uptimeMillis() < end); SystemClock.sleep(20) }
    }

    private fun state() = Controls().look()

    private fun part(kind: Kind, n: Int = 0) = view.scene.parts.filter { it.kind == kind }[n]
    private fun held(p: Int = 0) = state().pad(p)

    // ---- fingers ----
    private val fingers = sortedMapOf<Int, Pair<Float, Float>>()
    private var downAt = 0L

    private fun send(action: Int) {
        val ids = fingers.keys.toList()
        val at = IntArray(2)
        inst.runOnMainSync { view.getLocationOnScreen(at) }
        val props = ids.map { PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
        val coords = ids.map { i -> PointerCoords().apply { x = fingers[i]!!.first + at[0]; y = fingers[i]!!.second + at[1]; pressure = 1f; size = 1f } }.toTypedArray()
        val e = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0,
            android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
        inst.sendPointerSync(e)
        e.recycle()
    }
    private fun index(id: Int) = fingers.keys.indexOf(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
    private fun down(id: Int, x: Float, y: Float) {
        if (fingers.isEmpty()) downAt = SystemClock.uptimeMillis()
        fingers[id] = x to y
        send(if (fingers.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or index(id))
    }
    private fun move(id: Int, x: Float, y: Float) { fingers[id] = x to y; send(MotionEvent.ACTION_MOVE) }
    private fun up(id: Int) {
        send(if (fingers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or index(id))
        fingers.remove(id)
    }

    private fun bit(action: Int) = 1 shl action

    @Test fun roundTheDpadWithoutLifting() {
        assumeTrue(touch)
        val b = part(Kind.DPAD).box
        fun at(deg: Double) = Math.toRadians(deg).let { b.cx + (sin(it) * b.w * 0.35f).toFloat() to b.cy - (cos(it) * b.h * 0.35f).toFloat() }
        down(0, at(0.0).first, at(0.0).second)
        val seen = arrayListOf(held())
        for (deg in 0..360 step 5) {
            at(deg.toDouble()).let { (x, y) -> move(0, x, y) }
            if (held() != seen.last()) seen += held()
        }
        assertEquals("all eight, and nothing between them", RING.toList() + RING[0], seen)
        move(0, b.cx, b.cy)
        assertEquals("the middle", 0, held())
        up(0)
    }

    @Test fun oneThumbHoldsBothButtonsWhileTheOtherSteers() {
        assumeTrue(touch)
        val pad = part(Kind.DPAD).box
        val buttons = part(Kind.BUTTONS).box
        val (one, two) = buttonBoxes(buttons)
        val right = bit(Machine.RIGHT)
        down(0, pad.cx + pad.w * 0.35f, pad.cy)
        assertEquals(right, held())
        down(1, one.cx, one.cy)
        assertEquals(right or bit(Machine.ONE), held())
        move(1, buttons.cx, buttons.cy)
        assertEquals(right or bit(Machine.ONE) or bit(Machine.TWO), held())
        move(0, pad.cx - pad.w * 0.3f, pad.cy - pad.h * 0.3f)              // slides round: the buttons stay
        assertEquals(bit(Machine.LEFT) or bit(Machine.UP) or bit(Machine.ONE) or bit(Machine.TWO), held())
        move(1, two.cx, two.cy)
        assertEquals(bit(Machine.LEFT) or bit(Machine.UP) or bit(Machine.TWO), held())
        up(0)
        assertEquals(bit(Machine.TWO), held())
        up(1)
        assertEquals(0, held())
    }

    @Test fun twoFingersOnTheButtons() {
        assumeTrue(touch)
        val (one, two) = buttonBoxes(part(Kind.BUTTONS).box)
        down(0, one.cx, one.cy)
        down(1, two.cx, two.cy)
        assertEquals(bit(Machine.ONE) or bit(Machine.TWO), held())
        up(0)
        assertEquals(bit(Machine.TWO), held())
        up(1)
        assertEquals(0, held())
    }

    @Test fun bothPlayers() {
        assumeTrue(touch)
        for (p in 0..1) {
            inst.runOnMainSync { Prefs.player = p }
            waitFor("player $p") { view.scene.parts.any { it.kind == Kind.BUTTONS && it.player == p } }
            val b = buttonBoxes(part(Kind.BUTTONS).box).first
            down(0, b.cx, b.cy)
            assertEquals(bit(Machine.ONE), held(p))
            assertEquals(0, held(1 - p))
            up(0)
        }
    }

    @Test fun theConsolesButtons() {
        assumeTrue(touch)
        for (p in view.scene.parts.filter { it.kind == Kind.SWITCH }) {
            down(0, p.box.cx, p.box.cy)
            assertTrue(p.label, state().switch(p.target))
            up(0)
            waitFor("${p.label} let go") { !state().switch(p.target) }
        }
    }

    @Test fun aKeyboard() {
        fun key(action: Int, code: Int) = inst.sendKeySync(KeyEvent(action, code))
        for ((code, want) in listOf(KeyEvent.KEYCODE_DPAD_LEFT to (0 to Machine.LEFT), KeyEvent.KEYCODE_Z to (0 to Machine.ONE),
            KeyEvent.KEYCODE_X to (0 to Machine.TWO), KeyEvent.KEYCODE_I to (1 to Machine.UP), KeyEvent.KEYCODE_N to (1 to Machine.ONE))) {
            key(KeyEvent.ACTION_DOWN, code)
            waitFor("$want") { held(want.first) == bit(want.second) && held(1 - want.first) == 0 }
            key(KeyEvent.ACTION_UP, code)
            waitFor("nothing held") { held(want.first) == 0 }
        }
    }

    @Test fun everyConsoleRuns() {
        val was = Native.getInt("console", 0)
        try {
            for (c in online.fujinet.go.sms.core.Console.all) {
                Native.setInt("console", c.index)
                Session.restart()
                waitFor(c.name) { Native.console() == c.index && Session.state.value == Session.State.RUNNING }
                val from = Native.frameCount()
                val t = SystemClock.uptimeMillis()
                waitFor("${c.name}'s frames") { Native.frameCount() >= from + 60 }
                assertEquals(c.name, if (c.pal) 240 else 224, Native.screenshot()!!.size / Machine.WIDTH)
                inst.waitForIdleSync()
                if (touch) waitFor("${c.name}'s buttons") {
                    view.scene.parts.filter { it.kind == Kind.SWITCH }.map(Part::label).toSet() == setOfNotNull("PAUSE", c.second)
                }
                assertTrue("${c.name} took ${SystemClock.uptimeMillis() - t} ms", SystemClock.uptimeMillis() - t < 8000)
            }
        } finally { Native.setInt("console", was); Session.restart(); Native.flush() }
    }

    /** A cartridge that silences the PSG and holds one note of the YM2413's own-patch voice. */
    private fun fmNote(): ByteArray {
        val code = ArrayList<Int>()
        fun out(port: Int, v: Int) { code += listOf(0x3E, v, 0xD3, port, 0x06, 40, 0x10, 0xFE) }     // and a wait
        code += listOf(0xF3, 0xED, 0x56, 0x31, 0xF0, 0xDF)                                           // di; im 1; ld sp
        for (v in listOf(0x9F, 0xBF, 0xDF, 0xFF)) out(0x7F, v)
        out(0xF2, 1)
        for ((r, v) in listOf(0 to 0x21, 1 to 0x21, 2 to 0x1A, 3 to 0, 4 to 0xF0, 5 to 0xF0, 6 to 0x0F, 7 to 0x0F,
            0x30 to 0, 0x10 to 0x80, 0x20 to 0x18)) { out(0xF0, r); out(0xF1, v) }
        code += listOf(0x18, 0xFE)
        return ByteArray(0x8000) { code.getOrElse(it) { 0 }.toByte() }
    }

    @Test fun fmSound() {
        val console = Native.getInt("console", 0)
        val unit = Native.getInt("fm_unit", 1)
        val cart = java.io.File(inst.targetContext.cacheDir, "fmnote.sms").apply { writeBytes(fmNote()) }
        fun level(name: String, unit: Int): Float {
            Native.setInt("console", online.fujinet.go.sms.core.Console.all.first { it.name == name }.index)
            Native.setInt("fm_unit", unit)
            Session.run { Session.insertNow(cart.path) }
            Session.restart()
            SystemClock.sleep(500)
            waitFor(name) { Session.state.value == Session.State.RUNNING && Native.frameCount() > 60 }
            Native.report()
            SystemClock.sleep(700)
            return Regex("level=([0-9.]+)").find(Native.report())!!.groupValues[1].toFloat()
        }
        val names = online.fujinet.go.sms.core.Console.all.map { it.name }
        val mark3 = names.first { "Mark III" in it }
        val japan = names.first { "Japan" in it }
        try {
            val with = level(mark3, 1); val without = level(mark3, 0); val built = level(japan, 0)
            val said = "FM level: $mark3 with the unit $with, without $without; $japan $built"
            inst.sendStatus(0, android.os.Bundle().apply { putString("stream", "\n$said\n") })
            assertTrue(said, with > 0.02f && without < 0.005f && built > 0.02f)
        } finally {
            Native.setInt("console", console); Native.setInt("fm_unit", unit)
            Session.resetToConfig(); Session.restart(); Native.flush()
        }
    }

    @Test fun leavingLetsGo() {
        assumeTrue(touch)
        val pad = part(Kind.DPAD).box
        down(0, pad.cx, pad.y + 10)
        assertEquals(bit(Machine.UP), held())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        waitFor("the D-pad let go") { held() == 0 }
        assertTrue("the machine goes on", Native.isRunning())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        fingers.clear()
    }
}
