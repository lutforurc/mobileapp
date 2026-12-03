package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R

/**
 * The eye at the end of every password field: shows or hides what was typed.
 *
 * Nudged 12dp toward the field's edge. The button's 48dp touch target leaves
 * 12dp of empty space round the 24dp eye, and the field adds its own 14dp, so
 * the eye sat 26dp in from the right while the lock on the left sits 14dp in.
 * The offset moves only the drawing -- the touch target is the same size.
 */
@Composable
fun PasswordToggle(visible: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle, modifier = Modifier.offset(x = 12.dp).size(40.dp)) {
        Icon(
            imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = stringResource(if (visible) R.string.login_hide else R.string.login_show),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
