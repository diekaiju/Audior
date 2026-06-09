package com.example.audior.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DocumentMetadata(
    val id: String,
    val title: String,
    val uriString: String,
    val size: String,
    val dateAdded: Long,
    val lastReadPage: Int = 1,
    val lastReadSentence: Int = 0
) {
    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("uriString", uriString)
            put("size", size)
            put("dateAdded", dateAdded)
            put("lastReadPage", lastReadPage)
            put("lastReadSentence", lastReadSentence)
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): DocumentMetadata {
            return DocumentMetadata(
                id = obj.getString("id"),
                title = obj.getString("title"),
                uriString = obj.getString("uriString"),
                size = obj.getString("size"),
                dateAdded = obj.getLong("dateAdded"),
                lastReadPage = obj.optInt("lastReadPage", 1),
                lastReadSentence = obj.optInt("lastReadSentence", 0)
            )
        }
    }
}

class DocumentRepository(context: Context) {
    private val prefs = context.getSharedPreferences("audior_docs", Context.MODE_PRIVATE)

    fun getDocuments(): List<DocumentMetadata> {
        val jsonStr = prefs.getString("documents_list", "[]") ?: "[]"
        val list = mutableListOf<DocumentMetadata>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                list.add(DocumentMetadata.fromJsonObject(arr.getJSONObject(i)))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list.sortedByDescending { it.dateAdded }
    }

    fun addDocument(uri: Uri, context: Context): DocumentMetadata? {
        try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        val title = getFileName(uri, context) ?: "Unknown Document"
        val size = getFileSize(uri, context) ?: "Unknown size"
        val doc = DocumentMetadata(
            id = UUID.randomUUID().toString(),
            title = title,
            uriString = uri.toString(),
            size = size,
            dateAdded = System.currentTimeMillis()
        )
        val current = getDocuments().toMutableList()
        current.add(doc)
        saveDocuments(current)
        return doc
    }

    fun updateProgress(id: String, page: Int, sentence: Int) {
        val current = getDocuments().map {
            if (it.id == id) {
                it.copy(lastReadPage = page, lastReadSentence = sentence)
            } else {
                it
            }
        }
        saveDocuments(current)
    }

    fun deleteDocument(id: String) {
        val current = getDocuments().filter { it.id != id }
        saveDocuments(current)
    }

    private fun saveDocuments(list: List<DocumentMetadata>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJsonObject()) }
        prefs.edit().putString("documents_list", arr.toString()).apply()
    }

    private fun getFileName(uri: Uri, context: Context): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        result = it.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result
    }

    private fun getFileSize(uri: Uri, context: Context): String? {
        var bytes: Long = 0
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.SIZE)
                    if (index >= 0) {
                        bytes = it.getLong(index)
                    }
                }
            }
        }
        if (bytes == 0L) return null
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb > 1) {
            String.format("%.1f MB", mb)
        } else {
            String.format("%.0f KB", kb)
        }
    }
}
