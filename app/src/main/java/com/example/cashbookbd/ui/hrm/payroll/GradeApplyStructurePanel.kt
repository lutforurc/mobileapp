package com.example.cashbookbd.ui.hrm.payroll

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.HrmMonthField
import com.example.cashbookbd.ui.reports.model.MonthYear
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The web Grade form's "put everyone already in this grade on its structure"
 * panel (AddGrade.tsx:151-195): a month picker plus "Apply to employees", which
 * posts hrms/grades/{id}/apply-structure with effective_from = the month's 1st.
 * Shown by HrmCrudFormScreen only when the grade has an id and a structure_id.
 */
@Composable
fun GradeApplyStructurePanel(
    gradeId: String,
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember { ServiceLocator.provideHrmRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var month by remember { mutableStateOf(MonthYear.current()) }
    var applying by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(12.dp),
    ) {
        Text(
            "Put this grade's employees on the structure",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Every active employee in this grade gets a new salary from the 1st of the month chosen; months before it are not touched.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        HrmMonthField(
            label = "From month",
            value = month,
            onSelected = { month = it; message = null; error = null },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            text = "Apply to employees",
            onClick = {
                applying = true
                message = null
                error = null
                scope.launch {
                    val effectiveFrom = String.format(Locale.US, "%04d-%02d-01", month.year, month.month)
                    when (val result = repository.gradeApplyStructure(gradeId, effectiveFrom)) {
                        is Resource.Success -> message = result.data
                        is Resource.Error -> {
                            error = result.message.ifBlank { "Could not apply the structure" }
                            if (result.isUnauthorized) onSessionExpired()
                        }
                        Resource.Loading -> Unit
                    }
                    applying = false
                }
            },
            enabled = !applying,
            isLoading = applying,
            modifier = Modifier.fillMaxWidth(),
        )
        (error ?: message)?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
