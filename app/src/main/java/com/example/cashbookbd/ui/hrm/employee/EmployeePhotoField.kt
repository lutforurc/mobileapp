package com.example.cashbookbd.ui.hrm.employee

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors

/**
 * The employee's photo (web EmployeePhotoField.tsx): the one on file, or the
 * one just picked, passport-sized as it sits on the ID card, and a button to
 * choose another. The upload happens with the step's save.
 */
@Composable
fun EmployeePhotoField(
    photoPath: String,
    pickedUri: Uri?,
    pickedName: String?,
    onPicked: (Uri) -> Unit,
) {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(onPicked)
    }
    val preview: Any? = pickedUri ?: photoPath.takeIf { it.isNotBlank() }?.let(::employeePhotoUrl)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Photo", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (preview != null) {
                // About 25 x 30 mm, as on the ID card.
                AsyncImage(
                    model = preview,
                    contentDescription = "Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 72.dp, height = 88.dp),
                )
            }
            SecondaryButton(
                text = if (preview == null) "Choose photo" else "Change photo",
                onClick = { pick.launch("image/*") },
                compact = true,
            )
        }
        pickedName?.let {
            Text(
                "Chosen: $it — uploaded with the save.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        Text(
            "JPG, PNG or WEBP, up to 3 MB. Prints on the ID card.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
    }
}

/**
 * A stored path as a URL, as the web's resolveAssetUrl: any `public/` is
 * stripped, then put back unless the API runs locally (`images/emp_image/…`).
 */
internal fun employeePhotoUrl(path: String): String {
    if (Regex("^(https?:|data:)", RegexOption.IGNORE_CASE).containsMatchIn(path)) return path
    val origin = com.example.cashbookbd.core.ServerConfig.webOrigin
    val local = Regex("//(localhost|127\\.0\\.0\\.1|10\\.0\\.2\\.2|cashbook_api\\.test)(:\\d+)?$").containsMatchIn(origin)
    val clean = path.trimStart('/').removePrefix("public/")
    return "$origin/${if (local) "" else "public/"}$clean"
}
