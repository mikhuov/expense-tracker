package io.github.mikhuov.expenses.core.offline

interface LocalStore {
    suspend fun read(path: String): String?

    suspend fun write(path: String, text: String): Boolean

    suspend fun list(folder: String): List<String>

    suspend fun delete(folder: String)
}

internal class UserFiles(private val store: LocalStore, private val userId: String) {
    suspend fun read(name: String): String? = store.read("$userId/$name")

    suspend fun write(name: String, text: String): Boolean = store.write("$userId/$name", text)

    suspend fun names(): List<String> = store.list(userId)

    suspend fun deleteAll() {
        store.delete(userId)
    }
}

suspend fun LocalStore.keepOnly(userId: String) {
    list("").filter { it != userId }.forEach { delete(it) }
}
