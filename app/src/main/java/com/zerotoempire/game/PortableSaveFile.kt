package com.zerotoempire.game

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Open only a user-selected document and stop at the portable parser's size limit. */
internal suspend fun readPortableSave(resolver: ContentResolver, uri: Uri): SaveImportPreview? =
    withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(uri) ?: throw IOException("Could not read the selected document")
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
            val raw = payload.toString()
            SaveTransfer.inspectPortable(raw)?.let { SaveImportPreview(raw, it.first) }
        }
    }

internal suspend fun writePortableSave(resolver: ContentResolver, uri: Uri, payload: String) {
    withContext(Dispatchers.IO) {
        if (payload.length > SaveTransfer.MAX_RAW_LENGTH) throw IOException("Portable save exceeds the size limit")
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not write the selected document")
        stream.writer(Charsets.UTF_8).use { it.write(payload) }
    }
}
