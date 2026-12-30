package online.fujinet.go.sms

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MediaTest {
    @get:Rule val tmp = TemporaryFolder()
    private var mapper = ""
    private val problem = { b: ByteArray, m: String -> mapper = m; if (b.size <= 65536) null else "too big" }
    private fun cart(fill: Int, size: Int = 32768) = ByteArray(size) { fill.toByte() }
    private fun zip(vararg files: Pair<String, ByteArray>): File = tmp.newFile("Game (World).zip").also { f ->
        ZipOutputStream(f.outputStream()).use { z -> for ((n, b) in files) { z.putNextEntry(ZipEntry(n)); z.write(b) } }
    }

    @Test fun aPlainFile() {
        val c = Media.cartIn(tmp.newFile("game.SG").apply { writeBytes(cart(1)) }, problem)
        assertEquals("game.sg", c.name)
        assertArrayEquals(cart(1), c.image)
        assertNull(c.config)
        assertEquals("game.sms", Media.cartIn(tmp.newFile("game.dat").apply { writeBytes(cart(1)) }, problem).name)
    }

    @Test fun theCartridgeInAZip() {
        val c = Media.cartIn(zip("readme.txt" to cart(9, 3000), "a/game.sms" to cart(2)), problem)
        assertEquals("Game (World).sms", c.name)
        assertArrayEquals(cart(2), c.image)
        assertEquals("", mapper)
    }

    @Test fun itsConfigComesAlong() {
        val config = "# odd one\nmapper=codemasters\n".toByteArray()
        val kept = Media.keepCart(zip("game.cfg" to config, "game.sg" to cart(3)), tmp.newFolder("carts"), problem)
        assertEquals("codemasters", mapper)
        assertEquals("Game (World).sg", kept.name)
        val beside = File(kept.parentFile, "Game (World).cfg")
        assertArrayEquals(config, beside.readBytes())
        // the same game without one does not keep the old one's
        Media.keepCart(File(tmp.root, "Game (World).sg").apply { writeBytes(cart(3)) }, kept.parentFile!!, problem)
        assertTrue(!beside.exists())
        // and beside a plain file
        File(tmp.root, "Game (World).cfg").writeBytes(config)
        assertArrayEquals(config, Media.cartIn(File(tmp.root, "Game (World).sg"), problem).config)
    }

    @Test fun anOddOneWhenThereIsNoOther() =
        assertArrayEquals(cart(4), Media.cartIn(zip("big.sms" to cart(5, 70000), "odd" to cart(4)), problem).image)

    @Test fun whatIsNotOne() {
        assertThrows(IllegalStateException::class.java) { Media.cartIn(zip("tiny.sms" to cart(1, 100)), problem) }
        for ((name, size) in listOf("big.sms" to 70000, "huge.sms" to Media.MAX_CART + 1, "empty.sms" to 0))
            assertThrows(IllegalStateException::class.java) { Media.cartIn(tmp.newFile(name).apply { writeBytes(cart(1, size)) }, problem) }
    }

    @Test fun namesAreSafe() {
        assertEquals("passwd", Media.safeName("../../etc/passwd"))
        assertEquals("a_b", Media.safeName("a:b"))
        assertEquals("file", Media.safeName(".."))
    }
}
