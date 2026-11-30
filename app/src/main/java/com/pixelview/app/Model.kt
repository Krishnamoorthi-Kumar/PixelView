package com.pixelview.app

import android.content.ContentUris
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface

data class MediaImage(
    val id: Long,
    val uri: Uri,
    val name: String,
    val folder: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateAdded: Long
)

data class EditParams(
    val rotation: Int = 0,          // 0, 90, 180, 270
    val flipH: Boolean = false,
    val cropL: Float = 0f,
    val cropT: Float = 0f,
    val cropR: Float = 0f,
    val cropB: Float = 0f,
    val scalePercent: Int = 100
)

enum class OutFormat(val label: String, val mime: String, val ext: String) {
    JPG("JPG", "image/jpeg", "jpg"),
    PNG("PNG", "image/png", "png"),
    WEBP("WEBP", "image/webp", "webp")
}

fun formatSize(b: Long): String = when {
    b >= 1_048_576L -> "%.1f MB".format(b / 1_048_576.0)
    b >= 1024L -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

object ImageRepo {

    /** All images on the device (newest first). Call from a background thread. */
    fun load(ctx: Context): List<MediaImage> {
        val out = ArrayList<MediaImage>()
        val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        )
        ctx.contentResolver.query(base, proj, null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val iBucket = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val iW = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val iS = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val iD = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out.add(
                    MediaImage(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        name = c.getString(iName) ?: "image",
                        folder = c.getString(iBucket) ?: "Other",
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        sizeBytes = c.getLong(iS),
                        dateAdded = c.getLong(iD)
                    )
                )
            }
        }
        return out
    }

    /** Decode an image (EXIF rotation applied) with its longest side capped at maxSide. */
    fun decode(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = try {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val longest = maxOf(w, h)
            if (longest > maxSide) {
                val s = maxSide.toFloat() / longest
                decoder.setTargetSize((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1))
            }
        }
    } catch (e: Exception) {
        null
    }

    fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxSide) return src
        val s = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(
            src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true
        )
    }

    /** Rotate / flip, then crop, then (optionally) resize. */
    fun applyEdits(src: Bitmap, p: EditParams, applyScale: Boolean): Bitmap {
        var bmp = src
        if (p.rotation % 360 != 0 || p.flipH) {
            val m = Matrix()
            if (p.flipH) m.postScale(-1f, 1f)
            m.postRotate(p.rotation.toFloat())
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        val x = (bmp.width * p.cropL).toInt().coerceIn(0, bmp.width - 1)
        val y = (bmp.height * p.cropT).toInt().coerceIn(0, bmp.height - 1)
        val w = (bmp.width * (1f - p.cropL - p.cropR)).toInt().coerceIn(1, bmp.width - x)
        val h = (bmp.height * (1f - p.cropT - p.cropB)).toInt().coerceIn(1, bmp.height - y)
        if (x > 0 || y > 0 || w < bmp.width || h < bmp.height) {
            bmp = Bitmap.createBitmap(bmp, x, y, w, h)
        }
        if (applyScale && p.scalePercent < 100) {
            val nw = (bmp.width * p.scalePercent / 100).coerceAtLeast(1)
            val nh = (bmp.height * p.scalePercent / 100).coerceAtLeast(1)
            bmp = Bitmap.createScaledBitmap(bmp, nw, nh, true)
        }
        return bmp
    }

    @Suppress("DEPRECATION")
    /** Saves a NEW file into Pictures/PixelView (the original is never changed). */
    fun saveBitmap(ctx: Context, bmp: Bitmap, baseName: String, format: OutFormat, quality: Int): Uri? {
        val resolver = ctx.contentResolver
        val fileName = "${baseName}_edit_${System.currentTimeMillis() / 1000}.${format.ext}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PixelView")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            val cf = when (format) {
                OutFormat.JPG -> Bitmap.CompressFormat.JPEG
                OutFormat.PNG -> Bitmap.CompressFormat.PNG
                OutFormat.WEBP ->
                    if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
                    else Bitmap.CompressFormat.WEBP
            }
            resolver.openOutputStream(uri)?.use { bmp.compress(cf, quality, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    /** Renames files (display name). Throws SecurityException if the user has not granted write access. */
    fun rename(resolver: ContentResolver, uris: List<Uri>, newNames: List<String>) {
        for (i in uris.indices) {
            val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, newNames[i]) }
            resolver.update(uris[i], v, null, null)
        }
    }

    /** File info + EXIF as label/value rows. */
    fun info(ctx: Context, img: MediaImage): List<Pair<String, String>> {
        val rows = ArrayList<Pair<String, String>>()
        rows += "File" to img.name
        rows += "Folder" to img.folder
        rows += "Size" to formatSize(img.sizeBytes)
        rows += "Resolution" to "${img.width} x ${img.height}"
        try {
            ctx.contentResolver.openInputStream(img.uri)?.use { stream ->
                val e = ExifInterface(stream)
                fun add(label: String, tag: String, suffix: String = "") {
                    e.getAttribute(tag)?.takeIf { it.isNotBlank() }?.let { rows += label to (it + suffix) }
                }
                val make = e.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                val model = e.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                if (make.isNotEmpty() || model.isNotEmpty()) rows += "Camera" to "$make $model".trim()
                add("Date taken", ExifInterface.TAG_DATETIME_ORIGINAL)
                add("Exposure", ExifInterface.TAG_EXPOSURE_TIME, " s")
                add("Aperture", ExifInterface.TAG_F_NUMBER, "")
                add("ISO", ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                add("Focal length", ExifInterface.TAG_FOCAL_LENGTH)
                add("Flash", ExifInterface.TAG_FLASH)
                add("Software", ExifInterface.TAG_SOFTWARE)
                val ll = e.latLong
                if (ll != null) rows += "GPS" to "%.5f, %.5f".format(ll[0], ll[1])
            }
        } catch (_: Exception) {
        }
        return rows
    }
}
