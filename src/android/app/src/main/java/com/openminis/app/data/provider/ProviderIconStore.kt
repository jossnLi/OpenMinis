package com.openminis.app.data.provider

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * [T-provider-custom-icon] Where a provider's own picture lives.
 *
 * The instance stores a token relative to `filesDir` (`custom-icons/<uuid>.png`),
 * never an absolute path: an absolute path stops resolving as soon as the app
 * data directory moves — a backup restored onto another device, a work profile
 * clone, a reinstall with a new package suffix. The token survives all of those
 * because it is resolved against whatever `filesDir` is at read time.
 *
 * Pictures are normalised on the way in (decoded, scaled to [MAX_PX], re-encoded
 * as PNG) so the picker can hand us a 12 MP camera JPEG and the provider list
 * still decodes 24dp marks without holding a full-size bitmap in memory.
 */
object ProviderIconStore {
    private const val DIR = "custom-icons"
    private const val MAX_PX = 256
    const val BUILTIN_PREFIX = "builtin:"
    private const val ASSETS_DIR = "magpie_icons"
    private val builtinCache = ConcurrentHashMap<String, Bitmap>()

    fun builtinToken(id: String): String = "$BUILTIN_PREFIX$id"

    fun isBuiltin(token: String?): Boolean = token?.startsWith(BUILTIN_PREFIX) == true

    /** Copies [uri] into app storage. Returns the token to persist, or null. */
    fun save(context: Context, uri: Uri): String? {
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val name = "${UUID.randomUUID()}.png"
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = scaleDown(decoded, MAX_PX)
            File(dir, name).outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (scaled !== decoded) decoded.recycle()
            "$DIR/$name"
        }.getOrNull()
    }

    fun fileFor(context: Context, token: String?): File? {
        if (token.isNullOrBlank() || isBuiltin(token)) return null
        return File(context.filesDir, token).takeIf { it.isFile }
    }

    fun bitmap(context: Context, token: String?): Bitmap? {
        if (token.isNullOrBlank()) return null
        if (isBuiltin(token)) {
            val id = token.removePrefix(BUILTIN_PREFIX).trim()
            if (id.isEmpty() || id.contains('/') || id.contains('\\')) return null
            builtinCache[id]?.let { return it }
            val loaded = runCatching {
                context.assets.open("$ASSETS_DIR/$id.png").use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (loaded != null) builtinCache[id] = loaded
            return loaded
        }
        return fileFor(context, token)?.let { file ->
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
    }

    /** Removes the stored file; the caller still has to clear the field. */
    fun delete(context: Context, token: String?) {
        if (token.isNullOrBlank() || isBuiltin(token)) return
        runCatching { File(context.filesDir, token).delete() }
    }

    private fun scaleDown(source: Bitmap, max: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= max) return source
        val ratio = max.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
