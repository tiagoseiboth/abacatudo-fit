package com.abacatudo.fit.ui.illustration

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ilustração vetorial articulada em 2 pontos de vista complementares (Lateral + Superior ou Frontal),
 * exibindo posição inicial (tracejada), posição de execução (sólida animável), setas de trajetória e guias posturais.
 */
@Composable
fun ExerciseDualViewIllustration(
    illustrationKey: String,
    modifier: Modifier = Modifier,
) {
    val spec = remember(illustrationKey) { ExerciseIllustrationSpecs.resolve(illustrationKey) }
    var selectedMode by remember(illustrationKey) { mutableIntStateOf(0) } // 0=Lado a lado, 1=Vista A, 2=Vista B
    var isAnimating by remember(illustrationKey) { mutableStateOf(true) }

    val transition = rememberInfiniteTransition(label = "exercise_pose")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "phase",
    )
    val phase = if (isAnimating) animPhase else 1f

    val cardBorder = LocalAbacatudoFitColors.current.cardBorderColor
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Execução em 2 pontos de vista",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${spec.viewA.viewLabel} + ${spec.viewB.viewLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Surface(
                    onClick = { isAnimating = !isAnimating },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isAnimating) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isAnimating) "Pausar animação" else "Animar execução",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text("Lado a lado") },
                )
                FilterChip(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(spec.viewA.viewLabel) },
                )
                FilterChip(
                    selected = selectedMode == 2,
                    onClick = { selectedMode = 2 },
                    shape = RoundedCornerShape(999.dp),
                    label = { Text(spec.viewB.viewLabel) },
                )
            }

            when (selectedMode) {
                0 -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SingleViewCanvasCard(
                        frame = spec.viewA,
                        phase = phase,
                        modifier = Modifier.weight(1f),
                    )
                    SingleViewCanvasCard(
                        frame = spec.viewB,
                        phase = phase,
                        modifier = Modifier.weight(1f),
                    )
                }
                1 -> SingleViewCanvasCard(
                    frame = spec.viewA,
                    phase = phase,
                    modifier = Modifier.fillMaxWidth(),
                )
                else -> SingleViewCanvasCard(
                    frame = spec.viewB,
                    phase = phase,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = spec.primaryCue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Tracejado: posição inicial • Sólido: execução • Seta: trajetória",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SingleViewCanvasCard(
    frame: ViewFrameSpec,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val ghostColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val equipColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val arrowColor = MaterialTheme.colorScheme.tertiary
    val guideColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Vista ${frame.viewLabel}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f),
            ) {
                drawEquipment(frame.equip, frame.startPose.lerp(frame.endPose, phase), equipColor)
                frame.guides.forEach { g ->
                    drawPostureGuide(g, guideColor)
                }
                frame.arrows.forEach { a ->
                    drawMotionArrow(a, arrowColor)
                }
                // Pose inicial fantasma (tracejada)
                drawStickPose(
                    pose = frame.startPose,
                    color = ghostColor,
                    isGhost = true,
                )
                // Pose animada atual (sólida)
                val currentPose = frame.startPose.lerp(frame.endPose, phase)
                drawStickPose(
                    pose = currentPose,
                    color = primaryColor,
                    isGhost = false,
                )
            }
        }
    }
}

private fun DrawScope.pt(v: Vec2): Offset = Offset(v.x * size.width, v.y * size.height)

