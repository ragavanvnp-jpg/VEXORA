package com.vexora.app.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.vexora.app.R

/**
 * Barcode scanning without extra dependencies: uses an installed scanner
 * app (ZXing / Barcode Scanner intent) when present. Manual barcode entry
 * always works; in-app camera scanning needs ML Kit/CameraX which are not
 * bundled in this build.
 * Returns a launcher function to start scanning.
 */
@Composable
fun rememberBarcodeScanner(onScanned: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val code = result.data?.getStringExtra("SCAN_RESULT")?.trim().orEmpty()
        if (code.isNotEmpty()) onScanned(code)
    }
    return remember {
        {
            val intent = Intent("com.google.zxing.client.android.SCAN").apply {
                putExtra("SCAN_MODE", "PRODUCT_MODE")
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                launcher.launch(intent)
            } else {
                Toast.makeText(
                    context,
                    context.getString(R.string.enter_barcode),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
