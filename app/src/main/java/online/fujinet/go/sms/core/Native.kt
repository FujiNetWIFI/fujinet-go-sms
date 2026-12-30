package online.fujinet.go.sms.core

import android.view.Surface

/**
 * The native side: the Sega Master System with the FujiNet cartridge, the desktop's
 * session layer, the display and the audio device (app/src/main/cpp/jni_bridge.cpp,
 * and smssession.h for what each call means). [create] comes first.
 */
object Native {
    init { System.loadLibrary("sms") }

    // lifecycle (on the session's worker thread)
    external fun create(configDir: String, dataDir: String): Boolean
    external fun start(): Boolean
    external fun restart(): Boolean
    external fun stop()
    external fun isRunning(): Boolean
    external fun lastError(): String
    /** Plays the cartridge file at [path] in a power cycle; "" is CONFIG. */
    external fun insert(path: String): Boolean
    external fun softReset()
    /** Null when these bytes can be a cartridge, else why they cannot. [mapper] is a .cfg's, or "". */
    external fun cartProblem(image: ByteArray, mapper: String): String?

    // the consoles, see [Console]
    external fun consoleName(console: Int): String?
    external fun consoleHas(console: Int): Int
    external fun console(): Int

    // the BIOSes, the FM instruments and, last, a BIOS nobody knows
    external fun biosCount(): Int
    external fun biosName(i: Int): String
    external fun biosTitle(i: Int): String
    external fun biosFile(i: Int): String
    external fun biosConsoles(i: Int): Int
    external fun biosAvailable(i: Int): Boolean
    external fun consoleBios(console: Int): String
    external fun setConsoleBios(console: Int, name: String)
    external fun isBios(path: String): Boolean
    /** A line for the user, "+" before it when something was imported. */
    external fun biosImport(path: String): String

    // picture and sound
    external fun setSurface(surface: Surface?)
    external fun setSurfaceSize(w: Int, h: Int)
    external fun setDisplayOptions(smooth: Boolean, aspect: Boolean)
    external fun setVisible(on: Boolean)
    external fun report(): String
    external fun frameCount(): Long
    /** 268 pixels wide. */
    external fun screenshot(): IntArray?
    external fun setVolume(percent: Int)
    /** Over the volume, and not saved: 0 while the app is out of sight. */
    external fun setGain(gain: Float)

    // settings
    external fun getInt(key: String, def: Int): Int
    external fun setInt(key: String, value: Int)
    external fun getStr(key: String, def: String): String
    external fun setStr(key: String, value: String)
    external fun flush()

    // input
    external fun press(target: Int, down: Boolean)
    /** Everything the screen and a remote hold for a player; see [online.fujinet.go.sms.Hands]. */
    external fun hold(player: Int, mask: Int)
    external fun releaseAll()
    /** Whether a gamepad's left stick is its D-pad too. */
    external fun setAnalog(on: Boolean)
    /** See jni_bridge.cpp and [Controls]. */
    external fun controls(out: IntArray)
    external fun key(keysym: Int, down: Boolean, ctrl: Boolean): Boolean
    external fun keysymFromEvdev(code: Int): Int
    external fun keysymName(keysym: Int): String
    external fun keyReserved(keysym: Int): Boolean

    // bindings
    external fun targetName(target: Int): String?
    external fun bindingKey(target: Int): Int
    external fun bindingButton(target: Int): Int
    external fun bindKey(target: Int, keysym: Int): String
    external fun bindButton(target: Int, button: Int): String
    external fun bindingClear(target: Int)
    external fun bindingsReset()
    external fun padButtonName(button: Int): String

    // gamepads
    external fun padAdded(device: Int, name: String, descriptor: String, mapped: Boolean)
    external fun padRemoved(device: Int)
    external fun padButton(device: Int, button: Int, down: Boolean)
    external fun padAxes(device: Int, axes: FloatArray)
    external fun padsRelease()
    external fun padCount(): Int
    external fun padName(i: Int): String
    external fun padAssign(i: Int, player: Int)
    external fun padAssignment(i: Int): Int
    external fun padPort(i: Int): Int
    external fun padEvent(): String
    external fun captureBegin()
    external fun captureCancel()
    external fun capturePoll(): Int

    /** Bit 0: Reset to CONFIG; bit 1: soft reset. */
    external fun takeSysaction(): Int

    // FujiNet
    external fun fujinetRunning(): Boolean
    external fun fujinetExternal(): Boolean
    external fun fujinetEndpoint(): String
    external fun webUiUrl(): String
    external fun fujinetLog(): String
    external fun fujinetRestart(): Boolean
    external fun fujinetEnded(): Boolean
    external fun validHostPort(text: String): Boolean
}
