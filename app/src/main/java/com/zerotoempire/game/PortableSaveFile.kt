package com.zerotoempire.game

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Open only a user-selected document and stop at the portable parser's size limit. */
internal suspend fun readPortableSave(resolver: ContentResolver, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(uri) ?: throw IOException("Could not read the selected document")
        stream.reader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(4096)
            val payload = StringBuilder()
            while (true) {
                ensureActive()
                val remaining = SaveTransfer.MAX_RAW_LENGTH + 1 - payload.length
                val count = reader.read(buffer, 0, minOf(buffer.size, remaining))
                if (count < 0) break
                payload.append(buffer, 0, count)
                if (payload.length > SaveTransfer.MAX_RAW_LENGTH) return@withContext null
            }
            payload.toString().removePrefix("\uFEFF")
        }
    }

internal suspend fun writePortableSave(resolver: ContentResolver, uri: Uri, payload: String) {
    withContext(Dispatchers.IO) {
        if (payload.length > SaveTransfer.MAX_RAW_LENGTH) throw IOException("Portable save exceeds the size limit")
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not write the selected document")
        stream.writer(Charsets.UTF_8).use { it.write(payload) }
    }
}
