package io.wid.dearby.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.dearbyDialogOutline

/**
 * 연 · 월 고르기. Material 3에는 월만 고르는 부품이 없어(DatePicker는 날짜까지) 연 이동 + 4x3 월 단추 격자로 짠다.
 * 월을 누르면 바로 고른 것이다. [years] 밖으로는 연을 옮길 수 없다. 레이블 [title]은 "시작" · "끝"
 */
@Composable
fun MonthPickerDialog(
    title: String,
    year: Int,
    month: Int,
    years: IntRange,
    onPick: (year: Int, month: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var shown by rememberSaveable { mutableIntStateOf(year.coerceIn(years)) }
    AlertDialog(
        modifier = dearbyDialogOutline(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { shown-- }, enabled = shown > years.first) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(
                                R.string.month_picker_previous_year,
                            ),
                        )
                    }
                    val yearText = stringResource(R.string.year_label, shown)
                    Text(
                        yearText,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                    )
                    IconButton(onClick = { shown++ }, enabled = shown < years.last) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.month_picker_next_year),
                        )
                    }
                }
                for (rowStart in 0 until 12 step 3) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (m in rowStart + 1..rowStart + 3) {
                            val selected = shown == year && m == month
                            val description = stringResource(R.string.year_month_label, shown, m)
                            val modifier = Modifier.weight(1f).height(44.dp)
                                .semantics {
                                    contentDescription = description
                                    role = Role.RadioButton
                                    this.selected = selected
                                }
                            if (selected) {
                                Button(
                                    onClick = { onPick(shown, m) },
                                    modifier = modifier,
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TealFill,
                                        contentColor = OnTealFill,
                                    ),
                                ) { Text(stringResource(R.string.month_label, m)) }
                            } else {
                                TextButton(
                                    onClick = { onPick(shown, m) },
                                    modifier = modifier,
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(0.dp),
                                ) { Text(stringResource(R.string.month_label, m)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
