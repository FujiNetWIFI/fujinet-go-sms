package online.fujinet.go.sms

import online.fujinet.go.sms.core.Machine
import online.fujinet.go.sms.core.Native

/** The two Control Pads as the screen and a remote hold them: the machine gets the union, so none lets go of another's. Main
 *  thread. */
object Hands {
    enum class From { SCREEN, REMOTE }
    private val held = Array(Machine.PLAYERS) { IntArray(From.entries.size) }
    private val sent = IntArray(Machine.PLAYERS)

    fun hold(from: From, player: Int, mask: Int) {
        held[player][from.ordinal] = mask
        val all = held[player].fold(0) { a, b -> a or b }
        if (all != sent[player]) { sent[player] = all; Native.hold(player, all) }
    }

    fun letGo() {
        for (p in held.indices) { held[p].fill(0); sent[p] = 0 }
        Native.releaseAll()
    }
}
