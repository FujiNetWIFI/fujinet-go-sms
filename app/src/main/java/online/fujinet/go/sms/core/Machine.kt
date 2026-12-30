package online.fujinet.go.sms.core

/** smssession.h's numbers. */
object Machine {
    const val PLAYERS = 2
    const val WIDTH = 268                               // by 224 lines, or 240 on a PAL console

    // a joypad's contacts
    const val UP = 0
    const val DOWN = 1
    const val LEFT = 2
    const val RIGHT = 3
    const val ONE = 4
    const val TWO = 5
    const val PER_PLAYER = 6

    // the targets that keys and gamepad buttons are given to
    const val PAUSE = 12
    const val RESET = 13                                // Rapid on the Japanese console
    const val RESET_CONFIG = 14
    const val SOFT_RESET = 15
    const val DEBUG_TARGET = 16                         // the desktop's debugger
    const val TARGETS = 17
    fun target(player: Int, action: Int) = player * PER_PLAYER + action
}

/** One of the six consoles. */
class Console(val index: Int) {
    val name = Native.consoleName(index).orEmpty()
    private val has = Native.consoleHas(index)
    val pal = has and 1 != 0
    val biosSocket = has and 2 != 0
    /** What its second button says, or null where it has only Pause. */
    val second = if (has and 4 == 0) null else if (has and 8 != 0) "RAPID" else "RESET"
    /** FM sound as an extra: the Mark III's Sound Unit. */
    val fmUnit = has and 16 != 0

    /** The picture's width over its height, on a television or with square pixels. */
    fun ratio(tv: Boolean): Float {
        val square = Machine.WIDTH / if (pal) 240f else 224f
        return if (!tv) square else square * if (pal) 1.3862f else 8f / 7f
    }

    companion object {
        val all by lazy { generateSequence(0) { it + 1 }.takeWhile { Native.consoleName(it) != null }.map(::Console).toList() }
        fun running() = all[Native.console().coerceIn(all.indices)]
    }
}

/** What [Native.controls] fills in. */
class Controls {
    val v = IntArray(7)
    fun look() = apply { Native.controls(v) }

    fun pad(player: Int) = v[player]
    /** Pause or Reset, by its target. */
    fun switch(target: Int) = v[2] shr (target - Machine.PAUSE) and 1 != 0
    val padGeneration get() = v[3]
    val running get() = v[4] != 0
    /** The running image's, however it was booted; 0 for CONFIG. */
    val crc get() = v[5]
    /** 1 up, 0 down, -1 not running. */
    val link get() = v[6]
}
