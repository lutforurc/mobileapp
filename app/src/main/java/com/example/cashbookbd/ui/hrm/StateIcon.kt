package com.example.cashbookbd.ui.hrm

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.Text

/** Light-card ink, dark-card ink (web StateIcon: text-*-600 / dark:text-*-400). */
private class StateLook(val icon: ImageVector, val light: Color, val dark: Color)

private val EMERALD = Color(0xFF059669) to Color(0xFF34D399)
private val ROSE = Color(0xFFE11D48) to Color(0xFFFB7185)

private val STATE_LOOKS = mapOf(
    "present" to StateLook(Icons.Rounded.CheckCircle, EMERALD.first, EMERALD.second),
    "approved" to StateLook(Icons.Rounded.CheckCircle, EMERALD.first, EMERALD.second),
    "late" to StateLook(Icons.Rounded.Schedule, Color(0xFFD97706), Color(0xFFFBBF24)),
    "early_out" to StateLook(Icons.AutoMirrored.Rounded.Logout, Color(0xFFEA580C), Color(0xFFFB923C)),
    "half_day" to StateLook(Icons.Rounded.Contrast, Color(0xFFC026D3), Color(0xFFE879F9)),
    "absent" to StateLook(Icons.Rounded.Cancel, ROSE.first, ROSE.second),
    "rejected" to StateLook(Icons.Rounded.Cancel, ROSE.first, ROSE.second),
    "leave" to StateLook(Icons.Rounded.BeachAccess, Color(0xFF7C3AED), Color(0xFFA78BFA)),
    "holiday" to StateLook(Icons.Rounded.WbSunny, Color(0xFFCA8A04), Color(0xFFFACC15)),
    "weekly_holiday" to StateLook(Icons.Rounded.CalendarMonth, Color(0xFF64748B), Color(0xFF94A3B8)),
    "pending" to StateLook(Icons.Rounded.HourglassEmpty, Color(0xFFF59E0B), Color(0xFFFCD34D)),
    // A row edited but not saved yet.
    "pending save" to StateLook(Icons.Rounded.Save, Color(0xFF0284C7), Color(0xFF38BDF8)),
)

/**
 * Attendance status / approval as an icon (web StateIcon, 64375b5e). A phone has
 * no hover, so a tap shows the word; a screen reader reads it. An unknown value
 * falls back to the word itself.
 */
@Composable
fun StateIcon(value: String, label: String, modifier: Modifier = Modifier, tappable: Boolean = true) {
    val look = STATE_LOOKS[value.lowercase()]
    if (look == null) {
        Text(label.ifBlank { "-" }, modifier = modifier, style = MaterialTheme.typography.bodySmall)
        return
    }
    val context = LocalContext.current
    val onLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Box(
        modifier
            .semantics { contentDescription = label }
            .then(if (tappable) Modifier.clickable { Toast.makeText(context, label, Toast.LENGTH_SHORT).show() } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(look.icon, contentDescription = null, tint = if (onLight) look.light else look.dark, modifier = Modifier.size(22.dp))
    }
}

/** "half_day" -> "Half Day", the word the icon stands for. */
fun stateWord(value: String): String =
    value.replace('_', ' ').split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }.ifBlank { "-" }

/**
 * Where a row came from (web SourceIcon): a face for the device, a pencil for a
 * hand entry, and a face with a small amber pencil when someone corrected a
 * device row by hand. A tap says which, and who corrected it when.
 */
@Composable
fun SourceIcon(source: String, label: String, corrected: Boolean, modifier: Modifier = Modifier) {
    val face = source.equals("biometric", ignoreCase = true)
    if (!face && !source.equals("manual", ignoreCase = true)) {
        Text(if (source.isBlank()) "—" else label, modifier = modifier, style = MaterialTheme.typography.bodySmall)
        return
    }
    val context = LocalContext.current
    val onLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val amber = if (onLight) Color(0xFFD97706) else Color(0xFFFBBF24)
    val tint = if (face) (if (onLight) EMERALD.first else EMERALD.second) else amber
    Box(
        modifier
            .semantics { contentDescription = label }
            .clickable { Toast.makeText(context, label, Toast.LENGTH_LONG).show() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (face) Icons.Rounded.Face else Icons.Rounded.Edit, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        if (face && corrected) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(13.dp)
                    .background(amber, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = if (onLight) Color.White else Color.Black, modifier = Modifier.size(9.dp))
            }
        }
    }
}
