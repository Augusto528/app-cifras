package com.augusto.cifras.presentation.setlists

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.sync.SetlistShare
import com.augusto.cifras.presentation.viewer.KeepScreenOn
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** QR code do repertório; enquanto está na tela, o outro aparelho pode baixar pelo Wi-Fi. */
@Composable
fun SetlistQrDialog(setlistId: String, name: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var share by remember { mutableStateOf<SetlistShare?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    KeepScreenOn(enabled = true)
    LaunchedEffect(Unit) {
        val host = SetlistShare.wifiAddress()
        if (host == null) {
            problem = "Ligue o Wi-Fi deste aparelho, na mesma rede do outro, e abra o QR code de novo."
            return@LaunchedEffect
        }
        val file = setlistFile(context, context.appContainer.backupRepository, setlistId, name)
        share = file?.let { runCatching { SetlistShare(it, host) }.getOrNull() }
        if (share == null) problem = "Não foi possível preparar o repertório."
    }
    DisposableEffect(Unit) { onDispose { share?.close() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Passar por QR code") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val ready = share
                when {
                    problem != null -> Text(problem.orEmpty())
                    ready == null -> CircularProgressIndicator()
                    else -> {
                        val image = remember(ready) { qrCode(ready.code).asImageBitmap() }
                        Image(
                            image,
                            contentDescription = "QR code do repertório $name",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f).background(Color.White).padding(8.dp),
                        )
                        Text("No outro aparelho, no mesmo Wi-Fi, abra Repertórios, toque em importar e escolha \"Ler QR code\". Deixe esta tela aberta até terminar.")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

private fun qrCode(text: String): Bitmap {
    // Um ponto por quadradinho; a tela amplia sem borrar.
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

/** Abre o leitor de QR code do Google (a câmera é dele, o app não pede permissão). */
fun scanSetlist(context: Context, onCode: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { code -> code.rawValue?.let(onCode) }
        .addOnFailureListener {
            Toast.makeText(context, "Não foi possível abrir o leitor de QR code. Na primeira vez ele precisa de internet para ser baixado.", Toast.LENGTH_LONG).show()
        }
}
