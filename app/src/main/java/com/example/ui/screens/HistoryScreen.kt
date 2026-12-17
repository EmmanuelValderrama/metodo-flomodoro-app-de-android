package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.HistoryFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<FlowSession>,
    selectedFilter: HistoryFilter,
    searchQuery: String,
    breakRatioDivisor: Int,
    customTags: List<String>,
    rememberedLocations: List<String>,
    lastLocation: String,
    isSignedIn: Boolean,
    onSelectFilter: (HistoryFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onAddManualSession: (
        taskTitle: String,
        category: FlowCategory,
        subTag: String,
        focusMinutes: Int,
        breakMinutes: Int,
        focusQuality: Int,
        notes: String,
        location: String,
    ) -> Unit,
    onDeleteSession: (FlowSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<FlowSession?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = if (isSignedIn) {
                        "${sessions.size} bloques sincronizados en tu cuenta"
                    } else {
                        "${sessions.size} bloques guardados en este dispositivo"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.history_search_placeholder)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(imageVector = Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter == selectedFilter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("history_filter_${filter.name}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.history_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sessions, key = { it.stableKey }) { session ->
                            SessionHistoryCard(
                                session = session,
                                onRequestDelete = { pendingDeleteSession = session },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_manual_session_fab"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.history_add_manual),
            )
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ManualSessionSheet(
                breakRatioDivisor = breakRatioDivisor,
                customTags = customTags,
                rememberedLocations = rememberedLocations,
                lastLocation = lastLocation,
                onDismiss = { showAddSheet = false },
                onSave = { title, cat, tag, focusMin, breakMin, quality, notes, location ->
                    onAddManualSession(title, cat, tag, focusMin, breakMin, quality, notes, location)
                    showAddSheet = false
                },
            )
        }
    }

    pendingDeleteSession?.let { targetSession ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSession = null },
            title = { Text("Eliminar sesión") },
            text = { Text("¿Deseas borrar este bloque de tu historial y estadísticas?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(targetSession)
                        pendingDeleteSession = null
                    },
                    modifier = Modifier.testTag("confirm_delete_session"),
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSession = null }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun SessionHistoryCard(
    session: FlowSession,
    onRequestDelete: () -> Unit,
) {
    val isStudy = session.category == FlowCategory.STUDY
    val accent = if (isStudy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val dateText = remember(session.endedAtMillis) {
        val fmt = SimpleDateFormat("dd MMM · HH:mm", Locale("es", "ES"))
        fmt.format(Date(session.endedAtMillis))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("session_card_${session.stableKey}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isStudy) Icons.Filled.School else Icons.Filled.Work,
                                contentDescription = session.category.label,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = session.taskTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$dateText · ${session.category.label} · ${session.subTag}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_session_${session.stableKey}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Eliminar sesión",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetricPill(
                    text = "Flujo ${FlowCalculator.formatDurationHuman(session.focusSeconds)}",
                    container = accent.copy(alpha = 0.12f),
                    content = accent,
                )
                MetricPill(
                    text = if (session.actualBreakSeconds > 0L) {
                        "Desc. ${FlowCalculator.formatDurationHuman(session.actualBreakSeconds)}"
                    } else {
                        "Sin descanso"
                    },
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    content = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MetricPill(
                    text = "★ ${session.focusQuality}/5",
                    container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                if (session.distractionCount > 0) {
                    MetricPill(
                        text = "${session.distractionCount} dist.",
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (session.location.isNotBlank()) {
                    MetricPill(
                        text = session.location,
                        container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (session.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = session.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = container,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ManualSessionSheet(
    breakRatioDivisor: Int,
    customTags: List<String>,
    rememberedLocations: List<String>,
    lastLocation: String,
    onDismiss: () -> Unit,
    onSave: (
        taskTitle: String,
        category: FlowCategory,
        subTag: String,
        focusMinutes: Int,
        breakMinutes: Int,
        focusQuality: Int,
        notes: String,
        location: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FlowCategory.STUDY) }
    var subTag by remember { mutableStateOf(FlowCategory.STUDY.defaultTags.first()) }
    var focusMinutesText by remember { mutableStateOf("40") }
    var breakMinutesText by remember { mutableStateOf("8") }
    var quality by remember { mutableIntStateOf(4) }
    var notes by remember { mutableStateOf("") }
    var location by remember { mutableStateOf(lastLocation) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.history_add_manual),
            style = MaterialTheme.typography.headlineMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowCategory.entries.forEach { cat ->
                val selected = cat == category
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            category = cat
                            subTag = cat.defaultTags.first()
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(cat.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(80) },
            label = { Text("Tarea o tema") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("manual_title_input"),
        )

        val manualTagOptions = remember(category, customTags) {
            (customTags + category.defaultTags).distinct()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            manualTagOptions.forEach { tag ->
                FilterChip(
                    selected = subTag.equals(tag, ignoreCase = true),
                    onClick = { subTag = tag },
                    label = { Text(tag) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = focusMinutesText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    focusMinutesText = filtered
                    val mins = filtered.toIntOrNull() ?: 0
                    if (mins > 0) {
                        breakMinutesText = (mins / breakRatioDivisor).coerceAtLeast(1).toString()
                    }
                },
                label = { Text("Enfoque (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("manual_focus_minutes"),
            )
            OutlinedTextField(
                value = breakMinutesText,
                onValueChange = { breakMinutesText = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Descanso (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("manual_break_minutes"),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Calidad del enfoque:", style = MaterialTheme.typography.labelLarge)
            Row {
                (1..5).forEach { star ->
                    IconButton(onClick = { quality = star }) {
                        Icon(
                            imageVector = if (star <= quality) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Estrella $star",
                            tint = if (star <= quality) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rememberedLocations.forEach { place ->
                FilterChip(
                    selected = location.equals(place, ignoreCase = true),
                    onClick = { location = if (location.equals(place, ignoreCase = true)) "" else place },
                    label = { Text(place) },
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(250) },
            label = { Text("Notas (opcional)") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val focusMins = (focusMinutesText.toIntOrNull() ?: 25).coerceIn(1, 480)
                    val breakMins = (breakMinutesText.toIntOrNull() ?: 0).coerceIn(0, 120)
                    onSave(title, category, subTag, focusMins, breakMins, quality, notes, location)
                },
                modifier = Modifier.testTag("save_manual_session_button"),
            ) {
                Text("Guardar sesión")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
