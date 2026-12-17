package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FlowLocations
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.InkBorder
import com.example.ui.theme.InkSurfaceElevated
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@Composable
internal fun ReflectionLocationSelector(
    selectedLocation: String,
    rememberedLocations: List<String>,
    lastSavedLocation: String,
    onSelectLocation: (String) -> Unit,
    onAddCustomLocation: (String) -> Unit,
    onRemoveCustomLocation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val orderedLocations = remember(rememberedLocations, selectedLocation, lastSavedLocation) {
        buildList {
            if (selectedLocation.isNotBlank()) add(selectedLocation)
            if (lastSavedLocation.isNotBlank() && none { it.equals(lastSavedLocation, ignoreCase = true) }) {
                add(lastSavedLocation)
            }
            rememberedLocations.forEach { loc ->
                if (none { it.equals(loc, ignoreCase = true) }) {
                    add(loc)
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = NeonIce,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "¿Dónde te concentraste?",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (selectedLocation.isNotBlank()) {
                Text(
                    text = "Se guardará para la próxima",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonIce,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            orderedLocations.forEach { place ->
                val isSelected = selectedLocation.equals(place, ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) NeonIceContainer else InkSurfaceElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) NeonIce else InkBorder,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onSelectLocation(if (isSelected) "" else place)
                        }
                        .testTag("reflection_location_${place.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = locationIcon(place),
                            contentDescription = null,
                            tint = if (isSelected) NeonIce else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = place,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) NeonIce else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BlueBellContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.5f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showAddDialog = true }
                    .testTag("add_custom_location_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddLocationAlt,
                        contentDescription = "Agregar nuevo lugar",
                        tint = BlueBellBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Nuevo lugar",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlueBellBright,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        CustomLocationDialog(
            savedLocations = orderedLocations,
            onDismiss = { showAddDialog = false },
            onSelectExisting = {
                onSelectLocation(it)
                showAddDialog = false
            },
            onRemoveLocation = onRemoveCustomLocation,
            onSave = { newPlace ->
                onAddCustomLocation(newPlace)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun CustomLocationDialog(
    savedLocations: List<String>,
    onDismiss: () -> Unit,
    onSelectExisting: (String) -> Unit,
    onRemoveLocation: (String) -> Unit,
    onSave: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lugar de concentración") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Guarda el espacio donde trabajaste para seleccionarlo rápido y comparar dónde rindes mejor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(FlowLocations.MAX_LOCATION_LENGTH) },
                    label = { Text("Ej: Sala de estudio, Café Central…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_location_input"),
                )
                if (savedLocations.isNotEmpty()) {
                    Text(
                        text = "Lugares guardados:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        savedLocations.forEach { loc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectExisting(loc) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = locationIcon(loc),
                                        contentDescription = null,
                                        tint = NeonIce,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(loc, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(
                                    onClick = { onRemoveLocation(loc) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Quitar $loc",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (input.isNotBlank()) onSave(input) },
                enabled = input.isNotBlank(),
                modifier = Modifier.testTag("save_custom_location_button"),
            ) {
                Text("Guardar lugar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

internal fun locationIcon(place: String): ImageVector {
    val lower = place.lowercase()
    return when {
        "casa" in lower || "hogar" in lower || "cuarto" in lower || "habit" in lower -> Icons.Filled.Home
        "biblio" in lower || "sala" in lower -> Icons.Filled.LocalLibrary
        "caf" in lower || "coffee" in lower -> Icons.Filled.LocalCafe
        "oficina" in lower || "trabajo" in lower || "cowork" in lower -> Icons.Filled.BusinessCenter
        "univ" in lower || "facultad" in lower || "clase" in lower || "escuela" in lower -> Icons.Filled.School
        else -> Icons.Filled.LocationOn
    }
}
