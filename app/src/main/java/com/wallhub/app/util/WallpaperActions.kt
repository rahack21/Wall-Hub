package com.wallhub.app.util

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.wallhub.app.data.model.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

enum class WallpaperTarget(val label: String, val flags: Int) {
    HOME("Home screen", WallpaperManager.FLAG_SYSTEM),
    LOCK("Lock screen", WallpaperManager.FLAG_LOCK),
    BOTH("Home & lock screen", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/**
 * Download / set / share. All three work from one cached full-resolution file,
 * so the 4K original is fetched at most once and never decoded into our own memory.
 */
class WallpaperActions(
    private val context: Context,
    private val http: OkHttpClient,
) {
    private val fullDir: File get() = File(context.cacheDir, "full").apply { mkdirs() }

    /** Saves the original image to Pictures/WallHub so it is available offline in the gallery. */
    suspend fun download(wallpaper: Wallpaper): Uri = withContext(Dispatchers.IO) {
        val source = fetchFull(wallpaper)
        val mime = sniffMime(source)
        val ext = mime.substringAfter('/').replace("jpeg", "jpg")
        val safeTitle = wallpaper.title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "wallpaper" }

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "WallHub_${safeTitle}_${wallpaper.qualityLabel}.$ext")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/WallHub")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values,
        ) ?: throw IOException("Couldn't create the file in Pictures")

        try {
            resolver.openOutputStream(uri)?.use { out -> source.inputStream().use { it.copyTo(out) } }
                ?: throw IOException("Couldn't open the file for writing")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        uri
    }

    /** Streams the original to the system; the launcher crops/scales it for the screen. */
    suspend fun setWallpaper(wallpaper: Wallpaper, target: WallpaperTarget) = withContext(Dispatchers.IO) {
        val file = fetchFull(wallpaper)
        file.inputStream().use { stream ->
            WallpaperManager.getInstance(context).setStream(stream, null, true, target.flags)
        }
        Unit
    }

    /** Chooser intent that posts one or several wallpapers (as real images) to any app. */
    suspend fun shareIntent(items: List<Wallpaper>): Intent = withContext(Dispatchers.IO) {
        require(items.isNotEmpty())
        val authority = "${context.packageName}.fileprovider"
        val uris = items.take(MAX_SHARE).map { FileProvider.getUriForFile(context, authority, fetchFull(it)) }

        val text = if (items.size == 1) {
            val w = items.first()
            "${w.title} — ${w.qualityLabel} wallpaper I found on WallHub ✨\n${w.imageUrl}"
        } else {
            "My favorite wallpapers from WallHub ✨"
        }

        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        send.apply {
            type = "image/*"
            putExtra(Intent.EXTRA_TEXT, text)
            clipData = ClipData.newUri(context.contentResolver, "wallpaper", uris.first()).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(send, if (uris.size == 1) "Share wallpaper" else "Share favorites")
    }

    private suspend fun fetchFull(wallpaper: Wallpaper): File = runInterruptible(Dispatchers.IO) {
        val name = wallpaper.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".jpg"
        val file = File(fullDir, name)
        if (file.exists() && file.length() > 0) {
            file.setLastModified(System.currentTimeMillis())
            return@runInterruptible file
        }
        val tmp = File(fullDir, "$name.part")
        http.newCall(Request.Builder().url(wallpaper.imageUrl).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download failed (HTTP ${response.code})")
            val body = response.body ?: throw IOException("Empty response")
            tmp.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        if (!tmp.renameTo(file)) throw IOException("Couldn't save the image")
        pruneCache()
        file
    }

    /** Keep only the most recently used originals (they're big). */
    private fun pruneCache(keep: Int = 15) {
        fullDir.listFiles { f -> !f.name.endsWith(".part") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(keep)
            ?.forEach { it.delete() }
    }

    private fun sniffMime(file: File): String {
        val head = ByteArray(12)
        val read = file.inputStream().use { it.read(head) }
        if (read < 12) return "image/jpeg"
        return when {
            head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte() -> "image/png"
            String(head, 0, 4) == "RIFF" && String(head, 8, 4) == "WEBP" -> "image/webp"
            else -> "image/jpeg"
        }
    }

    companion object {
        const val MAX_SHARE = 10
    }
}
