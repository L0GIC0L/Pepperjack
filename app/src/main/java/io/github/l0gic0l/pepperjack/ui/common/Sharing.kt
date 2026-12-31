package io.github.l0gic0l.pepperjack.ui.common

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/** A circuit's name as a file name: nothing in it that a file system or another program trips over. */
fun fileName(name: String, extension: String): String =
    name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]+"""), " ").replace(Regex("""\s+"""), " ").trim(' ', '.').take(80).ifEmpty { "Circuit" } + "." + extension

/** Writes a file to share, and clears away old ones. */
suspend fun sharedFile(context: Context, name: String, write: (OutputStream) -> Unit): Uri = withContext(Dispatchers.IO) {
    val folder = File(context.cacheDir, "shared").apply { mkdirs() }
    // An app that was handed an older file has had time to read it.
    val hourAgo = System.currentTimeMillis() - 60 * 60 * 1000
    folder.listFiles()?.filter { it.lastModified() < hourAgo }?.forEach { it.delete() }
    val file = File(folder, name)
    file.outputStream().use(write)
    FileProvider.getUriForFile(context, "${context.packageName}.shared", file)
}

/** The system's share sheet for a file from [sharedFile]. */
fun shareIntent(uri: Uri, type: String, title: String): Intent {
    val send = Intent(Intent.ACTION_SEND).apply {
        this.type = type
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        // The clip gives the share sheet its preview, and the right to read the file.
        clipData = ClipData.newRawUri(title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
