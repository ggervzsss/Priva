package app.priva.vault

import android.content.ContentResolver
import android.content.ContentValues
import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

interface BackupFiles {
    fun cleanup()
    fun read(uri: Uri): ByteArray
    suspend fun publish(name: String, data: ByteArray, verify: (ByteArray) -> Unit): String
}

object Picker {
    fun request() = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "*/*"
        putExtra(Intent.EXTRA_LOCAL_ONLY,true)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    fun selected(intent: Intent?): Uri? {
        if (intent == null || intent.clipData != null || intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION == 0) return null
        return intent.data?.takeIf { it.scheme == "content" }
    }
}

class LocalFiles(
    private val context: Context,
    private val checkpoint: (StorageStep) -> Unit = {}
) : BackupFiles {
    private val resolver = context.contentResolver
    private val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val folder = Environment.DIRECTORY_DOWNLOADS + "/Priva/"
    private fun pendingOnly() = Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_ONLY)
        putString(ContentResolver.QUERY_ARG_SQL_SELECTION,
            "$IS_PENDING=1 AND $OWNER_PACKAGE_NAME=? AND $RELATIVE_PATH=?")
        putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(context.packageName,folder))
    }
    override fun cleanup() {
        // Recheck ownership and publication state at deletion, even after a query.
        resolver.query(collection,arrayOf("_id"),pendingOnly(),null)?.use { cursor ->
            while (cursor.moveToNext()) {
                resolver.delete(Uri.withAppendedPath(collection,cursor.getLong(0).toString()),pendingOnly())
            }
        }
    }
    override fun read(uri: Uri): ByteArray {
        require(uri.scheme == "content" && uri.query == null && uri.fragment == null)
        val authority = requireNotNull(uri.authority)
        val info = requireNotNull(context.packageManager.resolveContentProvider(authority,0))
        require(info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0)
        require(uri.pathSegments.size == 2 && uri.pathSegments.first() == "document")
        val id = DocumentsContract.getDocumentId(uri)
        when (authority) {
            "com.android.externalstorage.documents" -> {
                require(id.startsWith("primary:") && ".." !in id.split('/'))
            }
            "com.android.providers.downloads.documents" -> {
                val rawPrefix = "raw:" + Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath + "/"
                require(id.matches(Regex("(msf:)?[0-9]+")) ||
                    id.startsWith(rawPrefix) && ".." !in id.split('/'))
            }
            else -> error("Use local Downloads")
        }
        return requireNotNull(resolver.openInputStream(uri)).use { it.bounded() }
    }
    override suspend fun publish(name: String, data: ByteArray, verify: (ByteArray) -> Unit): String {
        val values = ContentValues().apply {
            put(DISPLAY_NAME,name)
            put(MIME_TYPE,"application/json")
            put(RELATIVE_PATH,folder)
            put(IS_PENDING,1)
        }
        val uri = requireNotNull(resolver.insert(collection,values))
        var published = false
        try {
            checkpoint(StorageStep.PENDING)
            currentCoroutineContext().ensureActive()
            requireNotNull(resolver.openOutputStream(uri,"w")).use { it.write(data) }
            checkpoint(StorageStep.WRITTEN)
            currentCoroutineContext().ensureActive()
            val bytes = requireNotNull(resolver.openInputStream(uri)).use { it.bounded() }
            verify(bytes)
            checkpoint(StorageStep.VERIFIED)
            currentCoroutineContext().ensureActive()
            require(resolver.update(uri, ContentValues().apply { put(IS_PENDING,0) },null,null) == 1)
            published = true
            checkpoint(StorageStep.PUBLISHED)
            // MediaStore can assign a collision suffix only when the row becomes visible.
            // A metadata read failure here must not misreport a completed publication.
            return try {
                resolver.query(uri,arrayOf(DISPLAY_NAME),null,null,null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: "encrypted backup"
            } catch (_: Exception) { "encrypted backup" }
        } finally {
            // An update can have succeeded before its response was lost.
            if (!published) {
                try { resolver.delete(uri,pendingOnly()) }
                catch (_: Exception) {
                    // Preserve the export error. Startup retries pending rows.
                }
            }
        }
    }
}
