package com.abacatudo.fit.ui.screens.treinar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.domain.calc.EquipmentProfileOption
import com.abacatudo.fit.domain.calc.ExperienceLevelOption
import com.abacatudo.fit.domain.calc.GeneratedWorkoutPlan
import com.abacatudo.fit.domain.calc.WorkoutGeneratorRequest
import com.abacatudo.fit.domain.calc.WorkoutGoalOption
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitPillBadge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiWorkoutWizardDialog(
    isGenerating: Boolean,
    generatedPlan: GeneratedWorkoutPlan?,
    onDismiss: () -> Unit,
    onGenerate: (WorkoutGeneratorRequest) -> Unit,
    onSavePlan: (GeneratedWorkoutPlan) -> Unit,
    onResetPlan: () -> Unit,
) {
    var goal by remember { mutableStateOf(WorkoutGoalOption.HYPERTROPHY) }
    var level by remember { mutableStateOf(ExperienceLevelOption.INTERMEDIATE) }
    var daysPerWeek by remember { mutableIntStateOf(4) }
    var durationMin by remember { mutableIntStateOf(60) }
    var equipment by remember { mutableStateOf(EquipmentProfileOption.FULL_GYM) }
    var focusNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(if (generatedPlan == null) "Gerar ficha inteligente" else generatedPlan.splitLabel)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (generatedPlan == null) {
                    Text("Objetivo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        WorkoutGoalOption.entries.forEach { opt ->
                            FilterChip(
                                selected = goal == opt,
                                onClick = { goal = opt },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(opt.labelPtBr) },
                            )
                        }
                    }

                    Text("Experiência", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ExperienceLevelOption.entries.forEach { opt ->
                            FilterChip(
                                selected = level == opt,
                                onClick = { level = opt },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(opt.labelPtBr) },
                            )
                        }
                    }

                    Text("Dias por semana", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (2..6).forEach { d ->
                            FilterChip(
                                selected = daysPerWeek == d,
                                onClick = { daysPerWeek = d },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("${d}x") },
                            )
                        }
                    }

                    Text("Duração por treino", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(30, 45, 60, 75).forEach { min ->
                            FilterChip(
                                selected = durationMin == min,
                                onClick = { durationMin = min },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text("${min} min") },
                            )
                        }
                    }

                    Text("Equipamentos disponíveis", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EquipmentProfileOption.entries.forEach { opt ->
                            FilterChip(
                                selected = equipment == opt,
                                onClick = { equipment = opt },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(opt.labelPtBr) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = focusNote,
                        onValueChange = { focusNote = it.take(120) },
                        label = { Text("Foco extra (opcional)") },
                        placeholder = { Text("Ex.: costas, ombros, glúteo...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    generatedPlan.notice?.takeIf { it.isNotBlank() }?.let { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    Text(
                        text = generatedPlan.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    generatedPlan.days.forEach { day ->
                        FitCard {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = day.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FitPillBadge(text = "${day.exercises.size} exerc.")
                                }
                                if (day.description.isNotBlank()) {
                                    Text(
                                        text = day.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                day.exercises.forEach { ex ->
                                    Text(
                                        text = "• ${ex.name} — ${ex.targetSetsCount}×${ex.targetRepsLabel} (${ex.restSec}s)",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (generatedPlan == null) {
                Button(
                    onClick = {
                        onGenerate(
                            WorkoutGeneratorRequest(
                                goal = goal.rawValue,
                                level = level.rawValue,
                                daysPerWeek = daysPerWeek,
                                durationMin = durationMin,
                                equipment = equipment.rawValue,
                                focusNote = focusNote.trim().ifBlank { null },
                            ),
                        )
                    },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Gerar ficha")
                    }
                }
            } else {
                Button(
                    onClick = { onSavePlan(generatedPlan) },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Salvar ${generatedPlan.days.size} ficha(s)")
                }
            }
        },
        dismissButton = {
            if (generatedPlan == null) {
                TextButton(onClick = onDismiss, enabled = !isGenerating) { Text("Cancelar") }
            } else {
                TextButton(onClick = onResetPlan) { Text("Ajustar") }
            }
        },
    )
}
