package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * v1.1.4：统一头像/药物照片解码。 相机原图动辄数 MB、几千像素，直接 decodeFile 会在 UI 线程造成掉帧甚至 OOM。
 * 三处（药物缩略图、家人头像、通讯录头像）统一先读边界、按 2 的幂次采样，并在 IO 线程调用。
 */
internal object ElderPhotoDecode {
    /** 纯逻辑：计算满足长边不超过 maxPx 的最小 2 的幂次 inSampleSize */
    fun sampleSize(width: Int, height: Int, maxPx: Int): Int {
        if (width <= 0 || height <= 0 || maxPx <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxPx) sample *= 2
        return sample
    }

    /** 解码本地图片文件；调用方应在 IO 线程执行 */
    fun decodeFile(path: String?, maxPx: Int = 192): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val f = File(path)
            if (!f.exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxPx)
                }
            BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }

    /** 解码通讯录 content URI；调用方应在 IO 线程执行 */
    fun decodeUri(context: Context, uri: Uri, maxPx: Int = 192): ImageBitmap? {
        return try {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = cr.openInputStream(uri) ?: return null
            try {
                BitmapFactory.decodeStream(boundsStream, null, bounds)
            } finally {
                boundsStream.close()
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxPx)
                }
            val bitmapStream = cr.openInputStream(uri) ?: return null
            try {
                BitmapFactory.decodeStream(bitmapStream, null, opts)?.asImageBitmap()
            } finally {
                bitmapStream.close()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
