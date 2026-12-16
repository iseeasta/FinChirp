package com.finchirp.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

val InterestOptions = listOf(
    "Anime", "Manga", "Music", "Coding", "Gaming", "Art", "Movies", "Books",
    "Sports", "Travel", "Food", "Fitness", "Photography", "Tech", "Fashion", "Nature",
)

const val MaxInterests = 5

fun parseInterests(s: String): List<String> = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }

/** Optional birthday. Only the age is shown to others, and the app requires 13 or older. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdayField(iso: String?, onChange: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val date = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val label = date?.let { "${DateTimeFormatter.ofPattern("d MMM yyyy").format(it)} · ${Period.between(it, LocalDate.now()).years} years old" } ?: "Birthday (optional)"
    OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(Icons.Default.Cake, null)
        Spacer(Modifier.width(10.dp))
        Text(label, modifier = Modifier.weight(1f))
        if (date != null) TextButton(onClick = { onChange(null) }) { Text("Clear") }
    }
    if (open) {
        val maxYear = LocalDate.now().year - 13
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.of(maxYear - 7, 1, 1)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            yearRange = 1940..maxYear,
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        if (Period.between(d, LocalDate.now()).years >= 13) onChange(d.toString())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun LocationField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.take(40)) },
        label = { Text("Location (optional)") }, leadingIcon = { Icon(Icons.Default.LocationOn, null) },
        singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestPicker(selected: List<String>, onChange: (List<String>) -> Unit) {
    Column {
        Row {
            Text("Interests", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("${selected.size}/$MaxInterests", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InterestOptions.forEach { opt ->
                val on = opt in selected
                FcChip(opt, on) {
                    if (on) onChange(selected - opt) else if (selected.size < MaxInterests) onChange(selected + opt)
                }
            }
        }
    }
}
