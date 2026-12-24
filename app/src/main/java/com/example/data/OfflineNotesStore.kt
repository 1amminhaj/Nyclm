package com.example.data

import android.content.Context
import com.example.model.MaterialAttachment
import com.example.model.StudyMaterial
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Date

object OfflineNotesStore {

    private const val ROOT_DIR_NAME = "offline_notes"
    private const val META_FILE_NAME = "meta.json"
    private const val FILES_DIR_NAME = "files"

    private fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, ROOT_DIR_NAME).apply { mkdirs() }

    private fun sanitizeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)

    private fun noteDir(context: Context, materialId: String): File =
        File(rootDir(context), sanitizeId(materialId))

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120).ifBlank { "attachment.bin" }

    suspend fun saveNoteOffline(
        context: Context,
        material: StudyMaterial,
        attachments: List<MaterialAttachment>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(material.id.isNotBlank()) { "Cannot save note without an ID." }
            val dir = noteDir(context, material.id).apply { mkdirs() }
            val filesDir = File(dir, FILES_DIR_NAME).apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }

            val attachmentsJson = JSONArray()
            attachments.forEachIndexed { idx, att ->
                val diskName = "${idx}_${safeFileName(att.fileName)}"
                val outFile = File(filesDir, diskName)
                FileOutputStream(outFile).use { it.write(att.bytes) }
                attachmentsJson.put(
                    JSONObject().apply {
                        put("groupId", att.groupId)
                        put("fileName", att.fileName)
                        put("mimeType", att.mimeType)
                        put("sizeBytes", att.sizeBytes)
                        put("diskName", diskName)
                    }
                )
            }

            val meta = JSONObject().apply {
                put("id", material.id)
                put("title", material.title)
                put("subject", material.subject)
                put("track", material.track)
                put("courseOrClass", material.courseOrClass)
                put("description", material.description)
                put("contentBody", material.contentBody)
                put("fileName", material.fileName)
                put("externalUrl", material.externalUrl)
                put("attachmentCount", attachments.size.toLong())
                put("attachmentSummary", material.attachmentSummary)
                put("authorUid", material.authorUid)
                put("authorName", material.authorName)
                put("createdAtMillis", material.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("savedAtMillis", System.currentTimeMillis())
                put("attachments", attachmentsJson)
            }
            File(dir, META_FILE_NAME).writeText(meta.toString(), Charsets.UTF_8)
        }
    }

    suspend fun removeOfflineNote(context: Context, materialId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = noteDir(context, materialId)
                if (dir.exists()) dir.deleteRecursively()
                Unit
            }
        }

    fun isNoteSavedOffline(context: Context, materialId: String): Boolean {
        if (materialId.isBlank()) return false
        return File(noteDir(context, materialId), META_FILE_NAME).exists()
    }

    suspend fun loadAllOfflineNotes(context: Context): List<StudyMaterial> =
        withContext(Dispatchers.IO) {
            val root = rootDir(context)
            val dirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
            val results = mutableListOf<Pair<Long, StudyMaterial>>()
            dirs.forEach { dir ->
                val metaFile = File(dir, META_FILE_NAME)
                if (!metaFile.exists()) return@forEach
                runCatching {
                    val json = JSONObject(metaFile.readText(Charsets.UTF_8))
                    val id = json.optString("id").ifBlank { return@runCatching }
                    val createdMs = json.optLong("createdAtMillis", 0L)
                    val savedMs = json.optLong("savedAtMillis", createdMs)
                    val mat = StudyMaterial(
                        id = id,
                        title = json.optString("title"),
                        subject = json.optString("subject"),
                        track = json.optString("track", "COMPUTER"),
                        courseOrClass = json.optString("courseOrClass"),
                        description = json.optString("description"),
                        contentBody = json.optString("contentBody"),
                        fileName = json.optString("fileName"),
                        externalUrl = json.optString("externalUrl"),
                        attachmentCount = json.optLong("attachmentCount", 0L),
                        attachmentSummary = json.optString("attachmentSummary"),
                        authorUid = json.optString("authorUid"),
                        authorName = json.optString("authorName"),
                        createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
                        updatedAt = if (savedMs > 0L) Timestamp(Date(savedMs)) else null
                    )
                    results.add(savedMs to mat)
                }
            }
            results.sortedByDescending { it.first }.map { it.second }
        }

    suspend fun loadOfflineAttachments(
        context: Context,
        materialId: String
    ): Result<List<MaterialAttachment>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = noteDir(context, materialId)
            val metaFile = File(dir, META_FILE_NAME)
            if (!metaFile.exists()) return@runCatching emptyList()
            val filesDir = File(dir, FILES_DIR_NAME)
            val json = JSONObject(metaFile.readText(Charsets.UTF_8))
            val arr = json.optJSONArray("attachments") ?: return@runCatching emptyList()
            val loaded = mutableListOf<MaterialAttachment>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val diskName = item.optString("diskName")
                val f = File(filesDir, diskName)
                if (!f.exists()) continue
                val bytes = f.readBytes()
                loaded.add(
                    MaterialAttachment(
                        groupId = item.optString("groupId", "offline_$i"),
                        fileName = item.optString("fileName", diskName),
                        mimeType = item.optString("mimeType", "application/octet-stream"),
                        sizeBytes = item.optLong("sizeBytes", bytes.size.toLong()),
                        bytes = bytes
                    )
                )
            }
            loaded
        }
    }
}
