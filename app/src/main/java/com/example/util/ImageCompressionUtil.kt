package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageCompressionUtil {
  private const val MAX_DIMENSION_PX = 960
  private const val MAX_BASE64_LENGTH = 190_000

  private val bitmapCache = object : LruCache<Int, Bitmap>(16) {}

  suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw IllegalArgumentException("Gagal membaca gambar terpilih.")

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
          throw IllegalArgumentException("File gambar tidak valid.")
        }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
          bounds.outHeight / sampleSize > MAX_DIMENSION_PX * 2
        ) {
          sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap =
          resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
          } ?: throw IllegalArgumentException("Gagal membuka file gambar.")

        val maxSide = max(rawBitmap.width, rawBitmap.height)
        val scaledBitmap =
          if (maxSide > MAX_DIMENSION_PX) {
            val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
            val targetW = (rawBitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (rawBitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
              if (it !== rawBitmap) rawBitmap.recycle()
            }
          } else {
            rawBitmap
          }

        try {
          var quality = 78
          var encoded = ""
          val stream = ByteArrayOutputStream()
          while (quality >= 30) {
            stream.reset()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            val candidate = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            encoded = candidate
            if (candidate.length <= MAX_BASE64_LENGTH) {
              break
            }
            quality -= 12
          }
          if (encoded.length > 240_000) {
            throw IllegalArgumentException("Ukuran gambar terlalu besar setelah dikompresi.")
          }
          encoded
        } finally {
          scaledBitmap.recycle()
        }
      }
    }

  fun decodeBase64(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    val key = base64.hashCode()
    bitmapCache.get(key)?.let { cached ->
      if (!cached.isRecycled) return cached
    }
    return try {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
        bitmapCache.put(key, bmp)
      }
    } catch (_: Exception) {
      null
    }
  }
}
