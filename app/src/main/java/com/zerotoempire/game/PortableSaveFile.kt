package com.zerotoempire.game

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.IOException
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Open only a user-selected document and stop at the portable parser's size limit. */
internal suspend fun readPortableSave(resolver: ContentResolver, uri: Uri): SaveImportPreview? =
    withContext(Dispatchers.IO) {
        val stream = openPortableStream { resolver.openInputStream(uri) }
        InputStreamReader(stream, Charsets.UTF_8.newDecoder()).use { reader ->
            val buffer = CharArray(4096)
            val payload = StringBuilder()
            var firstRead = true
            while (true) {
                ensureActive()
                val remaining = SaveTransfer.MAX_RAW_LENGTH + 1 - payload.length
                val count = reader.read(buffer, 0, minOf(buffer.size, remaining))
                if (count < 0) break
                if (count == 0) continue
                val start = if (firstRead && buffer[0] == '\uFEFF') 1 else 0
                firstRead = false
                payload.append(buffer, start, count - start)
                if (payload.length > SaveTransfer.MAX_RAW_LENGTH) return@withContext null
            }
            SaveTransfer.inspectPortable(payload.toString())
        }?.let { it.copy(documentName = portableDocumentName(resolver, uri)) }
    }

internal suspend fun writePortableSave(resolver: ContentResolver, uri: Uri, payload: String): String? =
    withContext(Dispatchers.IO) {
        if (payload.length > SaveTransfer.MAX_RAW_LENGTH) throw IOException("Portable save exceeds the size limit")
        val stream = openPortableStream { resolver.openOutputStream(uri, "wt") }
        stream.writer(Charsets.UTF_8).use { it.write(payload) }
        portableDocumentName(resolver, uri)
    }

/** Some document providers reject a stale or unsupported URI before returning a stream. */
private inline fun <T> openPortableStream(open: () -> T?): T {
    return try {
        open() ?: throw IOException("No stream for the selected document")
    } catch (rejected: IllegalArgumentException) {
        throw IOException("The document provider rejected the selected file", rejected)
    }
}

/** A provider may omit metadata; never display URI paths or require a name to save. */
private fun portableDocumentName(resolver: ContentResolver, uri: Uri): String? =
    try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex < 0 || !cursor.moveToFirst()) null else
                cursor.getString(nameIndex)
                    ?.take(160)
                    ?.filterNot { it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069' }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
        }
    } catch (_: RuntimeException) {
        // Successful stream I/O is still valid when the provider withholds a display name.
        null
    }
