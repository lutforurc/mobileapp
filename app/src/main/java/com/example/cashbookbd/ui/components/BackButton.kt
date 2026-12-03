package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The top bar's back button: a bold arrow in the app's primary colour, nothing
 * behind it. One definition — its look changes here for every page.
 */
@Composable
fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The arrow's colour; the shell passes the gradient's ink. */
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    // Narrower than the 48dp default so the title sits close to the arrow.
    IconButton(onClick = onClick, modifier = modifier.width(40.dp)) {
        Icon(
            LongBackArrow,
            contentDescription = "Back",
            tint = tint,
            modifier = Modifier.size(30.dp),
        )
    }
}

/** A back arrow with a longer shaft than Material's, drawn as round-capped strokes. */
private val LongBackArrow: ImageVector by lazy {
    ImageVector.Builder("LongBackArrow", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // Shaft.
            moveTo(19.5f, 12f)
            lineTo(2f, 12f)
            // Head.
            moveTo(6.5f, 7.5f)
            lineTo(2f, 12f)
            lineTo(6.5f, 16.5f)
        }
    }.build()
}
