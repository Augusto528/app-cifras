package com.augusto.cifras.presentation.importflow

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.augusto.cifras.importer.scan.OcrLayout
import com.augusto.cifras.importer.scan.OcrWord
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Lê a cifra de uma foto (câmera ou galeria) ou de um PDF. O reconhecimento de texto roda no
 * próprio aparelho, sem internet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanButtons(scanning: Boolean, onStart: () -> Unit, onText: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val run: (suspend () -> String) -> Unit = { block ->
        onStart()
        scope.launch { onText(runCatching { block() }.getOrNull()) }
    }
    val photoFile = remember { File(File(context.cacheDir, "scans").apply { mkdirs() }, "foto.jpg") }
    val photoUri = remember { FileProvider.getUriForFile(context, context.packageName + ".files", photoFile) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) run { scanImage(context, photoUri) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) run { scanImage(context, uri) }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run { scanPdf(context, uri) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { camera.launch(photoUri) }, enabled = !scanning) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null)
            Text("Fotografar cifra", modifier = Modifier.padding(start = 6.dp))
        }
        OutlinedButton(
            onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !scanning,
        ) {
            Icon(Icons.Filled.Image, contentDescription = null)
            Text("Foto da galeria", modifier = Modifier.padding(start = 6.dp))
        }
        OutlinedButton(onClick = { pdf.launch(arrayOf("application/pdf")) }, enabled = !scanning) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Text("PDF de cifra", modifier = Modifier.padding(start = 6.dp))
        }
        if (scanning) CircularProgressIndicator(Modifier.size(32.dp))
    }
}

private suspend fun scanImage(context: Context, uri: Uri): String =
    OcrLayout.toText(recognize(InputImage.fromFilePath(context, uri)))

/** Lê até [MAX_PDF_PAGES] páginas; cada página vira um trecho separado por linha em branco. */
private suspend fun scanPdf(context: Context, uri: Uri): String {
    val pages = withContext(Dispatchers.IO) {
        val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: error("sem acesso")
        fd.use {
            PdfRenderer(it).use { renderer ->
                (0 until minOf(renderer.pageCount, MAX_PDF_PAGES)).map { i ->
                    renderer.openPage(i).use { page ->
                        val width = 1800
                        val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }
    }
    return pages.map { bmp -> OcrLayout.toText(recognize(InputImage.fromBitmap(bmp, 0))).also { bmp.recycle() } }
        .filter { it.isNotBlank() }
        .joinToString("\n\n")
}

private suspend fun recognize(image: InputImage): List<OcrWord> = suspendCancellableCoroutine { cont ->
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    client.process(image)
        .addOnSuccessListener { result ->
            val words = result.textBlocks.flatMap { it.lines }.flatMap { it.elements }.mapNotNull { e ->
                val box = e.boundingBox ?: return@mapNotNull null
                OcrWord(e.text, box.left, box.top, box.right, box.bottom)
            }
            client.close()
            cont.resume(words)
        }
        .addOnFailureListener { e -> client.close(); cont.resumeWithException(e) }
}

private const val MAX_PDF_PAGES = 6
