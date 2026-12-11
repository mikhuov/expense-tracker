package io.github.mikhuov.expenses.support

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import io.github.mikhuov.expenses.features.settings.ExportFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val CSV_TYPE = "text/csv"
private const val EXPORT_FOLDER = "exports"
private const val PROVIDER_SUFFIX = ".files"

// File managers label CSV files inconsistently, so the picker also offers plain text and spreadsheet files.
private val PICKABLE_TYPES = arrayOf("text/*", "application/csv", "application/vnd.ms-excel")

@Composable
fun FilePicker(isOpen: Boolean, onChosen: (String?) -> Unit, onClosed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLaunched by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        isLaunched = false
        if (uri == null) onClosed() else scope.launch { onChosen(readText(context, uri)) }
    }
    LaunchedEffect(isOpen) {
        if (isOpen && !isLaunched) {
            isLaunched = true
            launcher.launch(PICKABLE_TYPES)
        }
    }
}

@Composable
fun FileSharer(file: ExportFile?, onShown: () -> Unit, onFailed: () -> Unit, onLeft: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        onDispose(onLeft)
    }
    LaunchedEffect(file) {
        val shared = file ?: return@LaunchedEffect
        val uri = withContext(Dispatchers.IO) { saved(context, shared) }
        if (uri == null) {
            onFailed()
            return@LaunchedEffect
        }
        onShown()
        val send = Intent(Intent.ACTION_SEND)
            .setType(CSV_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, shared.name))
    }
}

private suspend fun readText(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.decodeToString(throwOnInvalidSequence = true)
    } catch (_: IOException) {
        null
    }
}

private fun saved(context: Context, file: ExportFile): Uri? = try {
    val folder = File(context.cacheDir, EXPORT_FOLDER)
    folder.deleteRecursively()
    folder.mkdirs()
    val saved = File(folder, file.name).apply { writeText(file.text) }
    FileProvider.getUriForFile(context, context.packageName + PROVIDER_SUFFIX, saved)
} catch (_: IOException) {
    null
}
