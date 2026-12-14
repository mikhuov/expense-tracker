package io.github.mikhuov.expenses.core.offline

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringByDeletingLastPathComponent
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class FileLocalStore : LocalStore {
    private val files = NSFileManager.defaultManager
    private val root: String =
        (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String) + "/offline"

    override suspend fun read(path: String): String? = withContext(Dispatchers.IO) {
        NSString.stringWithContentsOfFile("$root/$path", NSUTF8StringEncoding, null)
    }

    override suspend fun write(path: String, text: String): Boolean = withContext(Dispatchers.IO) {
        val full = "$root/$path"
        val folder = NSString.create(string = full).stringByDeletingLastPathComponent
        files.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
        NSString.create(string = text).writeToFile(full, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    }

    override suspend fun list(folder: String): List<String> = withContext(Dispatchers.IO) {
        files.contentsOfDirectoryAtPath("$root/$folder", null)?.map { it as String }.orEmpty()
    }

    override suspend fun delete(folder: String) = withContext(Dispatchers.IO) {
        files.removeItemAtPath("$root/$folder", null)
        Unit
    }
}
