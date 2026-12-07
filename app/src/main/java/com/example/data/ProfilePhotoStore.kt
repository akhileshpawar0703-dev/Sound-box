package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Keeps the shop photo in the app's private storage. The picked picture is squared, shrunk and
 * saved again as a fresh JPEG, which also drops any location or camera details hidden in the
 * original file.
 */
object ProfilePhotoStore {
  private const val FILE_NAME = "shop_photo.jpg"
  private const val SIZE = 512

  fun file(context: Context): File = File(context.filesDir, FILE_NAME)

  fun delete(context: Context) {
    file(context).delete()
  }

  fun saveFromUri(context: Context, uri: Uri): Boolean =
    runCatching {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
          ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SIZE && bounds.outHeight / (sample * 2) >= SIZE) {
          sample *= 2
        }
        val decoded =
          resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
          } ?: return false

        val rotation = resolver.openInputStream(uri)?.use { readRotation(it) } ?: 0
        val upright =
          if (rotation == 0) {
            decoded
          } else {
            Bitmap.createBitmap(
              decoded,
              0,
              0,
              decoded.width,
              decoded.height,
              Matrix().apply { postRotate(rotation.toFloat()) },
              true,
            )
          }

        val side = min(upright.width, upright.height)
        val squared =
          Bitmap.createBitmap(upright, (upright.width - side) / 2, (upright.height - side) / 2, side, side)
        val result = if (side == SIZE) squared else Bitmap.createScaledBitmap(squared, SIZE, SIZE, true)

        val target = file(context)
        val temp = File(target.parentFile, "$FILE_NAME.tmp")
        FileOutputStream(temp).use { out -> result.compress(Bitmap.CompressFormat.JPEG, 88, out) }
        val moved = temp.renameTo(target)

        if (result !== squared) result.recycle()
        if (squared !== upright) squared.recycle()
        if (upright !== decoded) upright.recycle()
        decoded.recycle()
        moved
      }
      .getOrDefault(false)

  private fun readRotation(stream: java.io.InputStream): Int =
    when (
      ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90
      ExifInterface.ORIENTATION_ROTATE_180 -> 180
      ExifInterface.ORIENTATION_ROTATE_270 -> 270
      else -> 0
    }
}
