package com.example.hoicainay.ui.assistant

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val MAX_SOURCE_BYTES = 16 * 1024 * 1024
private const val MAX_SOURCE_PIXELS = 32_000_000L
private const val MAX_EDGE = 1600
private const val MAX_UPLOAD_BYTES = 1024 * 1024

internal class ScreenshotAttachment(val preview: Bitmap, val jpeg: ByteArray)

internal suspend fun prepareScreenshot(resolver: ContentResolver, uri: Uri): ScreenshotAttachment? =
    withContext(Dispatchers.IO) {
        try {
            val inputBytes = resolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > MAX_SOURCE_BYTES) return@withContext null
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            } ?: return@withContext null

            val source = ImageDecoder.createSource(ByteBuffer.wrap(inputBytes))
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val (width, height) = info.size.run { width to height }
                if (info.mimeType !in setOf("image/png", "image/jpeg") ||
                    width <= 0 || height <= 0 || width.toLong() * height > MAX_SOURCE_PIXELS
                ) {
                    throw IOException("Unsupported screenshot format or dimensions")
                }
                val scale = minOf(1.0, MAX_EDGE.toDouble() / max(width, height))
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1)
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            }
            val preview = if (decoded.hasAlpha()) {
                Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888).also { opaque ->
                    val canvas = Canvas(opaque)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(decoded, 0f, 0f, null)
                    decoded.recycle()
                }
            } else {
                decoded
            }
            val jpeg = ByteArrayOutputStream()
            for (quality in listOf(88, 72)) {
                currentCoroutineContext().ensureActive()
                jpeg.reset()
                if (preview.compress(Bitmap.CompressFormat.JPEG, quality, jpeg) &&
                    jpeg.size() in 1..MAX_UPLOAD_BYTES
                ) {
                    return@withContext ScreenshotAttachment(preview, jpeg.toByteArray())
                }
            }
            preview.recycle()
            null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
