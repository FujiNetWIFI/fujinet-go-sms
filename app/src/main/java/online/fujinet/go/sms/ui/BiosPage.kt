package online.fujinet.go.sms.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import online.fujinet.go.sms.Session
import online.fujinet.go.sms.core.Native

@Composable
fun BiosPage(ui: Ui) = Page(ui, "BIOS and FM files", help = "bios-and-fm-files") {
    val changes by Session.changes.collectAsState()
    Text("No console needs any of these. They are copyrighted, so none comes with the app; a copy of your own is known by what is in it.",
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = Dim)
    Item("Import…", "A file, several, or a zip such as MAME's sms.zip", Icons.Default.FileOpen, first = true) { ui.closeAll(); ui.importBios() }
    for (i in 0 until Native.biosCount()) {
        val there = remember(changes) { Native.biosAvailable(i) }
        if (!there && i == Native.biosCount() - 1) continue       // the unknown one
        val file = remember { File(Native.biosFile(i)) }
        Item(Native.biosTitle(i), if (there) "Imported" else "${file.name}: not imported", end = {
            if (there) IconButton({ file.delete(); Session.restart() }) { Icon(Icons.Default.Delete, "Remove ${file.name}", tint = Dim) }
        })
    }
}
