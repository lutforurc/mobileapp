package com.example.cashbookbd.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/** IMEIs in a serial box: spaces, new lines and commas all separate them, as on the server. */
internal fun splitSerials(value: String): List<String> =
    value.trim().split(Regex("[,\\s]+")).filter { it.isNotBlank() }

/** [value] with [scanned] on a line of its own; one already there is not added twice. */
internal fun addSerial(value: String, scanned: String): String {
    val serial = scanned.trim()
    return if (serial.isEmpty() || serial in splitSerials(value)) value
    else listOf(value.trim(), serial).filter { it.isNotEmpty() }.joinToString("\n")
}

/** The IMEI / serial box of a product line: one serial per line, typed or read by the camera. */
@Composable
fun SerialNumberField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    // The scan returns after a while: add to what the box holds by then.
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        multiline = true,
        modifier = modifier.fillMaxWidth(),
        trailingIcon = { ScanSerialButton { change(addSerial(current, it)) } },
    )
}

/**
 * Reads one IMEI / serial with the camera. The scanner is Google Play services'
 * own screen, so the app asks for no camera permission. A retail barcode
 * (EAN/UPC) is not read: a phone's box prints one beside its IMEIs, and it is
 * the model, not the piece.
 */
@Composable
fun ScanSerialButton(onScanned: (String) -> Unit) {
    val context = LocalContext.current
    RowIconButton(Icons.Rounded.QrCodeScanner, stringResource(R.string.serial_scan)) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39, Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_ITF, Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX,
            )
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { onScanned(it.rawValue.orEmpty().trim()) }
            .addOnFailureListener { Toast.makeText(context, R.string.serial_scan_failed, Toast.LENGTH_LONG).show() }
    }
}
