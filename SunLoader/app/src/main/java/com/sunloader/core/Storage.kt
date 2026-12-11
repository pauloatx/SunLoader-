package com.sunloader.core

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

object Storage {
    private const val FOLDER = "SunLoader"

    /** Copia o arquivo para Downloads/SunLoader e remove o temporário. */
    fun saveToDownloads(context: Context, file: File): String {
        val mime = if (file.extension == "zip") "application/zip" else "audio/mpeg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Não foi possível criar o arquivo em Downloads.")
            context.contentResolver.openOutputStream(uri)!!.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)
            check(dir.exists() || dir.mkdirs()) { "Sem acesso ao armazenamento." }
            file.copyTo(File(dir, file.name), overwrite = true)
        }
        file.delete()
        return "Downloads/$FOLDER/${file.name}"
    }
}
