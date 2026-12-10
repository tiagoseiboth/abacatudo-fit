package com.abacatudo.fit.ui.illustration

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors

/** Mapa muscular vetorial (Frente + Costas) destacando grupo primário e secundários. */
@Composable
fun MuscleMapDiagram(
    primaryMuscle: MuscleGroup,
    secondaryMuscles: List<MuscleGroup>,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    val baseBodyColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val cardioGlow = MaterialTheme.colorScheme.tertiary

    fun colorFor(group: MuscleGroup): Color = when {
        group == primaryMuscle -> if (group == MuscleGroup.CARDIO) cardioGlow else primaryColor
        group in secondaryMuscles -> secondaryColor
        else -> baseBodyColor
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalAbacatudoFitColors.current.cardBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Mapa muscular",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size(116.dp, 168.dp)) {
                        drawFrontSilhouette(
                            baseColor = baseBodyColor,
                            outline = outlineColor,
                            chest = colorFor(MuscleGroup.CHEST),
                            shoulders = colorFor(MuscleGroup.SHOULDERS),
                            biceps = colorFor(MuscleGroup.BICEPS),
                            forearms = colorFor(MuscleGroup.FOREARMS),
                            core = colorFor(MuscleGroup.CORE),
                            quads = colorFor(MuscleGroup.QUADS),
                            calves = colorFor(MuscleGroup.CALVES),
                            cardioActive = primaryMuscle == MuscleGroup.CARDIO || primaryMuscle == MuscleGroup.MOBILITY,
                            cardioColor = if (primaryMuscle == MuscleGroup.CARDIO) cardioGlow else primaryColor.copy(alpha = 0.35f),
                        )
                    }
                    Text("Frente", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size(116.dp, 168.dp)) {
                        drawBackSilhouette(
                            baseColor = baseBodyColor,
                            outline = outlineColor,
                            shoulders = colorFor(MuscleGroup.SHOULDERS),
                            back = colorFor(MuscleGroup.BACK),
                            triceps = colorFor(MuscleGroup.TRICEPS),
                            forearms = colorFor(MuscleGroup.FOREARMS),
                            posteriorGlutes = colorFor(MuscleGroup.POSTERIOR_GLUTES),
                            calves = colorFor(MuscleGroup.CALVES),
                        )
                    }
                    Text("Costas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendChip(color = primaryColor, label = "Primário: ${primaryMuscle.labelPtBr}")
                if (secondaryMuscles.isNotEmpty()) {
                    LegendChip(
                        color = secondaryColor,
                        label = "Secundários (${secondaryMuscles.size})",
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(modifier = Modifier.size(10.dp)) {
            drawCircle(color = color)
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun DrawScope.drawFrontSilhouette(
    baseColor: Color,
    outline: Color,
    chest: Color,
    shoulders: Color,
    biceps: Color,
    forearms: Color,
    core: Color,
    quads: Color,
    calves: Color,
    cardioActive: Boolean,
    cardioColor: Color,
) {
    val w = size.width
    val h = size.height
    // Cabeça e pescoço
    drawCircle(color = baseColor, radius = w * 0.11f, center = Offset(w * 0.5f, h * 0.09f))
    drawRoundRect(baseColor, Offset(w * 0.44f, h * 0.15f), Size(w * 0.12f, h * 0.05f), CornerRadius(6f))
    // Ombros
    drawRoundRect(shoulders, Offset(w * 0.24f, h * 0.20f), Size(w * 0.14f, h * 0.10f), CornerRadius(14f))
    drawRoundRect(shoulders, Offset(w * 0.62f, h * 0.20f), Size(w * 0.14f, h * 0.10f), CornerRadius(14f))
    // Peito
    drawRoundRect(chest, Offset(w * 0.37f, h * 0.21f), Size(w * 0.125f, h * 0.11f), CornerRadius(10f))
    drawRoundRect(chest, Offset(w * 0.505f, h * 0.21f), Size(w * 0.125f, h * 0.11f), CornerRadius(10f))
    // Core / Abdômen
    drawRoundRect(core, Offset(w * 0.39f, h * 0.33f), Size(w * 0.22f, h * 0.17f), CornerRadius(10f))
    // Bíceps
    drawRoundRect(biceps, Offset(w * 0.21f, h * 0.30f), Size(w * 0.11f, h * 0.13f), CornerRadius(10f))
    drawRoundRect(biceps, Offset(w * 0.68f, h * 0.30f), Size(w * 0.11f, h * 0.13f), CornerRadius(10f))
    // Antebraços
    drawRoundRect(forearms, Offset(w * 0.18f, h * 0.44f), Size(w * 0.10f, h * 0.13f), CornerRadius(10f))
    drawRoundRect(forearms, Offset(w * 0.72f, h * 0.44f), Size(w * 0.10f, h * 0.13f), CornerRadius(10f))
    // Quadríceps
    drawRoundRect(quads, Offset(w * 0.35f, h * 0.52f), Size(w * 0.135f, h * 0.22f), CornerRadius(12f))
    drawRoundRect(quads, Offset(w * 0.515f, h * 0.52f), Size(w * 0.135f, h * 0.22f), CornerRadius(12f))
    // Panturrilha frontal / tibial
    drawRoundRect(calves, Offset(w * 0.365f, h * 0.75f), Size(w * 0.105f, h * 0.17f), CornerRadius(10f))
    drawRoundRect(calves, Offset(w * 0.53f, h * 0.75f), Size(w * 0.105f, h * 0.17f), CornerRadius(10f))
    if (cardioActive) {
        drawCircle(color = cardioColor, radius = w * 0.08f, center = Offset(w * 0.53f, h * 0.26f))
    }
    drawCircle(color = outline.copy(alpha = 0.25f), radius = 1.5f, center = Offset(w * 0.5f, h * 0.42f))
}

private fun DrawScope.drawBackSilhouette(
    baseColor: Color,
    outline: Color,
    shoulders: Color,
    back: Color,
    triceps: Color,
    forearms: Color,
    posteriorGlutes: Color,
    calves: Color,
) {
    val w = size.width
    val h = size.height
    drawCircle(color = baseColor, radius = w * 0.11f, center = Offset(w * 0.5f, h * 0.09f))
    drawRoundRect(back, Offset(w * 0.42f, h * 0.15f), Size(w * 0.16f, h * 0.06f), CornerRadius(8f))
    // Ombros posteriores
    drawRoundRect(shoulders, Offset(w * 0.24f, h * 0.20f), Size(w * 0.13f, h * 0.10f), CornerRadius(14f))
    drawRoundRect(shoulders, Offset(w * 0.63f, h * 0.20f), Size(w * 0.13f, h * 0.10f), CornerRadius(14f))
    // Costas / Dorsais + Lombar
    drawRoundRect(back, Offset(w * 0.37f, h * 0.21f), Size(w * 0.26f, h * 0.23f), CornerRadius(14f))
    // Tríceps
    drawRoundRect(triceps, Offset(w * 0.21f, h * 0.30f), Size(w * 0.11f, h * 0.13f), CornerRadius(10f))
    drawRoundRect(triceps, Offset(w * 0.68f, h * 0.30f), Size(w * 0.11f, h * 0.13f), CornerRadius(10f))
    // Antebraços
    drawRoundRect(forearms, Offset(w * 0.18f, h * 0.44f), Size(w * 0.10f, h * 0.13f), CornerRadius(10f))
    drawRoundRect(forearms, Offset(w * 0.72f, h * 0.44f), Size(w * 0.10f, h * 0.13f), CornerRadius(10f))
    // Glúteos e Posteriores
    drawRoundRect(posteriorGlutes, Offset(w * 0.35f, h * 0.46f), Size(w * 0.14f, h * 0.12f), CornerRadius(14f))
    drawRoundRect(posteriorGlutes, Offset(w * 0.51f, h * 0.46f), Size(w * 0.14f, h * 0.12f), CornerRadius(14f))
    drawRoundRect(posteriorGlutes, Offset(w * 0.355f, h * 0.59f), Size(w * 0.13f, h * 0.15f), CornerRadius(12f))
    drawRoundRect(posteriorGlutes, Offset(w * 0.515f, h * 0.59f), Size(w * 0.13f, h * 0.15f), CornerRadius(12f))
    // Panturrilha posterior
    drawRoundRect(calves, Offset(w * 0.365f, h * 0.75f), Size(w * 0.105f, h * 0.17f), CornerRadius(10f))
    drawRoundRect(calves, Offset(w * 0.53f, h * 0.75f), Size(w * 0.105f, h * 0.17f), CornerRadius(10f))
    drawLine(outline.copy(alpha = 0.25f), Offset(w * 0.5f, h * 0.22f), Offset(w * 0.5f, h * 0.43f), strokeWidth = 1.5f)
}
