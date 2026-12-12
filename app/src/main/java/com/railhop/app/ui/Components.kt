package com.railhop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.railhop.app.domain.BookingStatus
import com.railhop.app.domain.BookingRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Teal = Color(0xFF0F766E)
val TealDark = Color(0xFF134E4A)
val Amber = Color(0xFFF59E0B)
val Cream = Color(0xFFFFF8F1)

@Composable
fun RailHopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Teal, onPrimary = Color.White,
            secondary = Amber, background = Cream, surface = Color.White,
            surfaceVariant = Color(0xFFF1E7DA)
        ),
        content = content
    )
}

fun fmtDateTime(ms: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(Date(ms))

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, modifier = modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun StatusChip(label: String, color: Color = Teal) {
    Box(
        Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = color, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold)
    }
}

fun bookingColor(status: BookingStatus): Color = when (status) {
    BookingStatus.DELIVERED, BookingStatus.RATED -> Color(0xFF15803D)
    BookingStatus.REJECTED, BookingStatus.CANCELLED, BookingStatus.EXPIRED -> Color(0xFFB91C1C)
    BookingStatus.DISPUTED -> Color(0xFFB45309)
    BookingStatus.REQUESTED -> Color(0xFFB45309)
    else -> Teal
}

@Composable
fun BookingStatusChip(status: BookingStatus) =
    StatusChip(BookingRules.statusLabel(status), bookingColor(status))

@Composable
fun EmptyState(title: String, body: String) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(
    label: String, value: String, options: List<String>,
    onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    var expanded = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded.value,
        onExpandedChange = { expanded.value = !expanded.value },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded.value) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded.value, onDismissRequest = { expanded.value = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = {
                    onSelect(option); expanded.value = false
                })
            }
        }
    }
}

@Composable
fun LabeledField(
    label: String, value: String, onChange: (String) -> Unit,
    modifier: Modifier = Modifier, placeholder: String = "",
    singleLine: Boolean = true,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
        singleLine = singleLine, keyboardOptions = keyboardOptions,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun RatingText(rating: Double, deliveries: Int) {
    Text(
        if (rating == 0.0) "New carrier · $deliveries deliveries"
        else "★ ${"%.1f".format(rating)} · $deliveries deliveries",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
