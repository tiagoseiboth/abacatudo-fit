package com.abacatudo.fit.data.local

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.abacatudo.fit.domain.model.ExerciseMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/** Gerencia arquivos locais privados (progress_photos/, exercise_media/, checkin_photos/) de forma segura. */
class LocalMediaStore(private val rootFilesDir: File) {

    fun dirFor(folder: String): File {
        require(folder in ALLOWED_FOLDERS) { "Pasta não permitida: $folder" }
        return File(rootFilesDir, folder).apply { mkdirs() }
    }

    fun resolveSafeRelativeFile(relativePath: String): File? {
        val normalized = relativePath.replace('\\', '/').trim().trimStart('/')
        if (normalized.isEmpty() || normalized.contains("..")) return null
        val parts = normalized.split('/')
        if (parts.size != 2) return null
        val folder = parts[0]
        val fileName = parts[1]
        if (folder !in ALLOWED_FOLDERS) return null
        if (fileName.isEmpty() || fileName.contains('/')) return null
        val targetDir = dirFor(folder).canonicalFile
        val candidate = File(targetDir, fileName).canonicalFile
        return if (candidate.parentFile == targetDir) candidate else null
    }

    fun saveProgressPhotoBytes(photoId: String, jpegBytes: ByteArray): Pair<String, File> {
        val fileName = "${photoId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jpg"
        val file = File(dirFor(FOLDER_PROGRESS), fileName)
        file.writeBytes(jpegBytes)
        return "$FOLDER_PROGRESS/$fileName" to file
    }

    fun saveCheckinPhotoBytes(checkinId: String, jpegBytes: ByteArray): File {
        val fileName = "${checkinId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jpg"
        val file = File(dirFor(FOLDER_CHECKINS), fileName)
        file.writeBytes(jpegBytes)
        return file
    }

    suspend fun importExerciseMediaFromUri(
        context: Context,
        uri: Uri,
    ): ImportedExerciseMediaResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
        val mediaType = when {
            mime == "image/gif" -> ExerciseMediaType.GIF
            mime.startsWith("video/") -> ExerciseMediaType.VIDEO
            mime.startsWith("image/") -> ExerciseMediaType.IMAGE
            else -> {
                val pathHint = uri.toString().lowercase(Locale.ROOT)
                when {
                    pathHint.endsWith(".gif") -> ExerciseMediaType.GIF
                    pathHint.endsWith(".mp4") || pathHint.endsWith(".mov") || pathHint.endsWith(".webm") -> ExerciseMediaType.VIDEO
                    else -> ExerciseMediaType.IMAGE
                }
            }
        }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
            ?: when (mediaType) {
                ExerciseMediaType.GIF -> "gif"
                ExerciseMediaType.VIDEO -> "mp4"
                ExerciseMediaType.IMAGE -> "jpg"
            }

        val fileName = "exmedia_${UUID.randomUUID()}.$ext"
        val dest = File(dirFor(FOLDER_EXERCISE_MEDIA), fileName)
        val opened = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_LOCAL_MEDIA_BYTES) {
                            return@use -1L
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            } ?: -2L
        }.getOrDefault(-2L)

        if (opened == -1L) {
            runCatching { dest.delete() }
            return@withContext ImportedExerciseMediaResult.Error("O arquivo selecionado excede 50 MB.")
        }
        if (opened <= 0L) {
            runCatching { dest.delete() }
            return@withContext ImportedExerciseMediaResult.Error("Não foi possível importar o arquivo selecionado.")
        }

        ImportedExerciseMediaResult.Success(
            mediaType = mediaType,
            relativePath = "$FOLDER_EXERCISE_MEDIA/$fileName",
            fileSizeBytes = opened,
        )
    }

    fun listAllBackupMediaFiles(): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()
        ALLOWED_FOLDERS.forEach { folder ->
            val dir = dirFor(folder)
            dir.listFiles()
                ?.filter { it.isFile }
                ?.sortedBy { it.name }
                ?.forEach { file ->
                    result += "$folder/${file.name}" to file
                }
        }
        return result
    }

    fun deleteRelativeFile(relativePath: String) {
        resolveSafeRelativeFile(relativePath)?.let { runCatching { it.delete() } }
    }

    fun replaceFoldersAtomicallyFromStaging(
        stagingRoot: File,
        folders: Set<String> = ALLOWED_FOLDERS,
    ) {
        folders.intersect(ALLOWED_FOLDERS).forEach { folder ->
            val targetDir = dirFor(folder)
            targetDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
            val stagedDir = File(stagingRoot, folder)
            if (stagedDir.exists() && stagedDir.isDirectory) {
                stagedDir.listFiles()?.filter { it.isFile }?.forEach { src ->
                    src.copyTo(File(targetDir, src.name), overwrite = true)
                }
            }
        }
    }

    fun clearAllMediaFolders() {
        ALLOWED_FOLDERS.forEach { folder ->
            dirFor(folder).listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        }
    }

    companion object {
        const val FOLDER_PROGRESS = "progress_photos"
        const val FOLDER_EXERCISE_MEDIA = "exercise_media"
        const val FOLDER_CHECKINS = "checkin_photos"
        val ALLOWED_FOLDERS = setOf(FOLDER_PROGRESS, FOLDER_EXERCISE_MEDIA, FOLDER_CHECKINS)

        const val MAX_CLOUD_MEDIA_BYTES = 26_214_400L // 25 MB (limite do bucket fit-user-backups)
        const val MAX_LOCAL_MEDIA_BYTES = 52_428_800L // 50 MB limite local de segurança

        fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    if (read > 0) digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun sha256HexBytes(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }

        fun mimeTypeForFileName(fileName: String): String {
            val lower = fileName.lowercase(Locale.ROOT)
            return when {
                lower.endsWith(".json") -> "application/json"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".webp") -> "image/webp"
                lower.endsWith(".gif") -> "image/gif"
                lower.endsWith(".mp4") -> "video/mp4"
                else -> "image/jpeg"
            }
        }
    }
}

sealed interface ImportedExerciseMediaResult {
    data class Success(
        val mediaType: ExerciseMediaType,
        val relativePath: String,
        val fileSizeBytes: Long,
    ) : ImportedExerciseMediaResult

    data class Error(val messagePtBr: String) : ImportedExerciseMediaResult
}
