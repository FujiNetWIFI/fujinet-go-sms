package online.fujinet.go.sms.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import online.fujinet.go.sms.Hands
import online.fujinet.go.sms.core.Controls
import online.fujinet.go.sms.core.Machine
import online.fujinet.go.sms.core.Native

/**
 * The touch controls. A plain View, not Compose: touches come here unbuffered,
 * straight from the event to the machine, and any number of fingers each hold
 * their own part.
 *
 * It also shows what every other source holds (a gamepad, a keyboard), as the
 * desktop's Controllers window does.
 */
@SuppressLint("ViewConstructor")
class ControlsView(context: Context) : View(context), Choreographer.FrameCallback {
    private val art = ControllerArt()
    private val dp = resources.displayMetrics.density

    var scene = Scene(Box(0f, 0f, 0f, 0f))
        set(value) { if (field != value) { releaseAll(); art.forget(); field = value; invalidate() } }
    var haptics = true
    var showBindings = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var onPlayer: () -> Unit = {}

    private class Hold(val part: Part) { var bits = 0 }
    private val holds = HashMap<Int, Hold>()

    private var now = Controls()
    private var next = Controls()

    init { contentDescription = "Controllers" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); Choreographer.getInstance().postFrameCallback(this) }
    override fun onDetachedFromWindow() {
        releaseAll()
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        Choreographer.getInstance().postFrameCallback(this)
        if (scene.parts.isEmpty()) return
        next.look()
        if (!next.v.contentEquals(now.v)) {
            now = next.also { next = now }
            invalidate()
        }
    }

    // ---- touch ---------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { releaseAll(); requestUnbufferedDispatch(e) }
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until e.pointerCount) holds[e.getPointerId(i)]?.let { move(it, e.getX(i), e.getY(i)) }
            // where a finger lifts is not a movement: it rolls as it goes
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                holds.remove(e.getPointerId(e.actionIndex))?.let { up(it, true) }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        val p = scene.parts.getOrNull(scene.hit(x, y)) ?: return
        // a second finger on the same D-pad changes nothing
        if (p.kind == Kind.DPAD && holds.values.any { it.part === p }) return
        val h = Hold(p)
        holds[id] = h
        when (p.kind) {
            Kind.DPAD, Kind.BUTTONS -> move(h, x, y)
            Kind.SWITCH -> { Native.press(p.target, true); buzz() }
            Kind.PLAYER -> buzz()
        }
        invalidate()
    }

    /** A finger stays with the part it came down on, and slides over the whole of it. */
    private fun move(h: Hold, x: Float, y: Float) {
        val b = h.part.box
        val bits = when (h.part.kind) {
            Kind.DPAD -> dpadBits(x - b.cx, y - b.cy, b.w / 2, h.bits)
            Kind.BUTTONS -> buttonBits(x, b, h.bits)
            else -> return
        }
        if (bits == h.bits) return
        val more = if (h.part.kind == Kind.DPAD) h.bits == 0 else bits and h.bits.inv() != 0
        h.bits = bits
        send(h.part.player)
        if (more) buzz()
    }

    private fun up(h: Hold, lifted: Boolean) {
        val p = h.part
        when (p.kind) {
            Kind.DPAD, Kind.BUTTONS -> send(p.player)
            Kind.SWITCH -> if (holds.values.none { it.part === p }) Native.press(p.target, false)
            Kind.PLAYER -> if (lifted) onPlayer()
        }
        invalidate()
    }

    /** Every finger's part of a player's pad at once. */
    private fun send(player: Int) = Hands.hold(Hands.From.SCREEN, player,
        holds.values.fold(0) { all, h -> if (h.part.player == player) all or h.bits else all })

    fun releaseAll() {
        val all = holds.values.toList()
        holds.clear()
        all.forEach { up(it, false) }
    }

    private fun buzz() {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // ---- drawing ----------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        for (b in scene.bodies) art.body(canvas, b, dp)
        for (p in scene.parts) when (p.kind) {
            Kind.DPAD -> art.dpad(canvas, p.box, now.pad(p.player), dp)
            Kind.BUTTONS -> art.buttons(canvas, p, now.pad(p.player), dp)
            Kind.SWITCH -> art.cap(canvas, p, now.switch(p.target), dp)
            Kind.PLAYER -> art.cap(canvas, p, holds.values.any { it.part === p }, dp)
        }
        if (showBindings) scene.parts.forEach { tags(canvas, it) }
    }

    private fun tags(canvas: Canvas, p: Part) {
        fun tag(target: Int, x: Float, y: Float, widest: Float) {
            val key = Native.bindingKey(target)
            val button = Native.bindingButton(target)
            val names = listOfNotNull(
                if (key != 0) Native.keysymName(key).replace("Keypad ", "KP ") else null,
                if (button >= 0) Native.padButtonName(button) else null)
            if (names.isNotEmpty()) art.tag(canvas, x, y, names.joinToString(" / "), dp, widest)
        }
        fun mine(action: Int) = Machine.target(p.player, action)
        val b = p.box
        when (p.kind) {
            Kind.DPAD -> {
                tag(mine(Machine.UP), b.cx, b.y + 12 * dp, b.w)
                tag(mine(Machine.DOWN), b.cx, b.bottom - 12 * dp, b.w)
                tag(mine(Machine.LEFT), b.x + b.w * 0.2f, b.cy, b.w * 0.4f)
                tag(mine(Machine.RIGHT), b.right - b.w * 0.2f, b.cy, b.w * 0.4f)
            }
            Kind.BUTTONS -> buttonBoxes(b).toList().forEachIndexed { i, k ->
                tag(mine(Machine.ONE + i), k.cx, k.bottom - 12 * dp, k.w)
            }
            Kind.SWITCH -> tag(p.target, b.cx, b.bottom - 4 * dp, b.w)
            Kind.PLAYER -> Unit
        }
    }
}
