package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ProfilePhotoHelper {
    private const val DP_FILE_NAME = "profile_dp.jpg"
    private const val MAX_DIMENSION_PX = 512

    suspend fun savePickedPhotoToInternal(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: throw IllegalStateException("Could not decode the selected image.")

                val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION_PX)
                val dest = File(appContext.filesDir, DP_FILE_NAME)
                FileOutputStream(dest).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (scaled !== decoded) {
                    scaled.recycle()
                }
                decoded.recycle()
                dest.absolutePath
            }
        }

    fun deleteSavedPhoto(context: Context) {
        val dest = File(context.applicationContext.filesDir, DP_FILE_NAME)
        if (dest.exists()) {
            dest.delete()
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
