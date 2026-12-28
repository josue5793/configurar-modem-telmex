package com.josue.navajasuiza

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/** Sirve el APK descargado al instalador (0.5.3: restaurado al repo). */
class ApkProvider : ContentProvider() {
    companion object {
        const val NOMBRE_ARCHIVO = "actualizacion.apk"
        fun uri(): Uri = Uri.parse(
            "content://com.josue.navajasuiza.apk/$NOMBRE_ARCHIVO")
    }
    override fun onCreate(): Boolean = true
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = File(context!!.filesDir, NOMBRE_ARCHIVO)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun getType(uri: Uri): String =
        "application/vnd.android.package-archive"
    override fun query(uri: Uri, p: Array<String>?, s: String?,
                       a: Array<String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?): Int = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?,
                        a: Array<String>?): Int = 0
}
