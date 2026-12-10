package com.abacatudo.fit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateCalculatorDialog(
    initialTargetWeightKg: Double?,
    onDismiss: () -> Unit,
    onApplyTargetWeight: ((Double) -> Unit)? = null,
) {
    val extras = LocalAbacatudoFitColors.current
    val initialWeight = initialTargetWeightKg?.takeIf { it > 0.0 } ?: 60.0
    var targetInput by remember(initialTargetWeightKg) {
        mutableStateOf(if (initialWeight % 1.0 == 0.0) initialWeight.toInt().toString() else initialWeight.toString())
    }
    var barInput by remember { mutableStateOf("20") }

    val targetKg = targetInput.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: 0.0
    val barKg = barInput.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 20.0
    val breakdown = remember(targetKg, barKg) {
        WorkoutCalculators.computeBarbellPlates(targetWeightKg = targetKg, barWeightKg = barKg)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = { Icon(Icons.Outlined.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Calculadora de anilhas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = { Text("Total (kg)") },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = barInput,
                        onValueChange = { barInput = it },
                        label = { Text("Barra (kg)") },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20.0, 12.0, 10.0, 8.0).forEach { presetBar ->
                        FilterChip(
                            selected = kotlin.math.abs(barKg - presetBar) < 0.05,
                            onClick = { barInput = presetBar.toInt().toString() },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text("Barra ${presetBar.toInt()} kg") },
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-5.0, -2.5, 2.5, 5.0).forEach { delta ->
                        val label = if (delta > 0) "+${formatDecimalPtBr(delta)}" else formatDecimalPtBr(delta)
                        Surface(
                            onClick = {
                                val next = (targetKg + delta).coerceIn(0.0, 500.0)
                                targetInput = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "$label kg",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Prévia visual simétrica da barra + anilhas
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, extras.cardBorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            // Lado esquerdo (espelhado)
                            breakdown.perSidePlatesKg.reversed().take(7).forEach { plate ->
                                PlateBarBlock(plate)
                                Spacer(Modifier.width(2.dp))
                            }
                            // Haste central da barra
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)),
                            )
                            // Lado direito
                            breakdown.perSidePlatesKg.take(7).forEach { plate ->
                                Spacer(Modifier.width(2.dp))
                                PlateBarBlock(plate)
                            }
                        }

                        Text(
                            text = if (breakdown.perSidePlatesKg.isEmpty()) {
                                "Apenas a barra (${formatDecimalPtBr(breakdown.barWeightKg)} kg)"
                            } else {
                                val grouped = breakdown.perSidePlatesKg
                                    .groupingBy { it }
                                    .eachCount()
                                    .entries
                                    .joinToString(" + ") { (kg, count) -> "${count}× ${formatDecimalPtBr(kg)} kg" }
                                "Por lado: $grouped"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Total montado: ${formatDecimalPtBr(breakdown.achievedWeightKg)} kg" +
                                if (breakdown.remainderKg > 0.05) {
                                    " (faltam ${formatDecimalPtBr(breakdown.remainderKg)} kg)"
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (breakdown.remainderKg > 0.05) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (onApplyTargetWeight != null) {
                Button(
                    onClick = {
                        onApplyTargetWeight(breakdown.achievedWeightKg)
                        onDismiss()
                    },
                    enabled = breakdown.achievedWeightKg > 0.0,
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Aplicar ${formatDecimalPtBr(breakdown.achievedWeightKg)} kg") }
            } else {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        },
        dismissButton = {
            if (onApplyTargetWeight != null) {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        },
    )
}

@Composable
private fun PlateBarBlock(weightKg: Double) {
    val heightDp = when {
        weightKg >= 20.0 -> 44.dp
        weightKg >= 15.0 -> 38.dp
        weightKg >= 10.0 -> 33.dp
        weightKg >= 5.0 -> 28.dp
        else -> 22.dp
    }
    val color = when {
        weightKg >= 20.0 -> MaterialTheme.colorScheme.primary
        weightKg >= 10.0 -> MaterialTheme.colorScheme.secondary
        weightKg >= 5.0 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = Modifier
            .size(width = 8.dp, height = heightDp)
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
}
