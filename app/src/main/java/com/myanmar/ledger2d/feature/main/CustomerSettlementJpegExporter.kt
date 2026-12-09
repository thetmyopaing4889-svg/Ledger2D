package com.myanmar.ledger2d.feature.main

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.net.Uri
import android.os.Bundle
import androidx.annotation.RequiresApi
import java.io.InputStream
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Gallery-only export for a customer money statement.
 * Reuses the existing voucher album and all-or-nothing rollback behavior;
 * never inserts or modifies a ledger record.
 */
internal object CustomerSettlementJpegExporter {
    fun save(context: Context, renderer: CustomerSettlementJpegRenderer, base: String): Int {
        require(validBase(base)) { "Invalid customer statement export identity" }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            saveMediaStore(context, renderer, base)
        else saveLegacy(context, renderer, base)
    }

    private fun pageName(base: String, page: Int, count: Int): String =
        "${base}_P${(page + 1).toString().padStart(count.toString().length, '0')}.jpg"

    private fun validBase(base: String) = base.matches(
        Regex("Cherry2D_CustomerStatement_[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9a-f]{32}"),
    )

    // Require both JPEG boundary markers; final files are produced only by the exporter.
    // A partial legacy write is never published under the final filename.
    internal fun completeJpeg(stream: InputStream): Boolean {
        if (stream.read() != 255 || stream.read() != 216) return false
        val buffer = ByteArray(8192)
        var before = 255; var last = 216; var size = 2L
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            before = if (count > 1) buffer[count-2].toInt() and 255 else last
            last = buffer[count-1].toInt() and 255
            size += count
        }
        return size > 4 && before == 255 && last == 217
    }

    fun hasCompleteExport(context: Context, base: String, pages: Int): Boolean {
        if (!validBase(base) || pages <= 0) return false
        val expected = (0 until pages).map { pageName(base,it,pages) }.toSet()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            completeMediaStore(context,expected,base)
        else completeLegacy(expected,base)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun completeMediaStore(context: Context, expected: Set<String>, base: String): Boolean {
        val resolver = context.contentResolver
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val found = mutableSetOf<String>()
        val projection = arrayOf(MediaStore.Images.Media._ID,MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.IS_PENDING)
        val where = "${MediaStore.Images.Media.RELATIVE_PATH} = ? AND ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("${Environment.DIRECTORY_PICTURES}/${VoucherGalleryExporter.albumName}/", "${base}_P%")
        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            resolver.query(uri,projection,Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,where)
                putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,args)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING,MediaStore.MATCH_INCLUDE)
            },null)
        } else {
            @Suppress("DEPRECATION")
            val includePending = MediaStore.setIncludePending(uri)
            resolver.query(includePending,projection,where,args,null)
        }
        cursor?.use {
            while(it.moveToNext()) {
                val name=it.getString(1)
                if (!name.startsWith("${base}_P")) continue
                if (name !in expected || !found.add(name) || it.getInt(2)!=0) return false
                val file=Uri.withAppendedPath(uri,it.getLong(0).toString())
                if (resolver.openInputStream(file)?.use(::completeJpeg)!=true) return false
            }
        } ?: return false
        return found == expected
    }

    @Suppress("DEPRECATION")
    private fun completeLegacy(expected: Set<String>, base: String): Boolean {
        val folder=File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            VoucherGalleryExporter.albumName)
        val files=folder.listFiles()?.filter { it.name.startsWith("${base}_P") && it.name.endsWith(".jpg") }
            ?: return false
        return files.map { it.name }.toSet()==expected && files.size==expected.size &&
            files.all { it.isFile && it.inputStream().use(::completeJpeg) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveMediaStore(
        context: Context, renderer: CustomerSettlementJpegRenderer, base: String,
    ): Int {
        val resolver = context.contentResolver
        val created = mutableListOf<android.net.Uri>()
        try {
            for (page in 0 until renderer.pageCount) {
                val info = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, pageName(base, page, renderer.pageCount))
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/${VoucherGalleryExporter.albumName}")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, info)
                    ?: throw IOException("JPEG သိမ်း၍ မရပါ။")
                created += uri
                resolver.openOutputStream(uri)?.use { out ->
                    val image = renderer.render(page)
                    try {
                        if (!image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out))
                            throw IOException("JPEG ပြောင်း၍ မရပါ။")
                        out.flush()
                    } finally { image.recycle() }
                } ?: throw IOException("JPEG ပုံဖိုင် ဖွင့်၍ မရပါ။")
            }
            created.forEach { uri ->
                val update = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                if (resolver.update(uri, update, null, null) != 1)
                    throw IOException("Gallery တွင် JPEG မပြနိုင်ပါ။")
            }
            return renderer.pageCount
        } catch (error: Exception) {
            created.forEach { runCatching { resolver.delete(it, null, null) } }
            throw error
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(
        context: Context, renderer: CustomerSettlementJpegRenderer, base: String,
    ): Int {
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            VoucherGalleryExporter.albumName)
        if (!folder.exists() && !folder.mkdirs()) throw IOException("Gallery Folder ဖန်တီး၍ မရပါ။")
        val files = mutableListOf<File>()
        try {
            for (page in 0 until renderer.pageCount) {
                val file = File(folder, pageName(base, page, renderer.pageCount))
                val temporary = File(folder, file.name + ".part")
                files += temporary
                FileOutputStream(temporary).use { out ->
                    val image = renderer.render(page)
                    try {
                        if (!image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out))
                            throw IOException("JPEG ပြောင်း၍ မရပါ။")
                        out.flush()
                        out.fd.sync()
                    } finally { image.recycle() }
                }
                if (!temporary.renameTo(file)) throw IOException("JPEG publish failed")
                files.remove(temporary)
                files += file
            }
            MediaScannerConnection.scanFile(
                context, files.map { it.absolutePath }.toTypedArray(),
                Array(files.size) { "image/jpeg" }, null,
            )
            return renderer.pageCount
        } catch (error: Exception) {
            files.forEach { runCatching { it.delete() } }
            throw error
        }
    }
}
