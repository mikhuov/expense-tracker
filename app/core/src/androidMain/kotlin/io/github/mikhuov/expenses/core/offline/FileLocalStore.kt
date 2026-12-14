package io.github.mikhuov.expenses.core.offline

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TEMPORARY_SUFFIX = ".tmp"

class FileLocalStore(appFiles: File) : LocalStore {
    private val root = File(appFiles, "offline")

    override suspend fun read(path: String): String? = withContext(Dispatchers.IO) {
        File(root, path).takeIf { it.isFile }?.readText()
    }

    override suspend fun write(path: String, text: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(root, path)
        try {
            file.parentFile?.mkdirs()
            val temporary = File.createTempFile(file.name, TEMPORARY_SUFFIX, file.parentFile)
            temporary.writeText(text)
            temporary.renameTo(file).also { renamed -> if (!renamed) temporary.delete() }
        } catch (_: IOException) {
            false
        }
    }

    override suspend fun list(folder: String): List<String> = withContext(Dispatchers.IO) {
        File(root, folder).list()?.filterNot { it.endsWith(TEMPORARY_SUFFIX) }.orEmpty()
    }

    override suspend fun delete(folder: String) = withContext(Dispatchers.IO) {
        File(root, folder).deleteRecursively()
        Unit
    }
}
