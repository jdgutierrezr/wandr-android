package com.kotlin.wandr.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** The full camera photo: the camera app writes it into a temporary file in cacheDir. */
object CameraPhoto {

    fun newFile(context: Context): File =
        File(context.cacheDir, "camera").apply { mkdirs() }
            .let { File(it, "proof_${System.currentTimeMillis()}.jpg") }

    /** Copies a photo picked from the gallery into our own temporary file, so it goes through [decode] too. */
    fun copyFrom(context: Context, uri: Uri): File? = runCatching {
        val file = newFile(context)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file
    }.getOrNull()

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /**
     * Reads the photo already reduced (a 12 MP photo would take ~48 MB as a bitmap),
     * scales it to [maxPx] on its longest side and turns it upright. Heavy work: call it
     * off the main thread.
     */
    fun decode(file: File, maxPx: Int = 1600): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null

        val scale = maxPx.toFloat() / maxOf(decoded.width, decoded.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            postRotate(rotationOf(file))
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }

    // cameras save the photo sideways and only write the rotation in the EXIF data
    private fun rotationOf(file: File): Float = when (
        runCatching { ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
}
