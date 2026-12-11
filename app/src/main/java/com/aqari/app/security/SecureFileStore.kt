package com.aqari.app.security

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * تخزين الملفات الحساسة (صور البطاقات والعقود) مشفرة بـ AES-256-GCM داخل مجلد التطبيق الخاص.
 * لا تُكتب أي نسخة غير مشفرة في مجلد عام.
 */
@Singleton
class SecureFileStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: KeystoreCrypto
) {
    private val dir = File(context.filesDir, "secure").apply { mkdirs() }

    /** يقرأ الملف من الـ Uri، يشفره، ويُرجع اسمه الداخلي. */
    fun save(uri: Uri): String {
        val mime = context.contentResolver.getType(uri) ?: ""
        val isPdf = mime == "application/pdf"
        if (!isPdf && !mime.startsWith("image/")) throw IOException("نوع الملف غير مدعوم (صورة أو PDF فقط)")

        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readLimited() }
        } catch (e: IOException) {
            if (e.message?.startsWith("الملف") == true) throw e
            throw IOException("تعذر قراءة الملف المحدد")
        } catch (e: SecurityException) {
            throw IOException("تعذر قراءة الملف المحدد")
        } ?: throw IOException("تعذر قراءة الملف المحدد")

        val name = UUID.randomUUID().toString() + (if (isPdf) ".pdf.enc" else ".img.enc")
        File(dir, name).writeBytes(crypto.encrypt(bytes))
        return name
    }

    fun read(name: String): ByteArray = crypto.decrypt(file(name).readBytes())

    fun isPdf(name: String): Boolean = name.endsWith(".pdf.enc")

    fun delete(name: String) {
        try {
            file(name).delete()
        } catch (e: Exception) {
            // تجاهل
        }
    }

    private fun file(name: String): File {
        require(!name.contains('/') && !name.contains('\\')) { "اسم ملف غير صالح" }
        return File(dir, name)
    }

    private fun InputStream.readLimited(): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_BYTES) throw IOException("الملف كبير جداً (الحد الأقصى 15 ميجابايت)")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_BYTES = 15 * 1024 * 1024
    }
}
