package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.FlowPreferences
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.BurgundyBright
import com.example.ui.theme.BurgundyContainer
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@Composable
internal fun TaskTitleDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tarea actual") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                placeholder = { Text(stringResource(R.string.timer_task_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("task_title_input"),
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, modifier = Modifier.testTag("confirm_task_title")) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomTagDialog(
    savedCustomTags: List<String>,
    onDismiss: () -> Unit,
    onSelectExisting: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva etiqueta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(24) },
                    placeholder = { Text("Ej. Matemáticas, Backend, Inglés") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tag_input"),
                )
                if (savedCustomTags.isNotEmpty()) {
                    Text(
                        text = "Tus etiquetas guardadas:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        savedCustomTags.forEach { saved ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BlueBellContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, BlueBell.copy(alpha = 0.5f)),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                ) {
                                    Text(
                                        text = saved,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BlueBellBright,
                                        modifier = Modifier
                                            .clickable { onSelectExisting(saved) }
                                            .padding(end = 4.dp),
                                    )
                                    IconButton(
                                        onClick = { onRemoveTag(saved) },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Quitar $saved",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("confirm_custom_tag"),
            ) {
                Text("Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
internal fun DistractionCaptureDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Anotar distracción") },
        text = {
            Column {
                Text(
                    text = "Estaciónala aquí para revisarla en tu descanso sin romper tu flujo actual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(120) },
                    placeholder = { Text("Ej. Revisar correo, buscar tema X…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("distraction_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                modifier = Modifier.testTag("confirm_distraction_button"),
            ) {
                Text("Guardar y seguir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
internal fun TimerSettingsSheet(
    preferences: FlowPreferences,
    isSignedIn: Boolean,
    userEmail: String?,
    hasNotificationPermission: Boolean,
    hasExactAlarmPermission: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSelectRatio: (Int) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Ajustes y Cuenta",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Account status card: Google connected OR local guest mode with optional Google connect
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BlueBellContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = if (isSignedIn) NeonIce else BlueBellBright,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isSignedIn) "Conectado con Google" else "Modo local (sin cuenta)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSignedIn) NeonIce else BlueBellBright,
                        )
                        Text(
                            text = if (isSignedIn) {
                                userEmail?.ifBlank { "Cuenta activa" } ?: "Cuenta activa"
                            } else {
                                "Guardado solo en este dispositivo"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isSignedIn) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = BurgundyBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salir", color = BurgundyBright)
                    }
                } else {
                    TextButton(
                        onClick = onConnectGoogle,
                        modifier = Modifier.testTag("connect_google_button"),
                    ) {
                        Text("Conectar", color = NeonIce, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Proporción de descanso (Trabajo ÷ Divisor)",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(4, "1:4", "Intenso (25%)"),
                Triple(5, "1:5", "Estándar (20%)"),
                Triple(6, "1:6", "Ligero (17%)"),
            ).forEach { (div, ratio, desc) ->
                val selected = preferences.breakRatioDivisor == div
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BlueBellContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (selected) BorderStroke(1.5.dp, BlueBell) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectRatio(div) },
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ratio,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) BlueBellBright else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Meta diaria de enfoque: ${preferences.dailyGoalMinutes} min (${preferences.dailyGoalMinutes / 60}h ${preferences.dailyGoalMinutes % 60}m)",
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = preferences.dailyGoalMinutes.toFloat(),
            onValueChange = { onUpdateDailyGoal(((it / 15f).toInt() * 15).coerceIn(30, 480)) },
            valueRange = 30f..480f,
            steps = 29,
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Vibración al terminar descanso", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = preferences.hapticOnBreakEnd,
                onCheckedChange = onToggleHaptic,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Sonido suave al terminar descanso", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = preferences.soundOnBreakEnd,
                onCheckedChange = onToggleSound,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Background timer reliability card (Notifications & Exact Alarm)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (hasNotificationPermission && hasExactAlarmPermission) {
                NeonIceContainer.copy(alpha = 0.55f)
            } else {
                BurgundyContainer.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                1.dp,
                if (hasNotificationPermission && hasExactAlarmPermission) {
                    NeonIce.copy(alpha = 0.45f)
                } else {
                    BurgundyBright.copy(alpha = 0.5f)
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (hasNotificationPermission) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.Alarm
                        },
                        contentDescription = null,
                        tint = if (hasNotificationPermission && hasExactAlarmPermission) NeonIce else BurgundyBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Temporizador en segundo plano",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    text = when {
                        !hasNotificationPermission -> "Activa las notificaciones para ver el cronómetro en la barra y recibir el aviso de fin de descanso."
                        !hasExactAlarmPermission -> "Permite alarmas exactas para que el fin de descanso suene puntual con la pantalla apagada."
                        else -> "Notificación persistente y alarma puntual activas incluso con el teléfono bloqueado."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!hasNotificationPermission || !hasExactAlarmPermission) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasNotificationPermission) {
                            OutlinedButton(
                                onClick = onRequestNotifications,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("request_notifications_button"),
                            ) {
                                Text("Activar notificaciones")
                            }
                        }
                        if (!hasExactAlarmPermission) {
                            OutlinedButton(
                                onClick = onRequestExactAlarm,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("request_exact_alarm_button"),
                            ) {
                                Text("Alarmas exactas")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onClose,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Listo")
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
