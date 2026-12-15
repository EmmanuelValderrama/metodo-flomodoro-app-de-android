package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.FlowCalculator
import com.example.domain.FlowConstants
import com.example.ui.TimerUiState
import com.example.ui.theme.BlueBell
import com.example.ui.theme.BlueBellBright
import com.example.ui.theme.BlueBellContainer
import com.example.ui.theme.InkBlack
import com.example.ui.theme.NeonIce
import com.example.ui.theme.NeonIceContainer

@Composable
internal fun ReflectionPhaseCard(
    timerState: TimerUiState,
    onQualityChange: (Int) -> Unit,
    onNotesChange: (String) -> Unit,
    onStartBreak: (Long?) -> Unit,
    onSaveWithoutBreak: () -> Unit,
    onDiscard: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = BlueBellContainer,
                border = BorderStroke(1.5.dp, BlueBell),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = BlueBellBright,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "¡Bloque completado!",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Enfocaste ${FlowCalculator.formatTimer(timerState.elapsedFocusSeconds)} en ${timerState.category.label} · ${timerState.subTag}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NeonIceContainer,
                border = BorderStroke(1.dp, NeonIce.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Descanso proporcional (1:${timerState.breakRatioDivisor})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = FlowCalculator.formatTimer(timerState.earnedBreakSeconds),
                            style = MaterialTheme.typography.headlineLarge,
                            color = NeonIce,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Coffee,
                        contentDescription = null,
                        tint = NeonIce,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            AnimatedVisibility(visible = timerState.suggestLongBreak) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onStartBreak(FlowConstants.LONG_BREAK_SECONDS) },
                        enabled = !timerState.isSavingSession,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("start_long_break_button"),
                    ) {
                        Text("Acumulaste +90m seguidos · Tomar descanso largo (20:00)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "¿Qué tan profundo fue tu flujo?",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                (1..5).forEach { rating ->
                    val filled = rating <= timerState.reflectionQuality
                    IconButton(
                        onClick = { onQualityChange(rating) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quality_star_$rating"),
                    ) {
                        Icon(
                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Calidad $rating de 5",
                            tint = if (filled) NeonIce else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = timerState.reflectionNotes,
                onValueChange = onNotesChange,
                label = { Text("Notas o aprendizajes del bloque (opcional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("reflection_notes_input"),
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { onStartBreak(null) },
                enabled = !timerState.isSavingSession,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueBell,
                    contentColor = InkBlack,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_earned_break_button"),
            ) {
                Icon(imageVector = Icons.Filled.Coffee, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (timerState.isSavingSession) {
                        "Guardando…"
                    } else {
                        "Guardar e iniciar descanso (${FlowCalculator.formatTimer(timerState.earnedBreakSeconds)})"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDiscard,
                    enabled = !timerState.isSavingSession,
                    modifier = Modifier.testTag("discard_session_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }

                OutlinedButton(
                    onClick = onSaveWithoutBreak,
                    enabled = !timerState.isSavingSession,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("save_without_break_button"),
                ) {
                    Text(stringResource(R.string.timer_skip_break))
                }
            }
        }
    }
}