private fun DrawScope.drawEquipment(
    equip: EquipProp,
    currentPose: StickPose,
    color: Color,
) {
    val stroke = size.minDimension * 0.025f
    when (equip.kind) {
        EquipKind.NONE -> Unit
        EquipKind.FLOOR -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke)
        }
        EquipKind.BENCH_FLAT -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke * 0.8f)
            drawLine(color, Offset(size.width * 0.24f, size.height * 0.63f), Offset(size.width * 0.74f, size.height * 0.63f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.30f, size.height * 0.63f), Offset(size.width * 0.30f, size.height * 0.90f), stroke)
            drawLine(color, Offset(size.width * 0.68f, size.height * 0.63f), Offset(size.width * 0.68f, size.height * 0.90f), stroke)
        }
        EquipKind.BENCH_INCLINE -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke * 0.8f)
            drawLine(color, Offset(size.width * 0.32f, size.height * 0.42f), Offset(size.width * 0.54f, size.height * 0.68f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.54f, size.height * 0.68f), Offset(size.width * 0.70f, size.height * 0.68f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.60f, size.height * 0.68f), Offset(size.width * 0.60f, size.height * 0.90f), stroke)
        }
        EquipKind.BENCH_DECLINE -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke * 0.8f)
            drawLine(color, Offset(size.width * 0.28f, size.height * 0.68f), Offset(size.width * 0.68f, size.height * 0.54f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.60f, size.height * 0.57f), Offset(size.width * 0.60f, size.height * 0.90f), stroke)
        }
        EquipKind.BENCH_SEATED -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke * 0.8f)
            drawLine(color, Offset(size.width * 0.30f, size.height * 0.34f), Offset(size.width * 0.32f, size.height * 0.66f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.32f, size.height * 0.66f), Offset(size.width * 0.56f, size.height * 0.66f), stroke * 1.4f, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.44f, size.height * 0.66f), Offset(size.width * 0.44f, size.height * 0.90f), stroke)
        }
        EquipKind.WALL_RIGHT -> {
            drawLine(color, Offset(size.width * 0.06f, size.height * 0.90f), Offset(size.width * 0.94f, size.height * 0.90f), stroke * 0.8f)
            drawLine(color, Offset(size.width * 0.81f, size.height * 0.08f), Offset(size.width * 0.81f, size.height * 0.90f), stroke * 1.5f)
        }
        EquipKind.PULLUP_BAR -> {
            drawLine(color, Offset(size.width * 0.16f, size.height * 0.12f), Offset(size.width * 0.84f, size.height * 0.12f), stroke * 1.4f, cap = StrokeCap.Round)
        }
        EquipKind.CABLE_TOP -> {
            drawLine(color, Offset(size.width * 0.22f, size.height * 0.08f), Offset(size.width * 0.78f, size.height * 0.08f), stroke)
            val wL = pt(currentPose.wristL)
            val wR = pt(currentPose.wristR)
            val anchor = Offset((wL.x + wR.x) / 2f, size.height * 0.08f)
            drawLine(color.copy(alpha = 0.65f), anchor, Offset((wL.x + wR.x) / 2f, (wL.y + wR.y) / 2f), stroke * 0.6f)
        }
        EquipKind.CABLE_LOW -> {
            drawLine(color, Offset(size.width * 0.86f, size.height * 0.15f), Offset(size.width * 0.86f, size.height * 0.90f), stroke * 1.2f)
            val wL = pt(currentPose.wristL)
            drawLine(color.copy(alpha = 0.65f), Offset(size.width * 0.86f, size.height * 0.50f), wL, stroke * 0.6f)
        }
        EquipKind.LEG_PRESS_SLED -> {
            drawLine(color, Offset(size.width * 0.22f, size.height * 0.44f), Offset(size.width * 0.39f, size.height * 0.74f), stroke * 1.4f, cap = StrokeCap.Round)
            val ankle = pt(currentPose.ankleL)
            drawLine(color, ankle + Offset(-10f, -14f), ankle + Offset(12f, 14f), stroke * 1.6f, cap = StrokeCap.Round)
        }
        EquipKind.MACHINE_SEAT -> {
            drawRect(color.copy(alpha = 0.25f), Offset(size.width * 0.24f, size.height * 0.16f), Size(size.width * 0.52f, size.height * 0.54f))
        }
        EquipKind.TREADMILL -> {
            drawLine(color, Offset(size.width * 0.14f, size.height * 0.87f), Offset(size.width * 0.82f, size.height * 0.87f), stroke * 1.4f)
            drawLine(color, Offset(size.width * 0.74f, size.height * 0.87f), Offset(size.width * 0.74f, size.height * 0.42f), stroke * 1.1f)
            drawLine(color, Offset(size.width * 0.62f, size.height * 0.44f), Offset(size.width * 0.78f, size.height * 0.38f), stroke * 1.2f)
        }
        EquipKind.BIKE -> {
            drawLine(color, Offset(size.width * 0.16f, size.height * 0.90f), Offset(size.width * 0.84f, size.height * 0.90f), stroke)
            drawCircle(color, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.52f, size.height * 0.81f))
            drawLine(color, Offset(size.width * 0.35f, size.height * 0.56f), Offset(size.width * 0.35f, size.height * 0.90f), stroke)
            drawLine(color, Offset(size.width * 0.69f, size.height * 0.38f), Offset(size.width * 0.69f, size.height * 0.90f), stroke)
        }
        EquipKind.ROWER -> {
            drawLine(color, Offset(size.width * 0.14f, size.height * 0.79f), Offset(size.width * 0.84f, size.height * 0.79f), stroke * 1.3f)
            val wL = pt(currentPose.wristL)
            drawLine(color.copy(alpha = 0.65f), Offset(size.width * 0.82f, size.height * 0.50f), wL, stroke * 0.6f)
        }
    }

    if (equip.hasBarbell && equip.barbellTracksWrists) {
        val wL = pt(currentPose.wristL)
        val wR = pt(currentPose.wristR)
        val dist = kotlin.math.hypot((wR.x - wL.x).toDouble(), (wR.y - wL.y).toDouble())
        val (p1, p2) = if (dist < size.width * 0.12f) {
            Offset(wL.x - size.width * 0.12f, wL.y) to Offset(wL.x + size.width * 0.12f, wL.y)
        } else {
            val dx = (wR.x - wL.x) * 0.18f
            val dy = (wR.y - wL.y) * 0.18f
            Offset(wL.x - dx, wL.y - dy) to Offset(wR.x + dx, wR.y + dy)
        }
        drawLine(color, p1, p2, stroke * 1.1f, cap = StrokeCap.Round)
        drawCircle(color, radius = stroke * 1.4f, center = p1)
        drawCircle(color, radius = stroke * 1.4f, center = p2)
    }
    if (equip.hasDumbbells) {
        val r = stroke * 1.1f
        drawCircle(color, radius = r, center = pt(currentPose.wristL))
        drawCircle(color, radius = r, center = pt(currentPose.wristR))
    }
}

