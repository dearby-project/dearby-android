package io.wid.dearby.shared.lib

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * 고른 이미지를 정사각형으로 가운데 잘라 한 변 [side]px(원본이 더 작으면 원본 크기) JPEG 바이트로 만든다. 서버는 이미지를 줄이거나
 * 자르지 않고 JPEG · PNG · WebP만 받으므로(uploads.md "종류") 올리기 전에 이 모양으로 줄인다. 어떤 형식이든 JPEG로 다시
 * 인코딩하므로 HEIC도 같은 길이고(Android 9 이상이 읽는다), 투명한 곳은 흰색이다. EXIF 회전을 따른다(거울 뒤집기는 따르지 않는다).
 * 읽을 수 없으면(그림이 아님, 접근 권한이 끝남, 너무 커서 메모리가 모자람) null이다
 */
suspend fun ContentResolver.squareJpeg(uri: Uri, side: Int, quality: Int = 85): ByteArray? =
    withContext(Dispatchers.IO) {
        try {
            decodeSquareJpeg(uri, side, quality)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: OutOfMemoryError) {
            // 아주 큰 그림(파노라마 등)은 줄여 읽어도 모자랄 수 있다: 쓸 수 없는 그림으로 본다
            null
        }
    }

private fun ContentResolver.decodeSquareJpeg(uri: Uri, side: Int, quality: Int): ByteArray? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val shortest = minOf(bounds.outWidth, bounds.outHeight)
    if (shortest <= 0) return null
    // 줄인 뒤에도 짧은 변이 side 이상 남는 가장 큰 2의 거듭제곱으로 읽어 메모리를 아낀다
    var sample = 1
    while (shortest / (sample * 2) >= side) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: return null
    // EXIF를 읽지 못해도(형식에 따라 예외를 던질 수 있다) 이미 읽은 그림은 회전 없이 쓴다
    val degrees = runCatching { openInputStream(uri)?.use { exifDegrees(ExifInterface(it)) } }
        .getOrNull() ?: 0f
    val upright = if (degrees == 0f) {
        decoded
    } else {
        val turn = Matrix().apply { postRotate(degrees) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, turn, true)
    }
    val edge = minOf(upright.width, upright.height)
    val target = minOf(side, edge)
    val left = (upright.width - edge) / 2
    val top = (upright.height - edge) / 2
    val square = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
    Canvas(square).apply {
        drawColor(Color.WHITE)
        drawBitmap(
            upright,
            Rect(left, top, left + edge, top + edge),
            Rect(0, 0, target, target),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
    }
    return ByteArrayOutputStream().use {
        if (square.compress(Bitmap.CompressFormat.JPEG, quality, it)) it.toByteArray() else null
    }
}

private fun exifDegrees(exif: ExifInterface): Float =
    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
