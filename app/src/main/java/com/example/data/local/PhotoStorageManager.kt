package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.File
import java.io.FileOutputStream

object PhotoStorageManager {
    private const val TAG = "PhotoStorageManager"
    private const val DIR_NAME = "bird_photos"

    fun saveCompressedPhoto(
        context: Context,
        userId: String,
        photoId: String,
        bitmap: Bitmap
    ): String? {
        return try {
            val safeUserDir = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
            val dir = File(context.applicationContext.filesDir, "$DIR_NAME/$safeUserDir").apply {
                mkdirs()
            }
            val file = File(dir, "$photoId.jpg")
            val scaled = downscaleBitmap(bitmap, maxDimension = 1280)
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save compressed bird photo", e)
            null
        }
    }

    fun loadPhotoBitmap(filePath: String): Bitmap? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.w(TAG, "Could not decode photo at $filePath", e)
            null
        }
    }

    fun deletePhotoFile(filePath: String) {
        try {
            val file = File(filePath)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete photo at $filePath", e)
        }
    }

    private fun downscaleBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