private fun DrawScope.drawPostureGuide(guide: PostureGuide, color: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    drawLine(
        color = color,
        start = pt(guide.from),
        end = pt(guide.to),
        strokeWidth = size.minDimension * 0.018f,
        pathEffect = dash,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMotionArrow(arrow: MotionArrow, color: Color) {
    val start = pt(arrow.from)
    val end = pt(arrow.to)
    val stroke = size.minDimension * 0.02f
    drawLine(color = color, start = start, end = end, strokeWidth = stroke, cap = StrokeCap.Round)
    val angle = atan2(end.y - start.y, end.x - start.x)
    val headLen = size.minDimension * 0.065f
    val a1 = angle + Math.toRadians(150.0).toFloat()
    val a2 = angle - Math.toRadians(150.0).toFloat()
    drawLine(color, end, Offset(end.x + headLen * cos(a1), end.y + headLen * sin(a1)), stroke, cap = StrokeCap.Round)
    drawLine(color, end, Offset(end.x + headLen * cos(a2), end.y + headLen * sin(a2)), stroke, cap = StrokeCap.Round)
}

private fun DrawScope.drawStickPose(
    pose: StickPose,
    color: Color,
    isGhost: Boolean,
) {
    val stroke = size.minDimension * (if (isGhost) 0.032f else 0.045f)
    val effect = if (isGhost) PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) else null

    fun seg(a: Vec2, b: Vec2, w: Float = stroke) {
        drawLine(
            color = color,
            start = pt(a),
            end = pt(b),
            strokeWidth = w,
            cap = StrokeCap.Round,
            pathEffect = effect,
        )
    }

    // Tronco / ombros / quadril
    seg(pose.shoulderL, pose.shoulderR, stroke * 0.9f)
    seg(pose.hipL, pose.hipR, stroke * 0.9f)
    val midShoulder = pose.shoulderL.lerp(pose.shoulderR, 0.5f)
    val midHip = pose.hipL.lerp(pose.hipR, 0.5f)
    seg(midShoulder, midHip, stroke * 1.15f)
    seg(pose.neck, pose.head, stroke * 0.8f)

    // Braços
    seg(pose.shoulderL, pose.elbowL)
    seg(pose.elbowL, pose.wristL)
    seg(pose.shoulderR, pose.elbowR, stroke * 0.85f)
    seg(pose.elbowR, pose.wristR, stroke * 0.85f)

    // Pernas
    seg(pose.hipL, pose.kneeL)
    seg(pose.kneeL, pose.ankleL)
    seg(pose.hipR, pose.kneeR, stroke * 0.85f)
    seg(pose.kneeR, pose.ankleR, stroke * 0.85f)

    // Cabeça e juntas principais
    val headRadius = size.minDimension * 0.068f
    drawCircle(color = color, radius = headRadius, center = pt(pose.head))
    if (!isGhost) {
        val jointR = stroke * 0.65f
        listOf(
            pose.shoulderL, pose.shoulderR,
            pose.elbowL, pose.elbowR,
            pose.hipL, pose.hipR,
            pose.kneeL, pose.kneeR,
        ).forEach { j ->
            drawCircle(color = color, radius = jointR, center = pt(j))
        }
    }
}
