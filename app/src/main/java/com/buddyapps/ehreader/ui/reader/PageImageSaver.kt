package com.buddyapps.ehreader.ui.reader

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.buddyapps.ehreader.domain.model.GalleryPage
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

object PageImageSaver {
    fun save(context: Context, client: OkHttpClient, page: GalleryPage?): Boolean {
        if (page == null) return false
        val bytes = readBytes(client, page) ?: return false
        val name = "exleitor-${page.pageNumber}-${System.currentTimeMillis()}.jpg"
        return if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ExLeitor")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            true
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "ExLeitor")
            if (!dir.exists() && !dir.mkdirs()) return false
            File(dir, name).writeBytes(bytes)
            true
        }
    }

    private fun readBytes(client: OkHttpClient, page: GalleryPage): ByteArray? {
        val local = page.localFilePath
        if (!local.isNullOrBlank()) {
            val file = File(local)
            if (file.isFile) return file.readBytes()
        }
        val url = page.resolvedImageUrl ?: return null
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.bytes()
        }
    }
}
