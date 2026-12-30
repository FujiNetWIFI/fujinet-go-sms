package online.fujinet.go.sms

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.WorkerThread
import java.io.File
import java.util.zip.ZipInputStream
import online.fujinet.go.sms.core.Native

/** Files the user picks: copied in, then used from there. */
object Media {
    private const val MAX = 64L * 1024 * 1024
    const val MAX_CART = 1024 * 1024 + 512              // the cartridge's memory, and a copier's header
    private const val MIN_CART = 1024
    private val EXTENSIONS = listOf("sms", "sg", "bin", "rom")

    class Cart(val name: String, val image: ByteArray, val config: ByteArray?)

    private fun cartFolder(context: Context) = File(context.filesDir, "sms/carts").apply { mkdirs() }
    private fun config(cart: File) = File(cart.parentFile, cart.nameWithoutExtension + ".cfg")

    /** Cartridges opened before, newest first. */
    fun carts(context: Context): List<File> =
        cartFolder(context).listFiles()?.filter { it.isFile && it.extension != "cfg" }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun remove(cart: File) { cart.delete(); config(cart).delete() }

    fun openFile(context: Context, file: File) = play(keepCart(file, cartFolder(context)))

    /** Takes in a BIOS, or plays a cartridge. Either may be in a zip. */
    @WorkerThread
    fun open(context: Context, uri: Uri) = withCopy(context, uri) { copy ->
        val said = importBioses(copy, unknown = false)
        if (said != null) { Session.say(said); Session.restartNow() }
        else play(keepCart(copy, cartFolder(context)))
    }

    /** The BIOS page's: several files, and one that nobody knows is taken too. */
    @WorkerThread
    fun openBios(context: Context, uris: List<Uri>) {
        var got: String? = null
        var not = ""
        for (uri in uris) withCopy(context, uri) { copy ->
            importBioses(copy, unknown = true)?.let { got = it } ?: run { not = "${copy.name} is not a Master System BIOS or FM instrument file" }
        }
        Session.say(got ?: not)
        if (got != null) Session.restartNow()
    }

    /** What was imported, for the user, or null. A zip can hold several, such as
     *  MAME's; from one only those that are known. */
    private fun importBioses(file: File, unknown: Boolean): String? {
        fun one(f: File) = Native.biosImport(f.path).takeIf { it.startsWith("+") }?.drop(1)
        if (!isZip(file)) return if (unknown || Native.isBios(file.path)) one(file) else null
        val part = File(file.parentFile, "bios.part")
        val said = ArrayList<String>()
        for ((_, image) in zipped(file)) {
            part.writeBytes(image)
            if (Native.isBios(part.path)) one(part)?.let(said::add)
        }
        part.delete()
        return if (said.size > 1) "${said.size} BIOS files were imported" else said.firstOrNull()
    }

    /** Where files may be put from outside, for a device without a file picker. */
    fun dropFolder(context: Context): File? = context.getExternalFilesDir(null)

    /** Takes in what is in the drop folder: BIOSes, and cartridges for the list or the SD. */
    @WorkerThread
    fun importLeft(context: Context, toSd: Boolean = false): Boolean {
        val folder = if (toSd) sdFolder(context) else cartFolder(context)
        val files = dropFolder(context)?.listFiles()?.filter { it.isFile }.orEmpty()
        var bios: String? = null
        var carts = 0
        for (file in files.filter { it.extension.lowercase() != "cfg" }) {
            val said = importBioses(file, unknown = false)
            if (said != null) bios = said
            else if (runCatching { keepCart(file, folder) }.isSuccess) carts++
            else continue
            remove(file)                                // the app has its own copy now
        }
        if (bios != null) { Session.say(bios); Session.restartNow() }
        else if (carts > 0) { Session.say("$carts found: " + if (toSd) "on the SD host, for CONFIG to boot" else "under Cartridges"); Session.changed() }
        return bios != null || carts > 0
    }

    @WorkerThread
    fun play(cart: File) {
        cart.setLastModified(System.currentTimeMillis())
        Session.insertNow(cart.path)
    }

