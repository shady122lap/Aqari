package com.aqari.app.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** يفك تشفير مستند ويحوله إلى صفحات Bitmap للعرض داخل التطبيق فقط. */
@Singleton
class DocumentLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: SecureFileStore
) {
    suspend fun loadPages(fileName: String): List<Bitmap>? = withContext(Dispatchers.IO) {
        try {
            val bytes = store.read(fileName)
            if (store.isPdf(fileName)) renderPdf(bytes) else listOfNotNull(decodeImage(bytes))
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeImage(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > MAX_IMAGE_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null

        val degrees = try {
            when (
                ExifInterface(ByteArrayInputStream(bytes))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (e: Exception) {
            0f
        }
        if (degrees == 0f) return bmp
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    }

    private fun renderPdf(bytes: ByteArray): List<Bitmap> {
        val tmp = File(context.cacheDir, "view_${UUID.randomUUID()}.pdf")
        try {
            tmp.writeBytes(bytes)
            val pages = mutableListOf<Bitmap>()
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val renderer = PdfRenderer(pfd)
                try {
                    val count = minOf(renderer.pageCount, MAX_PDF_PAGES)
                    for (i in 0 until count) {
                        val page = renderer.openPage(i)
                        try {
                            val w = PDF_WIDTH
                            val h = (w.toFloat() / page.width * page.height).toInt()
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages.add(bmp)
                        } finally {
                            page.close()
                        }
                    }
                } finally {
                    renderer.close()
                }
            }
            return pages
        } finally {
            tmp.delete()
        }
    }

    private companion object {
        const val MAX_IMAGE_SIDE = 2048
        const val MAX_PDF_PAGES = 12
        const val PDF_WIDTH = 900
    }
}
