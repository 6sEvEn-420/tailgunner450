package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** Imports a picked image into private storage at 2x dash resolution, cropped live by the renderer. */
object WallpaperStore {
    private const val TARGET_W = 1052
    private const val TARGET_H = 600

    fun import(context: Context, uri: Uri): Result<Unit> = runCatching {
        val resolver = context.contentResolver
        val source = ImageDecoder.createSource(resolver, uri)
        val bitmap: Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width.coerceAtLeast(1)
            val h = info.size.height.coerceAtLeast(1)
            // Keep enough pixels for zooming up to 2.2x at dash size, without storing a 12 MP photo.
            val scale = minOf(1f, (TARGET_W * 1.5f) / w, (TARGET_H * 1.5f) / h)
            decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        }
        val file = AppSettings.wallpaperFile
        val tmp = File(file.parentFile, "dash_wallpaper.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) error("Could not save image")
            }
        } finally {
            bitmap.recycle()
        }
        if (file.exists()) file.delete()
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        AppSettings.setWallpaperTransform(0.5f, 0.5f, 1f)
    }

    fun clear() {
        val file = AppSettings.wallpaperFile
        if (file.exists()) file.delete()
        AppSettings.refresh()
    }

    fun load(): Bitmap? {
        val file = AppSettings.wallpaperFile
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }
}