    /** Copies the cartridge that [file] is, or holds, into [folder], with its
     *  .cfg, which names the mapper for one that the cartridge does not know. */
    fun keepCart(file: File, folder: File, problem: (ByteArray, String) -> String? = Native::cartProblem): File {
        val cart = cartIn(file, problem)
        val kept = File(folder, safeName(cart.name)).apply { writeBytes(cart.image) }
        if (cart.config != null) config(kept).writeBytes(cart.config) else config(kept).delete()
        return kept
    }

    private fun mapper(config: ByteArray?) =
        config?.let { Regex("""mapper=(\S+)""").find(String(it, Charsets.ISO_8859_1))?.groupValues?.get(1) }.orEmpty()

    /** What the cartridge cannot run is refused here, before it is played. From
     *  a zip: the first file named like a cartridge, or else the first that
     *  could be one. */
    fun cartIn(file: File, problem: (ByteArray, String) -> String?): Cart {
        fun named(stem: String, extension: String) = "$stem." + extension.lowercase().let { if (it in EXTENSIONS) it else "sms" }
        if (!isZip(file)) {
            check(file.length() in MIN_CART..MAX_CART) { "${file.name} is not a Master System cartridge" }
            val config = config(file).takeIf { it.isFile && it.length() < 65536 }?.readBytes()
            val image = file.readBytes()
            problem(image, mapper(config))?.let { error("${file.name}: $it") }
            return Cart(named(file.nameWithoutExtension, file.extension), image, config)
        }
        val all = zipped(file)
        val config = all.firstOrNull { it.first.substringAfterLast('.').lowercase() == "cfg" }?.second
        val could = all.filter { it.second.size >= MIN_CART && problem(it.second, mapper(config)) == null }
        val (name, image) = could.firstOrNull { it.first.substringAfterLast('.').lowercase() in EXTENSIONS } ?: could.firstOrNull()
            ?: error("There is no Master System cartridge in ${file.name}")
        return Cart(named(file.nameWithoutExtension, name.substringAfterLast('.', "")), image, config)
    }

    private fun isZip(file: File) = file.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }

    /** What a zip holds, but for what is too big to be a cartridge. */
    private fun zipped(file: File): List<Pair<String, ByteArray>> = buildList {
        ZipInputStream(file.inputStream()).use { entries ->
            while (size < 100) {
                val entry = entries.nextEntry ?: break
                if (!entry.isDirectory) entries.readAtMost(MAX_CART)?.let { add(entry.name to it) }
            }
        }
    }

    private fun ZipInputStream.readAtMost(max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buffer, 0, n)
        }
    }

    private fun sdFolder(context: Context) = File(context.filesDir, "sms/fujinet/SD").apply { mkdirs() }

    @WorkerThread
    fun importToSd(context: Context, uri: Uri) = withCopy(context, uri) { copy ->
        // CONFIG boots images, not zips
        val image = keepCart(copy, sdFolder(context))
        Session.say("${image.name} is on the SD host: boot it from CONFIG")
    }

    private inline fun withCopy(context: Context, uri: Uri, use: (File) -> Unit) {
        val dir = File(context.cacheDir, "picked").apply { deleteRecursively(); mkdirs() }
        try {
            val copy = File(dir, name(context, uri))
            val input = context.contentResolver.openInputStream(uri) ?: error("The file could not be read")
            input.use { from ->
                copy.outputStream().use { to ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = from.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= MAX) { "The file is too large" }
                        to.write(buffer, 0, n)
                    }
                }
            }
            use(copy)
        } finally {
            dir.deleteRecursively()
        }
    }

    // The provider names the file: keep only what a name may hold.
    private fun name(context: Context, uri: Uri): String {
        val given = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "file"
        return safeName(given)
    }

    fun safeName(given: String): String =
        given.substringAfterLast('/').replace(Regex("""[\\:*?"<>|\u0000-\u001f]"""), "_").trimStart('.').ifBlank { "file" }.takeLast(120)
}
