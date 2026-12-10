package com.abacatudo.fit.ui.illustration

import com.abacatudo.fit.domain.model.ViewPairType

data class Vec2(val x: Float, val y: Float) {
    fun lerp(other: Vec2, t: Float): Vec2 = Vec2(
        x = x + (other.x - x) * t,
        y = y + (other.y - y) * t,
    )
}

/** Esqueleto articulado 2D normalizado (coordenadas 0f..1f). */
data class StickPose(
    val head: Vec2,
    val neck: Vec2,
    val shoulderL: Vec2,
    val shoulderR: Vec2,
    val elbowL: Vec2,
    val elbowR: Vec2,
    val wristL: Vec2,
    val wristR: Vec2,
    val hipL: Vec2,
    val hipR: Vec2,
    val kneeL: Vec2,
    val kneeR: Vec2,
    val ankleL: Vec2,
    val ankleR: Vec2,
) {
    fun lerp(target: StickPose, t: Float): StickPose = StickPose(
        head = head.lerp(target.head, t),
        neck = neck.lerp(target.neck, t),
        shoulderL = shoulderL.lerp(target.shoulderL, t),
        shoulderR = shoulderR.lerp(target.shoulderR, t),
        elbowL = elbowL.lerp(target.elbowL, t),
        elbowR = elbowR.lerp(target.elbowR, t),
        wristL = wristL.lerp(target.wristL, t),
        wristR = wristR.lerp(target.wristR, t),
        hipL = hipL.lerp(target.hipL, t),
        hipR = hipR.lerp(target.hipR, t),
        kneeL = kneeL.lerp(target.kneeL, t),
        kneeR = kneeR.lerp(target.kneeR, t),
        ankleL = ankleL.lerp(target.ankleL, t),
        ankleR = ankleR.lerp(target.ankleR, t),
    )
}

enum class EquipKind {
    NONE,
    FLOOR,
    BENCH_FLAT,
    BENCH_INCLINE,
    BENCH_DECLINE,
    BENCH_SEATED,
    WALL_RIGHT,
    PULLUP_BAR,
    CABLE_TOP,
    CABLE_LOW,
    LEG_PRESS_SLED,
    MACHINE_SEAT,
    TREADMILL,
    BIKE,
    ROWER,
}

data class EquipProp(
    val kind: EquipKind,
    val hasBarbell: Boolean = false,
    val hasDumbbells: Boolean = false,
    val barbellTracksWrists: Boolean = false,
)

data class MotionArrow(val from: Vec2, val to: Vec2)

data class PostureGuide(
    val from: Vec2,
    val to: Vec2,
    val label: String = "",
)

data class ViewFrameSpec(
    val viewLabel: String,
    val startPose: StickPose,
    val endPose: StickPose,
    val equip: EquipProp = EquipProp(EquipKind.FLOOR),
    val arrows: List<MotionArrow> = emptyList(),
    val guides: List<PostureGuide> = emptyList(),
)

data class DualViewExerciseSpec(
    val key: String,
    val viewPairType: ViewPairType,
    val primaryCue: String,
    val viewA: ViewFrameSpec,
    val viewB: ViewFrameSpec,
)

object ExerciseIllustrationSpecs {

    private fun sidePose(
        head: Vec2,
        shoulder: Vec2,
        elbow: Vec2,
        wrist: Vec2,
        hip: Vec2,
        knee: Vec2,
        ankle: Vec2,
        elbowFar: Vec2 = elbow,
        wristFar: Vec2 = wrist,
        kneeFar: Vec2 = knee,
        ankleFar: Vec2 = ankle,
    ) = StickPose(
        head = head,
        neck = shoulder,
        shoulderL = shoulder,
        shoulderR = shoulder,
        elbowL = elbow,
        elbowR = elbowFar,
        wristL = wrist,
        wristR = wristFar,
        hipL = hip,
        hipR = hip,
        kneeL = knee,
        kneeR = kneeFar,
        ankleL = ankle,
        ankleR = ankleFar,
    )

    private fun frontStanding(
        headY: Float = 0.16f,
        shoulderY: Float = 0.27f,
        hipY: Float = 0.53f,
        kneeY: Float = 0.72f,
        ankleY: Float = 0.90f,
        shoulderHalf: Float = 0.14f,
        hipHalf: Float = 0.08f,
        kneeHalf: Float = 0.09f,
        ankleHalf: Float = 0.09f,
        elbowL: Vec2,
        elbowR: Vec2,
        wristL: Vec2,
        wristR: Vec2,
    ) = StickPose(
        head = Vec2(0.5f, headY),
        neck = Vec2(0.5f, shoulderY),
        shoulderL = Vec2(0.5f - shoulderHalf, shoulderY),
        shoulderR = Vec2(0.5f + shoulderHalf, shoulderY),
        elbowL = elbowL,
        elbowR = elbowR,
        wristL = wristL,
        wristR = wristR,
        hipL = Vec2(0.5f - hipHalf, hipY),
        hipR = Vec2(0.5f + hipHalf, hipY),
        kneeL = Vec2(0.5f - kneeHalf, kneeY),
        kneeR = Vec2(0.5f + kneeHalf, kneeY),
        ankleL = Vec2(0.5f - ankleHalf, ankleY),
        ankleR = Vec2(0.5f + ankleHalf, ankleY),
    )

    private fun topSupine(
        elbowY: Float,
        wristY: Float,
        elbowHalf: Float,
        wristHalf: Float,
        headX: Float = 0.24f,
        shoulderX: Float = 0.36f,
        hipX: Float = 0.64f,
        ankleX: Float = 0.88f,
    ) = StickPose(
        head = Vec2(headX, 0.50f),
        neck = Vec2(shoulderX, 0.50f),
        shoulderL = Vec2(shoulderX, 0.36f),
        shoulderR = Vec2(shoulderX, 0.64f),
        elbowL = Vec2(elbowY, 0.50f - elbowHalf),
        elbowR = Vec2(elbowY, 0.50f + elbowHalf),
        wristL = Vec2(wristY, 0.50f - wristHalf),
        wristR = Vec2(wristY, 0.50f + wristHalf),
        hipL = Vec2(hipX, 0.43f),
        hipR = Vec2(hipX, 0.57f),
        kneeL = Vec2(0.76f, 0.42f),
        kneeR = Vec2(0.76f, 0.58f),
        ankleL = Vec2(ankleX, 0.41f),
        ankleR = Vec2(ankleX, 0.59f),
    )

    private val specsMap: Map<String, DualViewExerciseSpec> by lazy {
        listOf(
            // 1. SUPINO RETO
            DualViewExerciseSpec(
                key = "bench_press_flat",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Cotovelos em ~45° em relação ao tronco; barra desce na linha média do peito.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.38f, 0.69f),
                        wrist = Vec2(0.41f, 0.54f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.37f, 0.41f),
                        wrist = Vec2(0.39f, 0.25f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.41f, 0.50f), Vec2(0.39f, 0.28f))),
                    guides = listOf(PostureGuide(Vec2(0.34f, 0.58f), Vec2(0.62f, 0.60f), "Escápulas firmes")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.44f, wristY = 0.42f, elbowHalf = 0.22f, wristHalf = 0.26f),
                    endPose = topSupine(elbowY = 0.38f, wristY = 0.38f, elbowHalf = 0.14f, wristHalf = 0.24f),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.44f, 0.28f), Vec2(0.38f, 0.36f)),
                        MotionArrow(Vec2(0.44f, 0.72f), Vec2(0.38f, 0.64f)),
                    ),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.36f), Vec2(0.46f, 0.26f), "45°")),
                ),
            ),

            // 2. SUPINO INCLINADO
            DualViewExerciseSpec(
                key = "bench_press_incline",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Banco em 30°–45°; empurre verticalmente sobre a parte superior do peitoral.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.30f, 0.34f),
                        shoulder = Vec2(0.38f, 0.44f),
                        elbow = Vec2(0.43f, 0.57f),
                        wrist = Vec2(0.47f, 0.40f),
                        hip = Vec2(0.58f, 0.65f),
                        knee = Vec2(0.76f, 0.67f),
                        ankle = Vec2(0.78f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.30f, 0.34f),
                        shoulder = Vec2(0.38f, 0.44f),
                        elbow = Vec2(0.42f, 0.29f),
                        wrist = Vec2(0.45f, 0.15f),
                        hip = Vec2(0.58f, 0.65f),
                        knee = Vec2(0.76f, 0.67f),
                        ankle = Vec2(0.78f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_INCLINE, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.47f, 0.37f), Vec2(0.45f, 0.18f))),
                    guides = listOf(PostureGuide(Vec2(0.34f, 0.49f), Vec2(0.56f, 0.69f), "30°-45°")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.43f, wristY = 0.40f, elbowHalf = 0.21f, wristHalf = 0.25f),
                    endPose = topSupine(elbowY = 0.37f, wristY = 0.37f, elbowHalf = 0.14f, wristHalf = 0.24f),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.43f, 0.28f), Vec2(0.37f, 0.35f))),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.36f), Vec2(0.45f, 0.26f), "45°")),
                ),
            ),

            // 3. SUPINO DECLINADO
            DualViewExerciseSpec(
                key = "bench_press_decline",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Pernas travadas; barra desce controlada até a porção inferior do peito.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.66f),
                        shoulder = Vec2(0.34f, 0.62f),
                        elbow = Vec2(0.40f, 0.72f),
                        wrist = Vec2(0.41f, 0.54f),
                        hip = Vec2(0.62f, 0.54f),
                        knee = Vec2(0.78f, 0.52f),
                        ankle = Vec2(0.84f, 0.68f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.66f),
                        shoulder = Vec2(0.34f, 0.62f),
                        elbow = Vec2(0.37f, 0.44f),
                        wrist = Vec2(0.39f, 0.28f),
                        hip = Vec2(0.62f, 0.54f),
                        knee = Vec2(0.78f, 0.52f),
                        ankle = Vec2(0.84f, 0.68f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_DECLINE, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.41f, 0.50f), Vec2(0.39f, 0.30f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.44f, wristY = 0.42f, elbowHalf = 0.21f, wristHalf = 0.25f),
                    endPose = topSupine(elbowY = 0.38f, wristY = 0.38f, elbowHalf = 0.14f, wristHalf = 0.23f),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.44f, 0.29f), Vec2(0.38f, 0.36f))),
                ),
            ),

            // 4. SUPINO MÁQUINA
            DualViewExerciseSpec(
                key = "chest_press_machine",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Costas apoiadas no encosto; empurre horizontalmente mantendo ombros encaixados.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.36f, 0.24f),
                        shoulder = Vec2(0.36f, 0.36f),
                        elbow = Vec2(0.33f, 0.45f),
                        wrist = Vec2(0.48f, 0.41f),
                        hip = Vec2(0.37f, 0.62f),
                        knee = Vec2(0.58f, 0.64f),
                        ankle = Vec2(0.60f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.36f, 0.24f),
                        shoulder = Vec2(0.36f, 0.36f),
                        elbow = Vec2(0.53f, 0.38f),
                        wrist = Vec2(0.70f, 0.39f),
                        hip = Vec2(0.37f, 0.62f),
                        knee = Vec2(0.58f, 0.64f),
                        ankle = Vec2(0.60f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.41f), Vec2(0.70f, 0.39f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.37f, wristY = 0.49f, elbowHalf = 0.21f, wristHalf = 0.23f, headX = 0.30f, shoulderX = 0.36f, hipX = 0.46f, ankleX = 0.68f),
                    endPose = topSupine(elbowY = 0.56f, wristY = 0.72f, elbowHalf = 0.15f, wristHalf = 0.14f, headX = 0.30f, shoulderX = 0.36f, hipX = 0.46f, ankleX = 0.68f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.49f, 0.27f), Vec2(0.72f, 0.36f))),
                ),
            ),

            // 5. CRUCIFIXO / PECK DECK
            DualViewExerciseSpec(
                key = "chest_fly",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Cotovelos levemente semiflexionados; abra e feche em arco largo sobre o peito.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.36f, 0.66f),
                        wrist = Vec2(0.38f, 0.68f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.37f, 0.40f),
                        wrist = Vec2(0.38f, 0.24f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.38f, 0.62f), Vec2(0.38f, 0.27f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.38f, wristY = 0.40f, elbowHalf = 0.26f, wristHalf = 0.36f),
                    endPose = topSupine(elbowY = 0.39f, wristY = 0.40f, elbowHalf = 0.14f, wristHalf = 0.06f),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasDumbbells = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.40f, 0.14f), Vec2(0.40f, 0.41f)),
                        MotionArrow(Vec2(0.40f, 0.86f), Vec2(0.40f, 0.59f)),
                    ),
                ),
            ),

            // 6. CROSSOVER POLIA
            DualViewExerciseSpec(
                key = "cable_crossover",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Base firme com um pé à frente; feche os cabos em arco mantendo cotovelos fixos.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.46f, 0.17f),
                        shoulder = Vec2(0.45f, 0.28f),
                        elbow = Vec2(0.39f, 0.35f),
                        wrist = Vec2(0.34f, 0.30f),
                        hip = Vec2(0.44f, 0.53f),
                        knee = Vec2(0.54f, 0.72f),
                        ankle = Vec2(0.56f, 0.89f),
                        kneeFar = Vec2(0.37f, 0.73f),
                        ankleFar = Vec2(0.33f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.18f),
                        shoulder = Vec2(0.47f, 0.29f),
                        elbow = Vec2(0.58f, 0.40f),
                        wrist = Vec2(0.67f, 0.49f),
                        hip = Vec2(0.44f, 0.53f),
                        knee = Vec2(0.54f, 0.72f),
                        ankle = Vec2(0.56f, 0.89f),
                        kneeFar = Vec2(0.37f, 0.73f),
                        ankleFar = Vec2(0.33f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.36f, 0.32f), Vec2(0.66f, 0.48f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.44f, wristY = 0.46f, elbowHalf = 0.25f, wristHalf = 0.36f, headX = 0.42f, shoulderX = 0.45f, hipX = 0.52f, ankleX = 0.65f),
                    endPose = topSupine(elbowY = 0.55f, wristY = 0.64f, elbowHalf = 0.14f, wristHalf = 0.05f, headX = 0.42f, shoulderX = 0.45f, hipX = 0.52f, ankleX = 0.65f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(
                        MotionArrow(Vec2(0.46f, 0.16f), Vec2(0.64f, 0.44f)),
                        MotionArrow(Vec2(0.46f, 0.84f), Vec2(0.64f, 0.56f)),
                    ),
                ),
            ),

            // 7. FLEXÃO DE BRAÇO
            DualViewExerciseSpec(
                key = "pushup",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Corpo em prancha rígida; cotovelos apontam em ~45° para trás na descida.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.20f, 0.48f),
                        shoulder = Vec2(0.31f, 0.52f),
                        elbow = Vec2(0.30f, 0.70f),
                        wrist = Vec2(0.31f, 0.88f),
                        hip = Vec2(0.56f, 0.68f),
                        knee = Vec2(0.71f, 0.78f),
                        ankle = Vec2(0.84f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.18f, 0.70f),
                        shoulder = Vec2(0.29f, 0.74f),
                        elbow = Vec2(0.38f, 0.72f),
                        wrist = Vec2(0.31f, 0.88f),
                        hip = Vec2(0.56f, 0.80f),
                        knee = Vec2(0.71f, 0.84f),
                        ankle = Vec2(0.84f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.29f, 0.54f), Vec2(0.29f, 0.72f))),
                    guides = listOf(PostureGuide(Vec2(0.31f, 0.52f), Vec2(0.84f, 0.88f), "Linha reta")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.36f, wristY = 0.36f, elbowHalf = 0.18f, wristHalf = 0.22f),
                    endPose = topSupine(elbowY = 0.44f, wristY = 0.36f, elbowHalf = 0.26f, wristHalf = 0.22f),
                    equip = EquipProp(EquipKind.NONE),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.36f), Vec2(0.45f, 0.25f), "45°")),
                ),
            ),

            // 8. PUXADA ALTA
            DualViewExerciseSpec(
                key = "lat_pulldown",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Deprima os ombros e puxe a barra em direção ao alto do peito sem balançar o tronco.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.44f, 0.29f),
                        shoulder = Vec2(0.44f, 0.40f),
                        elbow = Vec2(0.48f, 0.26f),
                        wrist = Vec2(0.50f, 0.14f),
                        hip = Vec2(0.46f, 0.64f),
                        knee = Vec2(0.65f, 0.65f),
                        ankle = Vec2(0.66f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.42f, 0.30f),
                        shoulder = Vec2(0.42f, 0.41f),
                        elbow = Vec2(0.42f, 0.56f),
                        wrist = Vec2(0.49f, 0.41f),
                        hip = Vec2(0.46f, 0.64f),
                        knee = Vec2(0.65f, 0.65f),
                        ankle = Vec2(0.66f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.17f), Vec2(0.49f, 0.39f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.30f, shoulderY = 0.40f, hipY = 0.64f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.28f, 0.26f), elbowR = Vec2(0.72f, 0.26f),
                        wristL = Vec2(0.24f, 0.14f), wristR = Vec2(0.76f, 0.14f),
                    ),
                    endPose = frontStanding(
                        headY = 0.30f, shoulderY = 0.40f, hipY = 0.64f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.31f, 0.54f), elbowR = Vec2(0.69f, 0.54f),
                        wristL = Vec2(0.26f, 0.40f), wristR = Vec2(0.74f, 0.40f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.25f, 0.16f), Vec2(0.26f, 0.38f)),
                        MotionArrow(Vec2(0.75f, 0.16f), Vec2(0.74f, 0.38f)),
                    ),
                ),
            ),

            // 9. BARRA FIXA
            DualViewExerciseSpec(
                key = "pullup",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Suba levando o peito à barra e mantendo abdômen firme sem impulso.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.30f),
                        shoulder = Vec2(0.48f, 0.40f),
                        elbow = Vec2(0.49f, 0.26f),
                        wrist = Vec2(0.50f, 0.13f),
                        hip = Vec2(0.48f, 0.62f),
                        knee = Vec2(0.49f, 0.77f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.46f, 0.14f),
                        shoulder = Vec2(0.46f, 0.24f),
                        elbow = Vec2(0.45f, 0.36f),
                        wrist = Vec2(0.50f, 0.13f),
                        hip = Vec2(0.48f, 0.46f),
                        knee = Vec2(0.49f, 0.61f),
                        ankle = Vec2(0.47f, 0.74f),
                    ),
                    equip = EquipProp(EquipKind.PULLUP_BAR),
                    arrows = listOf(MotionArrow(Vec2(0.48f, 0.44f), Vec2(0.46f, 0.24f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.30f, shoulderY = 0.40f, hipY = 0.62f, kneeY = 0.77f, ankleY = 0.89f,
                        elbowL = Vec2(0.28f, 0.26f), elbowR = Vec2(0.72f, 0.26f),
                        wristL = Vec2(0.25f, 0.13f), wristR = Vec2(0.75f, 0.13f),
                    ),
                    endPose = frontStanding(
                        headY = 0.14f, shoulderY = 0.24f, hipY = 0.46f, kneeY = 0.61f, ankleY = 0.74f,
                        elbowL = Vec2(0.28f, 0.34f), elbowR = Vec2(0.72f, 0.34f),
                        wristL = Vec2(0.25f, 0.13f), wristR = Vec2(0.75f, 0.13f),
                    ),
                    equip = EquipProp(EquipKind.PULLUP_BAR),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.50f), Vec2(0.50f, 0.34f))),
                ),
            ),

            // 10. REMADA CURVADA
            DualViewExerciseSpec(
                key = "bent_over_row",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Coluna neutra inclinada a ~45°; puxe a barra na linha do umbigo fechando as escápulas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.68f, 0.30f),
                        shoulder = Vec2(0.60f, 0.36f),
                        elbow = Vec2(0.61f, 0.52f),
                        wrist = Vec2(0.61f, 0.67f),
                        hip = Vec2(0.36f, 0.50f),
                        knee = Vec2(0.44f, 0.70f),
                        ankle = Vec2(0.41f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.68f, 0.30f),
                        shoulder = Vec2(0.60f, 0.36f),
                        elbow = Vec2(0.46f, 0.34f),
                        wrist = Vec2(0.52f, 0.48f),
                        hip = Vec2(0.36f, 0.50f),
                        knee = Vec2(0.44f, 0.70f),
                        ankle = Vec2(0.41f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.61f, 0.63f), Vec2(0.52f, 0.49f))),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.50f), Vec2(0.60f, 0.36f), "Coluna neutra")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.43f, wristY = 0.42f, elbowHalf = 0.21f, wristHalf = 0.24f, headX = 0.26f, shoulderX = 0.36f, hipX = 0.62f, ankleX = 0.74f),
                    endPose = topSupine(elbowY = 0.50f, wristY = 0.49f, elbowHalf = 0.19f, wristHalf = 0.24f, headX = 0.26f, shoulderX = 0.36f, hipX = 0.62f, ankleX = 0.74f),
                    equip = EquipProp(EquipKind.NONE, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.41f, 0.28f), Vec2(0.50f, 0.32f)),
                        MotionArrow(Vec2(0.41f, 0.72f), Vec2(0.50f, 0.68f)),
                    ),
                ),
            ),

            // 11. REMADA SERROTE
            DualViewExerciseSpec(
                key = "one_arm_row",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Coluna paralela ao banco; puxe o cotovelo na direção do quadril sem rodar o tronco.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.36f),
                        shoulder = Vec2(0.33f, 0.42f),
                        elbow = Vec2(0.34f, 0.60f),
                        wrist = Vec2(0.34f, 0.76f),
                        hip = Vec2(0.60f, 0.45f),
                        knee = Vec2(0.58f, 0.64f),
                        ankle = Vec2(0.76f, 0.65f),
                        elbowFar = Vec2(0.28f, 0.53f),
                        wristFar = Vec2(0.28f, 0.64f),
                        kneeFar = Vec2(0.68f, 0.68f),
                        ankleFar = Vec2(0.70f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.36f),
                        shoulder = Vec2(0.33f, 0.42f),
                        elbow = Vec2(0.46f, 0.35f),
                        wrist = Vec2(0.43f, 0.50f),
                        hip = Vec2(0.60f, 0.45f),
                        knee = Vec2(0.58f, 0.64f),
                        ankle = Vec2(0.76f, 0.65f),
                        elbowFar = Vec2(0.28f, 0.53f),
                        wristFar = Vec2(0.28f, 0.64f),
                        kneeFar = Vec2(0.68f, 0.68f),
                        ankleFar = Vec2(0.70f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.34f, 0.72f), Vec2(0.44f, 0.51f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.39f, wristY = 0.39f, elbowHalf = 0.16f, wristHalf = 0.18f),
                    endPose = topSupine(elbowY = 0.48f, wristY = 0.46f, elbowHalf = 0.18f, wristHalf = 0.19f),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                    arrows = listOf(MotionArrow(Vec2(0.39f, 0.70f), Vec2(0.48f, 0.68f))),
                ),
            ),

            // 12. REMADA BAIXA
            DualViewExerciseSpec(
                key = "seated_cable_row",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Tronco estável e peito aberto; puxe os cotovelos para trás junto ao corpo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.25f),
                        shoulder = Vec2(0.35f, 0.37f),
                        elbow = Vec2(0.50f, 0.43f),
                        wrist = Vec2(0.66f, 0.45f),
                        hip = Vec2(0.35f, 0.63f),
                        knee = Vec2(0.56f, 0.64f),
                        ankle = Vec2(0.76f, 0.66f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.32f, 0.25f),
                        shoulder = Vec2(0.33f, 0.37f),
                        elbow = Vec2(0.22f, 0.46f),
                        wrist = Vec2(0.39f, 0.49f),
                        hip = Vec2(0.35f, 0.63f),
                        knee = Vec2(0.56f, 0.64f),
                        ankle = Vec2(0.76f, 0.66f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_LOW),
                    arrows = listOf(MotionArrow(Vec2(0.64f, 0.45f), Vec2(0.40f, 0.49f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.48f, wristY = 0.62f, elbowHalf = 0.14f, wristHalf = 0.08f, headX = 0.26f, shoulderX = 0.33f, hipX = 0.44f, ankleX = 0.78f),
                    endPose = topSupine(elbowY = 0.26f, wristY = 0.41f, elbowHalf = 0.17f, wristHalf = 0.08f, headX = 0.26f, shoulderX = 0.33f, hipX = 0.44f, ankleX = 0.78f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(
                        MotionArrow(Vec2(0.54f, 0.37f), Vec2(0.28f, 0.34f)),
                        MotionArrow(Vec2(0.54f, 0.63f), Vec2(0.28f, 0.66f)),
                    ),
                ),
            ),

            // 13. PULLDOWN BRAÇO ESTENDIDO
            DualViewExerciseSpec(
                key = "straight_arm_pulldown",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Braços quase estendidos; conduza pelos dorsais até a corda tocar a frente das coxas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.42f, 0.20f),
                        shoulder = Vec2(0.41f, 0.31f),
                        elbow = Vec2(0.54f, 0.24f),
                        wrist = Vec2(0.67f, 0.18f),
                        hip = Vec2(0.34f, 0.54f),
                        knee = Vec2(0.39f, 0.72f),
                        ankle = Vec2(0.38f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.42f, 0.20f),
                        shoulder = Vec2(0.41f, 0.31f),
                        elbow = Vec2(0.39f, 0.46f),
                        wrist = Vec2(0.40f, 0.60f),
                        hip = Vec2(0.34f, 0.54f),
                        knee = Vec2(0.39f, 0.72f),
                        ankle = Vec2(0.38f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.65f, 0.22f), Vec2(0.43f, 0.58f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.36f, 0.21f), elbowR = Vec2(0.64f, 0.21f),
                        wristL = Vec2(0.42f, 0.15f), wristR = Vec2(0.58f, 0.15f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.35f, 0.43f), elbowR = Vec2(0.65f, 0.43f),
                        wristL = Vec2(0.40f, 0.57f), wristR = Vec2(0.60f, 0.57f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.42f, 0.19f), Vec2(0.40f, 0.54f))),
                ),
            ),

            // 14. FACE PULL
            DualViewExerciseSpec(
                key = "face_pull",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Cotovelos elevados na linha dos ombros; abra a corda levando as mãos ao lado do rosto.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.38f, 0.17f),
                        shoulder = Vec2(0.38f, 0.28f),
                        elbow = Vec2(0.53f, 0.27f),
                        wrist = Vec2(0.68f, 0.26f),
                        hip = Vec2(0.38f, 0.53f),
                        knee = Vec2(0.43f, 0.72f),
                        ankle = Vec2(0.44f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.38f, 0.17f),
                        shoulder = Vec2(0.38f, 0.28f),
                        elbow = Vec2(0.28f, 0.28f),
                        wrist = Vec2(0.37f, 0.20f),
                        hip = Vec2(0.38f, 0.53f),
                        knee = Vec2(0.43f, 0.72f),
                        ankle = Vec2(0.44f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.64f, 0.26f), Vec2(0.39f, 0.21f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.52f, wristY = 0.65f, elbowHalf = 0.12f, wristHalf = 0.06f, headX = 0.36f, shoulderX = 0.39f, hipX = 0.50f, ankleX = 0.66f),
                    endPose = topSupine(elbowY = 0.29f, wristY = 0.39f, elbowHalf = 0.24f, wristHalf = 0.20f, headX = 0.36f, shoulderX = 0.39f, hipX = 0.50f, ankleX = 0.66f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(
                        MotionArrow(Vec2(0.62f, 0.43f), Vec2(0.38f, 0.30f)),
                        MotionArrow(Vec2(0.62f, 0.57f), Vec2(0.38f, 0.70f)),
                    ),
                ),
            ),

            // 15. LEVANTAMENTO TERRA
            DualViewExerciseSpec(
                key = "deadlift",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Barra rente às canelas e coxas; coluna neutra travada em todo o percurso.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.66f, 0.35f),
                        shoulder = Vec2(0.58f, 0.42f),
                        elbow = Vec2(0.57f, 0.58f),
                        wrist = Vec2(0.57f, 0.74f),
                        hip = Vec2(0.34f, 0.52f),
                        knee = Vec2(0.48f, 0.69f),
                        ankle = Vec2(0.46f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.16f),
                        shoulder = Vec2(0.47f, 0.27f),
                        elbow = Vec2(0.48f, 0.42f),
                        wrist = Vec2(0.49f, 0.55f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.57f, 0.72f), Vec2(0.50f, 0.54f))),
                    guides = listOf(PostureGuide(Vec2(0.34f, 0.52f), Vec2(0.58f, 0.42f), "Coluna neutra")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.36f, shoulderY = 0.44f, hipY = 0.58f, kneeY = 0.72f, ankleY = 0.89f,
                        kneeHalf = 0.09f, ankleHalf = 0.08f,
                        elbowL = Vec2(0.32f, 0.58f), elbowR = Vec2(0.68f, 0.58f),
                        wristL = Vec2(0.32f, 0.74f), wristR = Vec2(0.68f, 0.74f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.42f), elbowR = Vec2(0.67f, 0.42f),
                        wristL = Vec2(0.33f, 0.55f), wristR = Vec2(0.67f, 0.55f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.72f), Vec2(0.50f, 0.53f))),
                ),
            ),

            // 16. HIPEREXTENSÃO LOMBAR
            DualViewExerciseSpec(
                key = "back_extension",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Flexione no quadril e suba apenas até alinhar tronco e pernas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.31f, 0.67f),
                        shoulder = Vec2(0.38f, 0.59f),
                        elbow = Vec2(0.36f, 0.67f),
                        wrist = Vec2(0.34f, 0.64f),
                        hip = Vec2(0.47f, 0.48f),
                        knee = Vec2(0.60f, 0.67f),
                        ankle = Vec2(0.71f, 0.85f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.24f, 0.25f),
                        shoulder = Vec2(0.32f, 0.34f),
                        elbow = Vec2(0.30f, 0.42f),
                        wrist = Vec2(0.28f, 0.32f),
                        hip = Vec2(0.47f, 0.48f),
                        knee = Vec2(0.60f, 0.67f),
                        ankle = Vec2(0.71f, 0.85f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_DECLINE),
                    arrows = listOf(MotionArrow(Vec2(0.35f, 0.56f), Vec2(0.30f, 0.32f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.56f, shoulderY = 0.50f, hipY = 0.48f, kneeY = 0.68f, ankleY = 0.86f,
                        elbowL = Vec2(0.32f, 0.56f), elbowR = Vec2(0.68f, 0.56f),
                        wristL = Vec2(0.42f, 0.55f), wristR = Vec2(0.58f, 0.55f),
                    ),
                    endPose = frontStanding(
                        headY = 0.22f, shoulderY = 0.32f, hipY = 0.50f, kneeY = 0.69f, ankleY = 0.86f,
                        elbowL = Vec2(0.32f, 0.35f), elbowR = Vec2(0.68f, 0.35f),
                        wristL = Vec2(0.41f, 0.27f), wristR = Vec2(0.59f, 0.27f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.50f), Vec2(0.50f, 0.26f))),
                ),
            ),

            // 17. DESENVOLVIMENTO
            DualViewExerciseSpec(
                key = "overhead_press",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Core contraído para não arquear a lombar; empurre verticalmente acima da cabeça.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.17f),
                        shoulder = Vec2(0.47f, 0.28f),
                        elbow = Vec2(0.53f, 0.38f),
                        wrist = Vec2(0.52f, 0.26f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.47f, 0.28f),
                        elbow = Vec2(0.48f, 0.18f),
                        wrist = Vec2(0.48f, 0.08f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.53f, 0.24f), Vec2(0.50f, 0.09f))),
                    guides = listOf(PostureGuide(Vec2(0.47f, 0.28f), Vec2(0.47f, 0.53f), "Core firme")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.28f, 0.36f), elbowR = Vec2(0.72f, 0.36f),
                        wristL = Vec2(0.28f, 0.24f), wristR = Vec2(0.72f, 0.24f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.32f, 0.16f), elbowR = Vec2(0.68f, 0.16f),
                        wristL = Vec2(0.32f, 0.07f), wristR = Vec2(0.68f, 0.07f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.28f, 0.22f), Vec2(0.32f, 0.09f)),
                        MotionArrow(Vec2(0.72f, 0.22f), Vec2(0.68f, 0.09f)),
                    ),
                ),
            ),

            // 18. ELEVAÇÃO LATERAL
            DualViewExerciseSpec(
                key = "lateral_raise",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Eleve no plano escapular (~20° à frente) até a altura dos ombros sem encolher o trapézio.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.17f),
                        shoulder = Vec2(0.47f, 0.28f),
                        elbow = Vec2(0.47f, 0.42f),
                        wrist = Vec2(0.49f, 0.55f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.17f),
                        shoulder = Vec2(0.47f, 0.28f),
                        elbow = Vec2(0.53f, 0.29f),
                        wrist = Vec2(0.58f, 0.29f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.52f), Vec2(0.57f, 0.31f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.48f, wristY = 0.49f, elbowHalf = 0.18f, wristHalf = 0.20f, headX = 0.44f, shoulderX = 0.46f, hipX = 0.52f, ankleX = 0.58f),
                    endPose = topSupine(elbowY = 0.53f, wristY = 0.57f, elbowHalf = 0.28f, wristHalf = 0.40f, headX = 0.44f, shoulderX = 0.46f, hipX = 0.52f, ankleX = 0.58f),
                    equip = EquipProp(EquipKind.NONE, hasDumbbells = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.49f, 0.29f), Vec2(0.57f, 0.12f)),
                        MotionArrow(Vec2(0.49f, 0.71f), Vec2(0.57f, 0.88f)),
                    ),
                    guides = listOf(PostureGuide(Vec2(0.46f, 0.36f), Vec2(0.57f, 0.12f), "Plano escapular ~20°")),
                ),
            ),

            // 19. ELEVAÇÃO FRONTAL
            DualViewExerciseSpec(
                key = "front_raise",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Eleve à frente até a linha dos ombros mantendo tronco imóvel.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.45f, 0.17f),
                        shoulder = Vec2(0.45f, 0.28f),
                        elbow = Vec2(0.47f, 0.42f),
                        wrist = Vec2(0.48f, 0.55f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.45f, 0.72f),
                        ankle = Vec2(0.45f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.45f, 0.17f),
                        shoulder = Vec2(0.45f, 0.28f),
                        elbow = Vec2(0.60f, 0.29f),
                        wrist = Vec2(0.74f, 0.28f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.45f, 0.72f),
                        ankle = Vec2(0.45f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.49f, 0.52f), Vec2(0.73f, 0.30f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.35f, 0.41f), elbowR = Vec2(0.65f, 0.41f),
                        wristL = Vec2(0.38f, 0.54f), wristR = Vec2(0.62f, 0.54f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.37f, 0.30f), elbowR = Vec2(0.63f, 0.30f),
                        wristL = Vec2(0.40f, 0.28f), wristR = Vec2(0.60f, 0.28f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.38f, 0.51f), Vec2(0.40f, 0.30f)),
                        MotionArrow(Vec2(0.62f, 0.51f), Vec2(0.60f, 0.30f)),
                    ),
                ),
            ),

            // 20. CRUCIFIXO INVERSO
            DualViewExerciseSpec(
                key = "reverse_fly",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Tronco inclinado e firme; abra os braços lateralmente focando posterior de ombro.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.66f, 0.38f),
                        shoulder = Vec2(0.58f, 0.41f),
                        elbow = Vec2(0.58f, 0.56f),
                        wrist = Vec2(0.59f, 0.69f),
                        hip = Vec2(0.36f, 0.46f),
                        knee = Vec2(0.42f, 0.69f),
                        ankle = Vec2(0.40f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.66f, 0.38f),
                        shoulder = Vec2(0.58f, 0.41f),
                        elbow = Vec2(0.53f, 0.42f),
                        wrist = Vec2(0.51f, 0.42f),
                        hip = Vec2(0.36f, 0.46f),
                        knee = Vec2(0.42f, 0.69f),
                        ankle = Vec2(0.40f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.58f, 0.65f), Vec2(0.51f, 0.44f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.40f, wristY = 0.41f, elbowHalf = 0.14f, wristHalf = 0.08f, headX = 0.26f, shoulderX = 0.36f, hipX = 0.62f, ankleX = 0.72f),
                    endPose = topSupine(elbowY = 0.39f, wristY = 0.40f, elbowHalf = 0.27f, wristHalf = 0.38f, headX = 0.26f, shoulderX = 0.36f, hipX = 0.62f, ankleX = 0.72f),
                    equip = EquipProp(EquipKind.NONE, hasDumbbells = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.40f, 0.40f), Vec2(0.40f, 0.14f)),
                        MotionArrow(Vec2(0.40f, 0.60f), Vec2(0.40f, 0.86f)),
                    ),
                ),
            ),

            // 21. ENCOLHIMENTO
            DualViewExerciseSpec(
                key = "shrug",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Eleve os ombros verticalmente sem dobrar cotovelos nem girar a cabeça.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.28f),
                        elbow = Vec2(0.48f, 0.42f),
                        wrist = Vec2(0.49f, 0.55f),
                        hip = Vec2(0.48f, 0.53f),
                        knee = Vec2(0.48f, 0.72f),
                        ankle = Vec2(0.48f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.23f),
                        elbow = Vec2(0.48f, 0.37f),
                        wrist = Vec2(0.49f, 0.50f),
                        hip = Vec2(0.48f, 0.53f),
                        knee = Vec2(0.48f, 0.72f),
                        ankle = Vec2(0.48f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.44f, 0.28f), Vec2(0.44f, 0.21f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        shoulderY = 0.28f,
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.33f, 0.56f), wristR = Vec2(0.67f, 0.56f),
                    ),
                    endPose = frontStanding(
                        shoulderY = 0.22f,
                        elbowL = Vec2(0.34f, 0.36f), elbowR = Vec2(0.66f, 0.36f),
                        wristL = Vec2(0.33f, 0.50f), wristR = Vec2(0.67f, 0.50f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.34f, 0.27f), Vec2(0.34f, 0.21f)),
                        MotionArrow(Vec2(0.66f, 0.27f), Vec2(0.66f, 0.21f)),
                    ),
                ),
            ),

            // 22. ROSCA BÍCEPS / MARTELO
            DualViewExerciseSpec(
                key = "biceps_curl",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelos fixos junto ao tronco; flexione sem balançar a lombar.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.46f, 0.17f),
                        shoulder = Vec2(0.46f, 0.28f),
                        elbow = Vec2(0.46f, 0.42f),
                        wrist = Vec2(0.49f, 0.56f),
                        hip = Vec2(0.46f, 0.53f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.46f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.46f, 0.17f),
                        shoulder = Vec2(0.46f, 0.28f),
                        elbow = Vec2(0.48f, 0.42f),
                        wrist = Vec2(0.55f, 0.27f),
                        hip = Vec2(0.46f, 0.53f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.46f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.51f, 0.54f), Vec2(0.56f, 0.29f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.33f, 0.56f), wristR = Vec2(0.67f, 0.56f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.34f, 0.27f), wristR = Vec2(0.66f, 0.27f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(
                        MotionArrow(Vec2(0.33f, 0.53f), Vec2(0.34f, 0.29f)),
                        MotionArrow(Vec2(0.67f, 0.53f), Vec2(0.66f, 0.29f)),
                    ),
                ),
            ),

            // 23. ROSCA SCOTT / CONCENTRADA
            DualViewExerciseSpec(
                key = "preacher_curl",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Axilas apoiadas no banco inclinado; suba e desça controlando sem tirar os braços.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.36f, 0.24f),
                        shoulder = Vec2(0.39f, 0.35f),
                        elbow = Vec2(0.52f, 0.46f),
                        wrist = Vec2(0.64f, 0.56f),
                        hip = Vec2(0.36f, 0.62f),
                        knee = Vec2(0.52f, 0.65f),
                        ankle = Vec2(0.52f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.36f, 0.24f),
                        shoulder = Vec2(0.39f, 0.35f),
                        elbow = Vec2(0.52f, 0.46f),
                        wrist = Vec2(0.47f, 0.29f),
                        hip = Vec2(0.36f, 0.62f),
                        knee = Vec2(0.52f, 0.65f),
                        ankle = Vec2(0.52f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.63f, 0.53f), Vec2(0.49f, 0.31f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.24f, shoulderY = 0.35f, hipY = 0.62f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.36f, 0.47f), elbowR = Vec2(0.64f, 0.47f),
                        wristL = Vec2(0.36f, 0.58f), wristR = Vec2(0.64f, 0.58f),
                    ),
                    endPose = frontStanding(
                        headY = 0.24f, shoulderY = 0.35f, hipY = 0.62f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.36f, 0.47f), elbowR = Vec2(0.64f, 0.47f),
                        wristL = Vec2(0.37f, 0.31f), wristR = Vec2(0.63f, 0.31f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED, hasBarbell = true, barbellTracksWrists = true),
                ),
            ),

            // 24. ROSCA INCLINADA
            DualViewExerciseSpec(
                key = "incline_curl",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Braços caídos atrás do tronco no banco 45°; cotovelos apontam para baixo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.30f),
                        shoulder = Vec2(0.40f, 0.40f),
                        elbow = Vec2(0.36f, 0.56f),
                        wrist = Vec2(0.36f, 0.72f),
                        hip = Vec2(0.55f, 0.64f),
                        knee = Vec2(0.73f, 0.66f),
                        ankle = Vec2(0.74f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.34f, 0.30f),
                        shoulder = Vec2(0.40f, 0.40f),
                        elbow = Vec2(0.37f, 0.56f),
                        wrist = Vec2(0.46f, 0.43f),
                        hip = Vec2(0.55f, 0.64f),
                        knee = Vec2(0.73f, 0.66f),
                        ankle = Vec2(0.74f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_INCLINE, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.37f, 0.69f), Vec2(0.46f, 0.45f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.28f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.33f, 0.54f), elbowR = Vec2(0.67f, 0.54f),
                        wristL = Vec2(0.33f, 0.70f), wristR = Vec2(0.67f, 0.70f),
                    ),
                    endPose = frontStanding(
                        headY = 0.28f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.68f, ankleY = 0.89f,
                        elbowL = Vec2(0.33f, 0.54f), elbowR = Vec2(0.67f, 0.54f),
                        wristL = Vec2(0.34f, 0.40f), wristR = Vec2(0.66f, 0.40f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                ),
            ),

            // 25. ANTEBRAÇO / ROSCA PUNHO
            DualViewExerciseSpec(
                key = "wrist_curl",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Antebraços apoiados e imóveis; movimente apenas a articulação do punho.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.32f, 0.26f),
                        shoulder = Vec2(0.34f, 0.38f),
                        elbow = Vec2(0.45f, 0.55f),
                        wrist = Vec2(0.61f, 0.63f),
                        hip = Vec2(0.35f, 0.62f),
                        knee = Vec2(0.55f, 0.63f),
                        ankle = Vec2(0.56f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.32f, 0.26f),
                        shoulder = Vec2(0.34f, 0.38f),
                        elbow = Vec2(0.45f, 0.55f),
                        wrist = Vec2(0.61f, 0.55f),
                        hip = Vec2(0.35f, 0.62f),
                        knee = Vec2(0.55f, 0.63f),
                        ankle = Vec2(0.56f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.65f, 0.63f), Vec2(0.65f, 0.54f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.65f, ankleY = 0.89f,
                        elbowL = Vec2(0.38f, 0.54f), elbowR = Vec2(0.62f, 0.54f),
                        wristL = Vec2(0.40f, 0.62f), wristR = Vec2(0.60f, 0.62f),
                    ),
                    endPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.65f, ankleY = 0.89f,
                        elbowL = Vec2(0.38f, 0.54f), elbowR = Vec2(0.62f, 0.54f),
                        wristL = Vec2(0.40f, 0.55f), wristR = Vec2(0.60f, 0.55f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED, hasBarbell = true, barbellTracksWrists = true),
                ),
            ),

            // 26. CAMINHADA DO FAZENDEIRO
            DualViewExerciseSpec(
                key = "farmers_walk",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Ombros encaixados para baixo, abdômen travado e passadas curtas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.17f),
                        shoulder = Vec2(0.47f, 0.28f),
                        elbow = Vec2(0.47f, 0.42f),
                        wrist = Vec2(0.47f, 0.56f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.54f, 0.72f),
                        ankle = Vec2(0.58f, 0.89f),
                        kneeFar = Vec2(0.41f, 0.72f),
                        ankleFar = Vec2(0.36f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.51f, 0.17f),
                        shoulder = Vec2(0.51f, 0.28f),
                        elbow = Vec2(0.51f, 0.42f),
                        wrist = Vec2(0.51f, 0.56f),
                        hip = Vec2(0.51f, 0.53f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.41f, 0.89f),
                        kneeFar = Vec2(0.59f, 0.72f),
                        ankleFar = Vec2(0.63f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.54f, 0.24f), Vec2(0.68f, 0.24f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.42f), elbowR = Vec2(0.67f, 0.42f),
                        wristL = Vec2(0.31f, 0.56f), wristR = Vec2(0.69f, 0.56f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.42f), elbowR = Vec2(0.67f, 0.42f),
                        wristL = Vec2(0.31f, 0.56f), wristR = Vec2(0.69f, 0.56f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.27f), Vec2(0.64f, 0.27f), "Ombros nivelados")),
                ),
            ),

            // 27. TRÍCEPS PULLEY
            DualViewExerciseSpec(
                key = "triceps_pushdown",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelos travados junto às costelas; estenda totalmente para baixo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.42f, 0.17f),
                        shoulder = Vec2(0.42f, 0.28f),
                        elbow = Vec2(0.44f, 0.42f),
                        wrist = Vec2(0.57f, 0.37f),
                        hip = Vec2(0.42f, 0.53f),
                        knee = Vec2(0.44f, 0.72f),
                        ankle = Vec2(0.43f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.42f, 0.17f),
                        shoulder = Vec2(0.42f, 0.28f),
                        elbow = Vec2(0.44f, 0.42f),
                        wrist = Vec2(0.47f, 0.58f),
                        hip = Vec2(0.42f, 0.53f),
                        knee = Vec2(0.44f, 0.72f),
                        ankle = Vec2(0.43f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.57f, 0.39f), Vec2(0.49f, 0.57f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.36f, 0.42f), elbowR = Vec2(0.64f, 0.42f),
                        wristL = Vec2(0.41f, 0.36f), wristR = Vec2(0.59f, 0.36f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.36f, 0.42f), elbowR = Vec2(0.64f, 0.42f),
                        wristL = Vec2(0.39f, 0.57f), wristR = Vec2(0.61f, 0.57f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                ),
            ),

            // 28. TRÍCEPS TESTA
            DualViewExerciseSpec(
                key = "skullcrusher",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Cotovelos apontam para cima sem abrir; mova apenas os antebraços.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.31f, 0.39f),
                        wrist = Vec2(0.18f, 0.45f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.54f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.31f, 0.39f),
                        wrist = Vec2(0.30f, 0.22f),
                        hip = Vec2(0.62f, 0.60f),
                        knee = Vec2(0.79f, 0.63f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.19f, 0.42f), Vec2(0.29f, 0.23f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.31f, wristY = 0.19f, elbowHalf = 0.14f, wristHalf = 0.13f),
                    endPose = topSupine(elbowY = 0.31f, wristY = 0.31f, elbowHalf = 0.14f, wristHalf = 0.13f),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true, barbellTracksWrists = true),
                    guides = listOf(PostureGuide(Vec2(0.31f, 0.36f), Vec2(0.19f, 0.37f), "Cotovelos paralelos")),
                ),
            ),

            // 29. TRÍCEPS FRANCÊS
            DualViewExerciseSpec(
                key = "overhead_triceps",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelos apontados para cima e fechados; estenda acima da cabeça.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.19f),
                        shoulder = Vec2(0.47f, 0.30f),
                        elbow = Vec2(0.46f, 0.15f),
                        wrist = Vec2(0.38f, 0.27f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.47f, 0.73f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.19f),
                        shoulder = Vec2(0.47f, 0.30f),
                        elbow = Vec2(0.46f, 0.15f),
                        wrist = Vec2(0.46f, 0.05f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.47f, 0.73f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.37f, 0.25f), Vec2(0.44f, 0.07f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.19f, shoulderY = 0.30f,
                        elbowL = Vec2(0.40f, 0.15f), elbowR = Vec2(0.60f, 0.15f),
                        wristL = Vec2(0.45f, 0.25f), wristR = Vec2(0.55f, 0.25f),
                    ),
                    endPose = frontStanding(
                        headY = 0.19f, shoulderY = 0.30f,
                        elbowL = Vec2(0.40f, 0.15f), elbowR = Vec2(0.60f, 0.15f),
                        wristL = Vec2(0.45f, 0.05f), wristR = Vec2(0.55f, 0.05f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                ),
            ),

            // 30. MERGULHO PARALELAS / BANCO
            DualViewExerciseSpec(
                key = "dips",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Desça até ~90° nos cotovelos mantendo os ombros longe das orelhas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.20f),
                        shoulder = Vec2(0.47f, 0.31f),
                        elbow = Vec2(0.46f, 0.42f),
                        wrist = Vec2(0.47f, 0.52f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.43f, 0.86f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.50f, 0.32f),
                        shoulder = Vec2(0.49f, 0.43f),
                        elbow = Vec2(0.36f, 0.49f),
                        wrist = Vec2(0.47f, 0.52f),
                        hip = Vec2(0.47f, 0.66f),
                        knee = Vec2(0.46f, 0.79f),
                        ankle = Vec2(0.43f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                    arrows = listOf(MotionArrow(Vec2(0.43f, 0.32f), Vec2(0.45f, 0.44f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.20f, shoulderY = 0.31f, hipY = 0.55f, kneeY = 0.72f, ankleY = 0.86f,
                        elbowL = Vec2(0.33f, 0.42f), elbowR = Vec2(0.67f, 0.42f),
                        wristL = Vec2(0.33f, 0.52f), wristR = Vec2(0.67f, 0.52f),
                    ),
                    endPose = frontStanding(
                        headY = 0.32f, shoulderY = 0.43f, hipY = 0.66f, kneeY = 0.79f, ankleY = 0.89f,
                        elbowL = Vec2(0.28f, 0.47f), elbowR = Vec2(0.72f, 0.47f),
                        wristL = Vec2(0.33f, 0.52f), wristR = Vec2(0.67f, 0.52f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 31. TRÍCEPS COICE
            DualViewExerciseSpec(
                key = "triceps_kickback",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Cotovelo fixo alto ao lado do tronco; estenda o antebraço totalmente para trás.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.67f, 0.34f),
                        shoulder = Vec2(0.58f, 0.39f),
                        elbow = Vec2(0.44f, 0.41f),
                        wrist = Vec2(0.45f, 0.56f),
                        hip = Vec2(0.36f, 0.48f),
                        knee = Vec2(0.41f, 0.70f),
                        ankle = Vec2(0.39f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.67f, 0.34f),
                        shoulder = Vec2(0.58f, 0.39f),
                        elbow = Vec2(0.44f, 0.41f),
                        wrist = Vec2(0.28f, 0.41f),
                        hip = Vec2(0.36f, 0.48f),
                        knee = Vec2(0.41f, 0.70f),
                        ankle = Vec2(0.39f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.42f, 0.55f), Vec2(0.28f, 0.43f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.46f, wristY = 0.46f, elbowHalf = 0.16f, wristHalf = 0.16f, headX = 0.24f, shoulderX = 0.35f, hipX = 0.60f, ankleX = 0.72f),
                    endPose = topSupine(elbowY = 0.46f, wristY = 0.62f, elbowHalf = 0.16f, wristHalf = 0.16f, headX = 0.24f, shoulderX = 0.35f, hipX = 0.60f, ankleX = 0.72f),
                    equip = EquipProp(EquipKind.NONE, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.47f, 0.68f), Vec2(0.62f, 0.68f))),
                ),
            ),

            // 32. AGACHAMENTO
            DualViewExerciseSpec(
                key = "squat",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Joelhos acompanham a ponta dos pés; coluna neutra e calcanhares firmes no solo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.16f),
                        shoulder = Vec2(0.47f, 0.27f),
                        elbow = Vec2(0.44f, 0.37f),
                        wrist = Vec2(0.46f, 0.26f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.48f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.57f, 0.36f),
                        shoulder = Vec2(0.51f, 0.44f),
                        elbow = Vec2(0.47f, 0.54f),
                        wrist = Vec2(0.50f, 0.43f),
                        hip = Vec2(0.35f, 0.66f),
                        knee = Vec2(0.57f, 0.70f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true),
                    arrows = listOf(MotionArrow(Vec2(0.44f, 0.52f), Vec2(0.35f, 0.64f))),
                    guides = listOf(PostureGuide(Vec2(0.35f, 0.66f), Vec2(0.51f, 0.44f), "Coluna alinhada")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.30f, 0.34f), elbowR = Vec2(0.70f, 0.34f),
                        wristL = Vec2(0.28f, 0.25f), wristR = Vec2(0.72f, 0.25f),
                        kneeHalf = 0.11f, ankleHalf = 0.11f,
                    ),
                    endPose = frontStanding(
                        headY = 0.36f, shoulderY = 0.46f, hipY = 0.66f, kneeY = 0.69f, ankleY = 0.89f,
                        kneeHalf = 0.16f, ankleHalf = 0.12f,
                        elbowL = Vec2(0.29f, 0.53f), elbowR = Vec2(0.71f, 0.53f),
                        wristL = Vec2(0.28f, 0.44f), wristR = Vec2(0.72f, 0.44f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    guides = listOf(PostureGuide(Vec2(0.34f, 0.69f), Vec2(0.38f, 0.89f), "Joelhos para fora")),
                ),
            ),

            // 33. LEG PRESS
            DualViewExerciseSpec(
                key = "leg_press",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Lombar e sacro colados no encosto; não trave totalmente os joelhos no topo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.24f, 0.48f),
                        shoulder = Vec2(0.29f, 0.56f),
                        elbow = Vec2(0.36f, 0.65f),
                        wrist = Vec2(0.45f, 0.70f),
                        hip = Vec2(0.42f, 0.72f),
                        knee = Vec2(0.60f, 0.45f),
                        ankle = Vec2(0.76f, 0.31f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.24f, 0.48f),
                        shoulder = Vec2(0.29f, 0.56f),
                        elbow = Vec2(0.36f, 0.65f),
                        wrist = Vec2(0.45f, 0.70f),
                        hip = Vec2(0.42f, 0.72f),
                        knee = Vec2(0.46f, 0.53f),
                        ankle = Vec2(0.62f, 0.41f),
                    ),
                    equip = EquipProp(EquipKind.LEG_PRESS_SLED),
                    arrows = listOf(MotionArrow(Vec2(0.76f, 0.28f), Vec2(0.62f, 0.38f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.64f, shoulderY = 0.58f, hipY = 0.54f, kneeY = 0.35f, ankleY = 0.21f,
                        kneeHalf = 0.12f, ankleHalf = 0.12f,
                        elbowL = Vec2(0.34f, 0.64f), elbowR = Vec2(0.66f, 0.64f),
                        wristL = Vec2(0.32f, 0.56f), wristR = Vec2(0.68f, 0.56f),
                    ),
                    endPose = frontStanding(
                        headY = 0.64f, shoulderY = 0.58f, hipY = 0.54f, kneeY = 0.46f, ankleY = 0.36f,
                        kneeHalf = 0.14f, ankleHalf = 0.12f,
                        elbowL = Vec2(0.34f, 0.64f), elbowR = Vec2(0.66f, 0.64f),
                        wristL = Vec2(0.32f, 0.56f), wristR = Vec2(0.68f, 0.56f),
                    ),
                    equip = EquipProp(EquipKind.MACHINE_SEAT),
                ),
            ),

            // 34. CADEIRA EXTENSORA
            DualViewExerciseSpec(
                key = "leg_extension",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Joelhos alinhados ao eixo da máquina; estenda sem levantar o quadril do assento.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.38f, 0.52f),
                        wrist = Vec2(0.44f, 0.63f),
                        hip = Vec2(0.38f, 0.63f),
                        knee = Vec2(0.58f, 0.63f),
                        ankle = Vec2(0.56f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.38f, 0.52f),
                        wrist = Vec2(0.44f, 0.63f),
                        hip = Vec2(0.38f, 0.63f),
                        knee = Vec2(0.58f, 0.63f),
                        ankle = Vec2(0.80f, 0.63f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                    arrows = listOf(MotionArrow(Vec2(0.58f, 0.86f), Vec2(0.79f, 0.67f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.65f, ankleY = 0.88f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.32f, 0.61f), wristR = Vec2(0.68f, 0.61f),
                    ),
                    endPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.65f, ankleY = 0.65f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.32f, 0.61f), wristR = Vec2(0.68f, 0.61f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                ),
            ),

            // 35. AFUNDO / PASSADA
            DualViewExerciseSpec(
                key = "lunge",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Descida vertical formando ~90° nos dois joelhos; base na largura do quadril.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.50f, 0.17f),
                        shoulder = Vec2(0.50f, 0.28f),
                        elbow = Vec2(0.50f, 0.42f),
                        wrist = Vec2(0.50f, 0.55f),
                        hip = Vec2(0.50f, 0.53f),
                        knee = Vec2(0.63f, 0.71f),
                        ankle = Vec2(0.67f, 0.89f),
                        kneeFar = Vec2(0.37f, 0.71f),
                        ankleFar = Vec2(0.31f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.50f, 0.32f),
                        shoulder = Vec2(0.50f, 0.43f),
                        elbow = Vec2(0.50f, 0.56f),
                        wrist = Vec2(0.50f, 0.68f),
                        hip = Vec2(0.49f, 0.67f),
                        knee = Vec2(0.68f, 0.69f),
                        ankle = Vec2(0.67f, 0.89f),
                        kneeFar = Vec2(0.47f, 0.86f),
                        ankleFar = Vec2(0.30f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.44f, 0.53f), Vec2(0.44f, 0.67f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.33f, 0.55f), wristR = Vec2(0.67f, 0.55f),
                        kneeHalf = 0.10f, ankleHalf = 0.10f,
                    ),
                    endPose = frontStanding(
                        headY = 0.32f, shoulderY = 0.43f, hipY = 0.67f, kneeY = 0.74f, ankleY = 0.89f,
                        kneeHalf = 0.10f, ankleHalf = 0.10f,
                        elbowL = Vec2(0.34f, 0.56f), elbowR = Vec2(0.66f, 0.56f),
                        wristL = Vec2(0.33f, 0.68f), wristR = Vec2(0.67f, 0.68f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                    guides = listOf(PostureGuide(Vec2(0.40f, 0.68f), Vec2(0.40f, 0.89f), "Base firme")),
                ),
            ),

            // 36. AGACHAMENTO BÚLGARO
            DualViewExerciseSpec(
                key = "bulgarian_squat",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Pé de trás apoiado no banco; empurre firme pela perna da frente.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.56f, 0.18f),
                        shoulder = Vec2(0.55f, 0.29f),
                        elbow = Vec2(0.55f, 0.43f),
                        wrist = Vec2(0.55f, 0.56f),
                        hip = Vec2(0.54f, 0.54f),
                        knee = Vec2(0.67f, 0.72f),
                        ankle = Vec2(0.69f, 0.89f),
                        kneeFar = Vec2(0.41f, 0.71f),
                        ankleFar = Vec2(0.28f, 0.62f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.58f, 0.32f),
                        shoulder = Vec2(0.56f, 0.43f),
                        elbow = Vec2(0.55f, 0.56f),
                        wrist = Vec2(0.55f, 0.68f),
                        hip = Vec2(0.52f, 0.67f),
                        knee = Vec2(0.70f, 0.69f),
                        ankle = Vec2(0.69f, 0.89f),
                        kneeFar = Vec2(0.44f, 0.82f),
                        ankleFar = Vec2(0.28f, 0.62f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasDumbbells = true),
                    arrows = listOf(MotionArrow(Vec2(0.50f, 0.53f), Vec2(0.50f, 0.66f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.33f, 0.55f), wristR = Vec2(0.67f, 0.55f),
                    ),
                    endPose = frontStanding(
                        headY = 0.32f, shoulderY = 0.43f, hipY = 0.67f, kneeY = 0.73f, ankleY = 0.89f,
                        elbowL = Vec2(0.34f, 0.56f), elbowR = Vec2(0.66f, 0.56f),
                        wristL = Vec2(0.33f, 0.68f), wristR = Vec2(0.67f, 0.68f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasDumbbells = true),
                ),
            ),

            // 37. STIFF / RDL / BOM DIA
            DualViewExerciseSpec(
                key = "rdl",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Dobradiça de quadril com joelhos destravados e coluna reta; barra rente às pernas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.16f),
                        shoulder = Vec2(0.47f, 0.27f),
                        elbow = Vec2(0.48f, 0.41f),
                        wrist = Vec2(0.49f, 0.54f),
                        hip = Vec2(0.47f, 0.53f),
                        knee = Vec2(0.47f, 0.72f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.71f, 0.42f),
                        shoulder = Vec2(0.62f, 0.46f),
                        elbow = Vec2(0.59f, 0.60f),
                        wrist = Vec2(0.56f, 0.73f),
                        hip = Vec2(0.34f, 0.52f),
                        knee = Vec2(0.46f, 0.71f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.46f, 0.52f), Vec2(0.35f, 0.52f))),
                    guides = listOf(PostureGuide(Vec2(0.34f, 0.52f), Vec2(0.62f, 0.46f), "Coluna neutra")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.41f), elbowR = Vec2(0.67f, 0.41f),
                        wristL = Vec2(0.33f, 0.54f), wristR = Vec2(0.67f, 0.54f),
                    ),
                    endPose = frontStanding(
                        headY = 0.42f, shoulderY = 0.47f, hipY = 0.54f, kneeY = 0.72f, ankleY = 0.89f,
                        elbowL = Vec2(0.33f, 0.60f), elbowR = Vec2(0.67f, 0.60f),
                        wristL = Vec2(0.33f, 0.73f), wristR = Vec2(0.67f, 0.73f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                ),
            ),

            // 38. MESA FLEXORA
            DualViewExerciseSpec(
                key = "leg_curl_lying",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Pressione o quadril no banco enquanto flexiona os joelhos em direção aos glúteos.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.55f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.31f, 0.67f),
                        wrist = Vec2(0.27f, 0.74f),
                        hip = Vec2(0.56f, 0.58f),
                        knee = Vec2(0.71f, 0.59f),
                        ankle = Vec2(0.87f, 0.60f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.55f),
                        shoulder = Vec2(0.34f, 0.57f),
                        elbow = Vec2(0.31f, 0.67f),
                        wrist = Vec2(0.27f, 0.74f),
                        hip = Vec2(0.56f, 0.58f),
                        knee = Vec2(0.71f, 0.59f),
                        ankle = Vec2(0.61f, 0.39f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                    arrows = listOf(MotionArrow(Vec2(0.86f, 0.56f), Vec2(0.64f, 0.39f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.50f, shoulderY = 0.53f, hipY = 0.58f, kneeY = 0.68f, ankleY = 0.85f,
                        elbowL = Vec2(0.32f, 0.58f), elbowR = Vec2(0.68f, 0.58f),
                        wristL = Vec2(0.32f, 0.67f), wristR = Vec2(0.68f, 0.67f),
                    ),
                    endPose = frontStanding(
                        headY = 0.50f, shoulderY = 0.53f, hipY = 0.58f, kneeY = 0.68f, ankleY = 0.48f,
                        elbowL = Vec2(0.32f, 0.58f), elbowR = Vec2(0.68f, 0.58f),
                        wristL = Vec2(0.32f, 0.67f), wristR = Vec2(0.68f, 0.67f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                ),
            ),

            // 39. CADEIRA FLEXORA
            DualViewExerciseSpec(
                key = "leg_curl_seated",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Trave as coxas no apoio superior e puxe os calcanhares para baixo e para trás.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.41f, 0.50f),
                        wrist = Vec2(0.52f, 0.55f),
                        hip = Vec2(0.38f, 0.63f),
                        knee = Vec2(0.58f, 0.63f),
                        ankle = Vec2(0.80f, 0.63f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.41f, 0.50f),
                        wrist = Vec2(0.52f, 0.55f),
                        hip = Vec2(0.38f, 0.63f),
                        knee = Vec2(0.58f, 0.63f),
                        ankle = Vec2(0.51f, 0.85f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                    arrows = listOf(MotionArrow(Vec2(0.79f, 0.67f), Vec2(0.55f, 0.85f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.64f, ankleY = 0.65f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.35f, 0.58f), wristR = Vec2(0.65f, 0.58f),
                    ),
                    endPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.64f, ankleY = 0.87f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.35f, 0.58f), wristR = Vec2(0.65f, 0.58f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                ),
            ),

            // 40. ELEVAÇÃO PÉLVICA
            DualViewExerciseSpec(
                key = "hip_thrust",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Base das escápulas apoiada no banco; queixo recolhido e tíbias verticais no topo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.27f, 0.53f),
                        shoulder = Vec2(0.34f, 0.59f),
                        elbow = Vec2(0.41f, 0.68f),
                        wrist = Vec2(0.52f, 0.72f),
                        hip = Vec2(0.52f, 0.80f),
                        knee = Vec2(0.68f, 0.65f),
                        ankle = Vec2(0.72f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.25f, 0.49f),
                        shoulder = Vec2(0.33f, 0.55f),
                        elbow = Vec2(0.42f, 0.58f),
                        wrist = Vec2(0.52f, 0.56f),
                        hip = Vec2(0.52f, 0.56f),
                        knee = Vec2(0.71f, 0.57f),
                        ankle = Vec2(0.72f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT, hasBarbell = true),
                    arrows = listOf(MotionArrow(Vec2(0.52f, 0.77f), Vec2(0.52f, 0.58f))),
                    guides = listOf(PostureGuide(Vec2(0.33f, 0.55f), Vec2(0.71f, 0.57f), "Quadril alinhado")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.45f, shoulderY = 0.54f, hipY = 0.74f, kneeY = 0.68f, ankleY = 0.89f,
                        kneeHalf = 0.14f, ankleHalf = 0.14f,
                        elbowL = Vec2(0.34f, 0.62f), elbowR = Vec2(0.66f, 0.62f),
                        wristL = Vec2(0.38f, 0.72f), wristR = Vec2(0.62f, 0.72f),
                    ),
                    endPose = frontStanding(
                        headY = 0.44f, shoulderY = 0.52f, hipY = 0.56f, kneeY = 0.64f, ankleY = 0.89f,
                        kneeHalf = 0.15f, ankleHalf = 0.14f,
                        elbowL = Vec2(0.34f, 0.55f), elbowR = Vec2(0.66f, 0.55f),
                        wristL = Vec2(0.38f, 0.56f), wristR = Vec2(0.62f, 0.56f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                ),
            ),

            // 41. GLÚTEO COICE
            DualViewExerciseSpec(
                key = "glute_kickback",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Empurre a perna para trás contraindo o glúteo sem arquear a lombar.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.54f, 0.22f),
                        shoulder = Vec2(0.52f, 0.33f),
                        elbow = Vec2(0.62f, 0.36f),
                        wrist = Vec2(0.72f, 0.36f),
                        hip = Vec2(0.43f, 0.53f),
                        knee = Vec2(0.45f, 0.72f),
                        ankle = Vec2(0.45f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.54f, 0.22f),
                        shoulder = Vec2(0.52f, 0.33f),
                        elbow = Vec2(0.62f, 0.36f),
                        wrist = Vec2(0.72f, 0.36f),
                        hip = Vec2(0.43f, 0.53f),
                        knee = Vec2(0.26f, 0.57f),
                        ankle = Vec2(0.14f, 0.56f),
                        kneeFar = Vec2(0.45f, 0.72f),
                        ankleFar = Vec2(0.45f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_LOW),
                    arrows = listOf(MotionArrow(Vec2(0.41f, 0.85f), Vec2(0.17f, 0.58f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.36f, 0.38f), elbowR = Vec2(0.64f, 0.38f),
                        wristL = Vec2(0.40f, 0.34f), wristR = Vec2(0.60f, 0.34f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.36f, 0.38f), elbowR = Vec2(0.64f, 0.38f),
                        wristL = Vec2(0.40f, 0.34f), wristR = Vec2(0.60f, 0.34f),
                    ).copy(kneeR = Vec2(0.58f, 0.62f), ankleR = Vec2(0.58f, 0.72f)),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 42. ABDUTORA / ADUTORA
            DualViewExerciseSpec(
                key = "abductor_machine",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Pelve bem apoiada no encosto; controle a abertura e o fechamento das coxas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.25f),
                        shoulder = Vec2(0.36f, 0.37f),
                        elbow = Vec2(0.42f, 0.50f),
                        wrist = Vec2(0.52f, 0.56f),
                        hip = Vec2(0.38f, 0.62f),
                        knee = Vec2(0.59f, 0.62f),
                        ankle = Vec2(0.60f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.34f, 0.25f),
                        shoulder = Vec2(0.36f, 0.37f),
                        elbow = Vec2(0.42f, 0.50f),
                        wrist = Vec2(0.52f, 0.56f),
                        hip = Vec2(0.38f, 0.62f),
                        knee = Vec2(0.57f, 0.64f),
                        ankle = Vec2(0.58f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.40f, wristY = 0.48f, elbowHalf = 0.16f, wristHalf = 0.18f, headX = 0.28f, shoulderX = 0.34f, hipX = 0.44f, ankleX = 0.74f)
                        .copy(kneeL = Vec2(0.68f, 0.43f), kneeR = Vec2(0.68f, 0.57f), ankleL = Vec2(0.78f, 0.44f), ankleR = Vec2(0.78f, 0.56f)),
                    endPose = topSupine(elbowY = 0.40f, wristY = 0.48f, elbowHalf = 0.16f, wristHalf = 0.18f, headX = 0.28f, shoulderX = 0.34f, hipX = 0.44f, ankleX = 0.74f)
                        .copy(kneeL = Vec2(0.64f, 0.25f), kneeR = Vec2(0.64f, 0.75f), ankleL = Vec2(0.72f, 0.24f), ankleR = Vec2(0.72f, 0.76f)),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(
                        MotionArrow(Vec2(0.68f, 0.41f), Vec2(0.64f, 0.26f)),
                        MotionArrow(Vec2(0.68f, 0.59f), Vec2(0.64f, 0.74f)),
                    ),
                ),
            ),

            // 43. PANTURRILHA EM PÉ
            DualViewExerciseSpec(
                key = "calf_standing",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Amplitude completa: alongue o calcanhar embaixo e pause no pico em cima.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.28f),
                        elbow = Vec2(0.48f, 0.42f),
                        wrist = Vec2(0.48f, 0.54f),
                        hip = Vec2(0.48f, 0.53f),
                        knee = Vec2(0.48f, 0.71f),
                        ankle = Vec2(0.48f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.12f),
                        shoulder = Vec2(0.48f, 0.23f),
                        elbow = Vec2(0.48f, 0.37f),
                        wrist = Vec2(0.48f, 0.49f),
                        hip = Vec2(0.48f, 0.48f),
                        knee = Vec2(0.48f, 0.66f),
                        ankle = Vec2(0.48f, 0.83f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.55f, 0.88f), Vec2(0.55f, 0.80f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.34f, 0.54f), wristR = Vec2(0.66f, 0.54f),
                    ),
                    endPose = frontStanding(
                        headY = 0.12f, shoulderY = 0.23f, hipY = 0.48f, kneeY = 0.67f, ankleY = 0.83f,
                        elbowL = Vec2(0.34f, 0.37f), elbowR = Vec2(0.66f, 0.37f),
                        wristL = Vec2(0.34f, 0.49f), wristR = Vec2(0.66f, 0.49f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 44. PANTURRILHA SENTADO
            DualViewExerciseSpec(
                key = "calf_seated",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Joelhos a 90° sob o apoio; eleve os calcanhares ao máximo pausando no topo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.44f, 0.49f),
                        wrist = Vec2(0.56f, 0.55f),
                        hip = Vec2(0.37f, 0.62f),
                        knee = Vec2(0.58f, 0.62f),
                        ankle = Vec2(0.58f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.34f, 0.26f),
                        shoulder = Vec2(0.36f, 0.38f),
                        elbow = Vec2(0.44f, 0.49f),
                        wrist = Vec2(0.56f, 0.53f),
                        hip = Vec2(0.37f, 0.62f),
                        knee = Vec2(0.58f, 0.57f),
                        ankle = Vec2(0.58f, 0.83f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                    arrows = listOf(MotionArrow(Vec2(0.64f, 0.88f), Vec2(0.64f, 0.79f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.64f, ankleY = 0.89f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.38f, 0.58f), wristR = Vec2(0.62f, 0.58f),
                    ),
                    endPose = frontStanding(
                        headY = 0.26f, shoulderY = 0.38f, hipY = 0.62f, kneeY = 0.59f, ankleY = 0.83f,
                        elbowL = Vec2(0.34f, 0.50f), elbowR = Vec2(0.66f, 0.50f),
                        wristL = Vec2(0.38f, 0.56f), wristR = Vec2(0.62f, 0.56f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_SEATED),
                ),
            ),

            // 45. ABDOMINAL SUPRA
            DualViewExerciseSpec(
                key = "crunch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Enrole a parte alta da coluna aproximando costelas e pelve sem puxar o pescoço.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.18f, 0.83f),
                        shoulder = Vec2(0.31f, 0.85f),
                        elbow = Vec2(0.28f, 0.77f),
                        wrist = Vec2(0.21f, 0.79f),
                        hip = Vec2(0.55f, 0.86f),
                        knee = Vec2(0.71f, 0.65f),
                        ankle = Vec2(0.83f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.31f, 0.64f),
                        shoulder = Vec2(0.39f, 0.72f),
                        elbow = Vec2(0.41f, 0.64f),
                        wrist = Vec2(0.34f, 0.61f),
                        hip = Vec2(0.55f, 0.86f),
                        knee = Vec2(0.71f, 0.65f),
                        ankle = Vec2(0.83f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.24f, 0.76f), Vec2(0.34f, 0.62f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.72f, shoulderY = 0.76f, hipY = 0.85f, kneeY = 0.66f, ankleY = 0.88f,
                        elbowL = Vec2(0.26f, 0.74f), elbowR = Vec2(0.74f, 0.74f),
                        wristL = Vec2(0.38f, 0.70f), wristR = Vec2(0.62f, 0.70f),
                    ),
                    endPose = frontStanding(
                        headY = 0.56f, shoulderY = 0.64f, hipY = 0.85f, kneeY = 0.66f, ankleY = 0.88f,
                        elbowL = Vec2(0.29f, 0.58f), elbowR = Vec2(0.71f, 0.58f),
                        wristL = Vec2(0.40f, 0.55f), wristR = Vec2(0.60f, 0.55f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 46. ELEVAÇÃO DE PERNAS DEITADO
            DualViewExerciseSpec(
                key = "leg_raise",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Mantenha a lombar colada ao colchonete durante toda a descida das pernas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.18f, 0.82f),
                        shoulder = Vec2(0.30f, 0.85f),
                        elbow = Vec2(0.39f, 0.87f),
                        wrist = Vec2(0.48f, 0.88f),
                        hip = Vec2(0.52f, 0.86f),
                        knee = Vec2(0.70f, 0.86f),
                        ankle = Vec2(0.87f, 0.85f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.18f, 0.82f),
                        shoulder = Vec2(0.30f, 0.85f),
                        elbow = Vec2(0.39f, 0.87f),
                        wrist = Vec2(0.48f, 0.88f),
                        hip = Vec2(0.52f, 0.86f),
                        knee = Vec2(0.53f, 0.66f),
                        ankle = Vec2(0.53f, 0.46f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.84f, 0.81f), Vec2(0.56f, 0.48f))),
                    guides = listOf(PostureGuide(Vec2(0.30f, 0.88f), Vec2(0.52f, 0.88f), "Lombar no chão")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.78f, shoulderY = 0.81f, hipY = 0.85f, kneeY = 0.86f, ankleY = 0.87f,
                        elbowL = Vec2(0.32f, 0.84f), elbowR = Vec2(0.68f, 0.84f),
                        wristL = Vec2(0.32f, 0.87f), wristR = Vec2(0.68f, 0.87f),
                    ),
                    endPose = frontStanding(
                        headY = 0.78f, shoulderY = 0.81f, hipY = 0.85f, kneeY = 0.64f, ankleY = 0.45f,
                        elbowL = Vec2(0.32f, 0.84f), elbowR = Vec2(0.68f, 0.84f),
                        wristL = Vec2(0.32f, 0.87f), wristR = Vec2(0.68f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 47. ABDOMINAL POLIA / MÁQUINA
            DualViewExerciseSpec(
                key = "cable_crunch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Ajoelhado com quadril fixo; flexione a coluna levando os cotovelos em direção às coxas.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.50f, 0.30f),
                        shoulder = Vec2(0.49f, 0.40f),
                        elbow = Vec2(0.56f, 0.36f),
                        wrist = Vec2(0.53f, 0.27f),
                        hip = Vec2(0.46f, 0.64f),
                        knee = Vec2(0.53f, 0.88f),
                        ankle = Vec2(0.33f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.64f, 0.56f),
                        shoulder = Vec2(0.58f, 0.59f),
                        elbow = Vec2(0.57f, 0.72f),
                        wrist = Vec2(0.61f, 0.59f),
                        hip = Vec2(0.46f, 0.64f),
                        knee = Vec2(0.53f, 0.88f),
                        ankle = Vec2(0.33f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                    arrows = listOf(MotionArrow(Vec2(0.57f, 0.42f), Vec2(0.61f, 0.68f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.28f, shoulderY = 0.39f, hipY = 0.64f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.37f, 0.35f), elbowR = Vec2(0.63f, 0.35f),
                        wristL = Vec2(0.42f, 0.26f), wristR = Vec2(0.58f, 0.26f),
                    ),
                    endPose = frontStanding(
                        headY = 0.56f, shoulderY = 0.60f, hipY = 0.66f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.39f, 0.71f), elbowR = Vec2(0.61f, 0.71f),
                        wristL = Vec2(0.43f, 0.58f), wristR = Vec2(0.57f, 0.58f),
                    ),
                    equip = EquipProp(EquipKind.CABLE_TOP),
                ),
            ),

            // 48. ELEVAÇÃO DE PERNAS NA BARRA
            DualViewExerciseSpec(
                key = "hanging_leg_raise",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Pendurado sem balançar; enrole a pelve para cima elevando joelhos ou pés.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.29f),
                        shoulder = Vec2(0.48f, 0.39f),
                        elbow = Vec2(0.49f, 0.25f),
                        wrist = Vec2(0.50f, 0.13f),
                        hip = Vec2(0.48f, 0.60f),
                        knee = Vec2(0.48f, 0.75f),
                        ankle = Vec2(0.48f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.29f),
                        shoulder = Vec2(0.48f, 0.39f),
                        elbow = Vec2(0.49f, 0.25f),
                        wrist = Vec2(0.50f, 0.13f),
                        hip = Vec2(0.50f, 0.59f),
                        knee = Vec2(0.67f, 0.56f),
                        ankle = Vec2(0.82f, 0.53f),
                    ),
                    equip = EquipProp(EquipKind.PULLUP_BAR),
                    arrows = listOf(MotionArrow(Vec2(0.53f, 0.85f), Vec2(0.79f, 0.57f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.29f, shoulderY = 0.39f, hipY = 0.60f, kneeY = 0.75f, ankleY = 0.89f,
                        elbowL = Vec2(0.32f, 0.25f), elbowR = Vec2(0.68f, 0.25f),
                        wristL = Vec2(0.32f, 0.13f), wristR = Vec2(0.68f, 0.13f),
                    ),
                    endPose = frontStanding(
                        headY = 0.29f, shoulderY = 0.39f, hipY = 0.59f, kneeY = 0.54f, ankleY = 0.52f,
                        elbowL = Vec2(0.32f, 0.25f), elbowR = Vec2(0.68f, 0.25f),
                        wristL = Vec2(0.32f, 0.13f), wristR = Vec2(0.68f, 0.13f),
                    ),
                    equip = EquipProp(EquipKind.PULLUP_BAR),
                ),
            ),

            // 49. RODA ABDOMINAL
            DualViewExerciseSpec(
                key = "ab_wheel",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Mantenha glúteos e abdômen contraídos ao rolar à frente sem deixar a lombar cair.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.54f, 0.43f),
                        shoulder = Vec2(0.50f, 0.52f),
                        elbow = Vec2(0.53f, 0.69f),
                        wrist = Vec2(0.56f, 0.85f),
                        hip = Vec2(0.37f, 0.64f),
                        knee = Vec2(0.34f, 0.88f),
                        ankle = Vec2(0.18f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.75f, 0.67f),
                        shoulder = Vec2(0.69f, 0.73f),
                        elbow = Vec2(0.78f, 0.79f),
                        wrist = Vec2(0.86f, 0.85f),
                        hip = Vec2(0.50f, 0.78f),
                        knee = Vec2(0.34f, 0.88f),
                        ankle = Vec2(0.18f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.58f, 0.83f), Vec2(0.84f, 0.83f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.42f, shoulderY = 0.52f, hipY = 0.65f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.38f, 0.68f), elbowR = Vec2(0.62f, 0.68f),
                        wristL = Vec2(0.45f, 0.84f), wristR = Vec2(0.55f, 0.84f),
                    ),
                    endPose = frontStanding(
                        headY = 0.67f, shoulderY = 0.73f, hipY = 0.79f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.41f, 0.79f), elbowR = Vec2(0.59f, 0.79f),
                        wristL = Vec2(0.45f, 0.84f), wristR = Vec2(0.55f, 0.84f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 50. PRANCHA ISOMÉTRICA
            DualViewExerciseSpec(
                key = "plank",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Antebraços sob os ombros; corpo formando linha reta dos tornozelos à cabeça.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.20f, 0.62f),
                        shoulder = Vec2(0.30f, 0.68f),
                        elbow = Vec2(0.30f, 0.86f),
                        wrist = Vec2(0.22f, 0.87f),
                        hip = Vec2(0.56f, 0.74f),
                        knee = Vec2(0.71f, 0.81f),
                        ankle = Vec2(0.84f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.20f, 0.62f),
                        shoulder = Vec2(0.30f, 0.68f),
                        elbow = Vec2(0.30f, 0.86f),
                        wrist = Vec2(0.22f, 0.87f),
                        hip = Vec2(0.56f, 0.74f),
                        knee = Vec2(0.71f, 0.81f),
                        ankle = Vec2(0.84f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    guides = listOf(PostureGuide(Vec2(0.30f, 0.68f), Vec2(0.84f, 0.87f), "Alinhamento neutro")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.34f, wristY = 0.24f, elbowHalf = 0.14f, wristHalf = 0.12f),
                    endPose = topSupine(elbowY = 0.34f, wristY = 0.24f, elbowHalf = 0.14f, wristHalf = 0.12f),
                    equip = EquipProp(EquipKind.NONE),
                    guides = listOf(PostureGuide(Vec2(0.36f, 0.50f), Vec2(0.88f, 0.50f), "Sem desvio lateral")),
                ),
            ),

            // 51. PRANCHA LATERAL
            DualViewExerciseSpec(
                key = "side_plank",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelo alinhado abaixo do ombro; eleve o quadril formando linha reta.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.24f, 0.45f),
                        shoulder = Vec2(0.33f, 0.55f),
                        elbow = Vec2(0.32f, 0.87f),
                        wrist = Vec2(0.24f, 0.87f),
                        hip = Vec2(0.57f, 0.69f),
                        knee = Vec2(0.71f, 0.78f),
                        ankle = Vec2(0.84f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.24f, 0.45f),
                        shoulder = Vec2(0.33f, 0.55f),
                        elbow = Vec2(0.32f, 0.87f),
                        wrist = Vec2(0.24f, 0.87f),
                        hip = Vec2(0.57f, 0.69f),
                        knee = Vec2(0.71f, 0.78f),
                        ankle = Vec2(0.84f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    guides = listOf(PostureGuide(Vec2(0.33f, 0.55f), Vec2(0.84f, 0.87f), "Quadril elevado")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.48f, shoulderY = 0.57f, hipY = 0.70f, kneeY = 0.79f, ankleY = 0.87f,
                        elbowL = Vec2(0.38f, 0.86f), elbowR = Vec2(0.62f, 0.58f),
                        wristL = Vec2(0.45f, 0.87f), wristR = Vec2(0.64f, 0.68f),
                    ),
                    endPose = frontStanding(
                        headY = 0.48f, shoulderY = 0.57f, hipY = 0.70f, kneeY = 0.79f, ankleY = 0.87f,
                        elbowL = Vec2(0.38f, 0.86f), elbowR = Vec2(0.62f, 0.58f),
                        wristL = Vec2(0.45f, 0.87f), wristR = Vec2(0.64f, 0.68f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 52. PALLOF PRESS
            DualViewExerciseSpec(
                key = "pallof_press",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Empurre à frente e resista à tração lateral da polia mantendo tronco imóvel.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.45f, 0.17f),
                        shoulder = Vec2(0.45f, 0.28f),
                        elbow = Vec2(0.47f, 0.39f),
                        wrist = Vec2(0.54f, 0.38f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.46f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.45f, 0.17f),
                        shoulder = Vec2(0.45f, 0.28f),
                        elbow = Vec2(0.60f, 0.35f),
                        wrist = Vec2(0.75f, 0.36f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.46f, 0.72f),
                        ankle = Vec2(0.46f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.56f, 0.38f), Vec2(0.74f, 0.36f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.44f, wristY = 0.50f, elbowHalf = 0.14f, wristHalf = 0.04f, headX = 0.38f, shoulderX = 0.40f, hipX = 0.48f, ankleX = 0.56f),
                    endPose = topSupine(elbowY = 0.55f, wristY = 0.70f, elbowHalf = 0.10f, wristHalf = 0.03f, headX = 0.38f, shoulderX = 0.40f, hipX = 0.48f, ankleX = 0.56f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.52f, 0.50f), Vec2(0.70f, 0.50f))),
                    guides = listOf(PostureGuide(Vec2(0.40f, 0.36f), Vec2(0.40f, 0.64f), "Sem torcer ombros")),
                ),
            ),

            // 53. ESTEIRA / CORRIDA
            DualViewExerciseSpec(
                key = "treadmill",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Postura ereta e olhar à frente; evite segurar nos apoios durante a corrida.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.18f),
                        shoulder = Vec2(0.46f, 0.29f),
                        elbow = Vec2(0.39f, 0.40f),
                        wrist = Vec2(0.50f, 0.42f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.58f, 0.67f),
                        ankle = Vec2(0.56f, 0.83f),
                        elbowFar = Vec2(0.52f, 0.38f),
                        wristFar = Vec2(0.61f, 0.34f),
                        kneeFar = Vec2(0.36f, 0.70f),
                        ankleFar = Vec2(0.28f, 0.83f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.18f),
                        shoulder = Vec2(0.46f, 0.29f),
                        elbow = Vec2(0.52f, 0.38f),
                        wrist = Vec2(0.61f, 0.34f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.36f, 0.70f),
                        ankle = Vec2(0.28f, 0.83f),
                        elbowFar = Vec2(0.39f, 0.40f),
                        wristFar = Vec2(0.50f, 0.42f),
                        kneeFar = Vec2(0.58f, 0.67f),
                        ankleFar = Vec2(0.56f, 0.83f),
                    ),
                    equip = EquipProp(EquipKind.TREADMILL),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.39f), elbowR = Vec2(0.66f, 0.39f),
                        wristL = Vec2(0.38f, 0.44f), wristR = Vec2(0.62f, 0.36f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.39f), elbowR = Vec2(0.66f, 0.39f),
                        wristL = Vec2(0.38f, 0.36f), wristR = Vec2(0.62f, 0.44f),
                    ),
                    equip = EquipProp(EquipKind.TREADMILL),
                ),
            ),

            // 54. BICICLETA ERGOMÉTRICA
            DualViewExerciseSpec(
                key = "stationary_bike",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Banco na altura do quadril para extensão quase completa do joelho no pedal inferior.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.21f),
                        shoulder = Vec2(0.44f, 0.32f),
                        elbow = Vec2(0.56f, 0.38f),
                        wrist = Vec2(0.69f, 0.37f),
                        hip = Vec2(0.35f, 0.53f),
                        knee = Vec2(0.54f, 0.59f),
                        ankle = Vec2(0.52f, 0.79f),
                        kneeFar = Vec2(0.45f, 0.67f),
                        ankleFar = Vec2(0.49f, 0.85f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.21f),
                        shoulder = Vec2(0.44f, 0.32f),
                        elbow = Vec2(0.56f, 0.38f),
                        wrist = Vec2(0.69f, 0.37f),
                        hip = Vec2(0.35f, 0.53f),
                        knee = Vec2(0.45f, 0.67f),
                        ankle = Vec2(0.49f, 0.85f),
                        kneeFar = Vec2(0.54f, 0.59f),
                        ankleFar = Vec2(0.52f, 0.79f),
                    ),
                    equip = EquipProp(EquipKind.BIKE),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.22f, shoulderY = 0.34f, hipY = 0.55f, kneeY = 0.64f, ankleY = 0.82f,
                        elbowL = Vec2(0.35f, 0.42f), elbowR = Vec2(0.65f, 0.42f),
                        wristL = Vec2(0.36f, 0.46f), wristR = Vec2(0.64f, 0.46f),
                    ),
                    endPose = frontStanding(
                        headY = 0.22f, shoulderY = 0.34f, hipY = 0.55f, kneeY = 0.68f, ankleY = 0.85f,
                        elbowL = Vec2(0.35f, 0.42f), elbowR = Vec2(0.65f, 0.42f),
                        wristL = Vec2(0.36f, 0.46f), wristR = Vec2(0.64f, 0.46f),
                    ),
                    equip = EquipProp(EquipKind.BIKE),
                ),
            ),

            // 55. ELÍPTICO / ESCADA / CORDA
            DualViewExerciseSpec(
                key = "elliptical",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Pés inteiros nas plataformas e ritmo contínuo sem debruçar no painel.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.18f),
                        shoulder = Vec2(0.46f, 0.29f),
                        elbow = Vec2(0.54f, 0.37f),
                        wrist = Vec2(0.66f, 0.33f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.57f, 0.69f),
                        ankle = Vec2(0.61f, 0.84f),
                        kneeFar = Vec2(0.39f, 0.70f),
                        ankleFar = Vec2(0.34f, 0.85f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.18f),
                        shoulder = Vec2(0.46f, 0.29f),
                        elbow = Vec2(0.49f, 0.39f),
                        wrist = Vec2(0.57f, 0.38f),
                        hip = Vec2(0.45f, 0.53f),
                        knee = Vec2(0.39f, 0.70f),
                        ankle = Vec2(0.34f, 0.85f),
                        kneeFar = Vec2(0.57f, 0.69f),
                        ankleFar = Vec2(0.61f, 0.84f),
                    ),
                    equip = EquipProp(EquipKind.TREADMILL),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.39f), elbowR = Vec2(0.67f, 0.39f),
                        wristL = Vec2(0.34f, 0.31f), wristR = Vec2(0.66f, 0.42f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.33f, 0.39f), elbowR = Vec2(0.67f, 0.39f),
                        wristL = Vec2(0.34f, 0.42f), wristR = Vec2(0.66f, 0.31f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 56. REMO ERGÔMETRO
            DualViewExerciseSpec(
                key = "rowing_erg",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Sequência: empurre com as pernas → incline o tronco → puxe até o esterno.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.57f, 0.35f),
                        shoulder = Vec2(0.53f, 0.45f),
                        elbow = Vec2(0.64f, 0.49f),
                        wrist = Vec2(0.75f, 0.50f),
                        hip = Vec2(0.45f, 0.65f),
                        knee = Vec2(0.62f, 0.57f),
                        ankle = Vec2(0.74f, 0.76f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.24f, 0.31f),
                        shoulder = Vec2(0.29f, 0.41f),
                        elbow = Vec2(0.23f, 0.53f),
                        wrist = Vec2(0.41f, 0.52f),
                        hip = Vec2(0.35f, 0.65f),
                        knee = Vec2(0.55f, 0.68f),
                        ankle = Vec2(0.74f, 0.76f),
                    ),
                    equip = EquipProp(EquipKind.ROWER),
                    arrows = listOf(MotionArrow(Vec2(0.72f, 0.46f), Vec2(0.43f, 0.50f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.34f, shoulderY = 0.44f, hipY = 0.65f, kneeY = 0.58f, ankleY = 0.78f,
                        elbowL = Vec2(0.40f, 0.48f), elbowR = Vec2(0.60f, 0.48f),
                        wristL = Vec2(0.44f, 0.49f), wristR = Vec2(0.56f, 0.49f),
                    ),
                    endPose = frontStanding(
                        headY = 0.30f, shoulderY = 0.40f, hipY = 0.65f, kneeY = 0.68f, ankleY = 0.78f,
                        elbowL = Vec2(0.32f, 0.52f), elbowR = Vec2(0.68f, 0.52f),
                        wristL = Vec2(0.42f, 0.51f), wristR = Vec2(0.58f, 0.51f),
                    ),
                    equip = EquipProp(EquipKind.ROWER),
                ),
            ),

            // 57. PULAR CORDA
            DualViewExerciseSpec(
                key = "jump_rope",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelos próximos ao tronco e giro nos punhos; saltos baixos na ponta dos pés.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.19f),
                        shoulder = Vec2(0.47f, 0.30f),
                        elbow = Vec2(0.45f, 0.44f),
                        wrist = Vec2(0.56f, 0.49f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.49f, 0.73f),
                        ankle = Vec2(0.48f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.14f),
                        shoulder = Vec2(0.47f, 0.25f),
                        elbow = Vec2(0.45f, 0.39f),
                        wrist = Vec2(0.56f, 0.44f),
                        hip = Vec2(0.47f, 0.50f),
                        knee = Vec2(0.49f, 0.68f),
                        ankle = Vec2(0.48f, 0.83f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.38f, 0.85f), Vec2(0.38f, 0.74f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.24f, 0.48f), wristR = Vec2(0.76f, 0.48f),
                    ),
                    endPose = frontStanding(
                        headY = 0.12f, shoulderY = 0.23f, hipY = 0.49f, kneeY = 0.67f, ankleY = 0.83f,
                        elbowL = Vec2(0.34f, 0.37f), elbowR = Vec2(0.66f, 0.37f),
                        wristL = Vec2(0.24f, 0.43f), wristR = Vec2(0.76f, 0.43f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 58. MOBILIDADE GATO-VACA
            DualViewExerciseSpec(
                key = "cat_cow",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Inspire abrindo o peito e arqueando a coluna; expire empurrando o chão e arredondando.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.48f),
                        shoulder = Vec2(0.33f, 0.56f),
                        elbow = Vec2(0.32f, 0.72f),
                        wrist = Vec2(0.32f, 0.88f),
                        hip = Vec2(0.65f, 0.56f),
                        knee = Vec2(0.65f, 0.88f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.58f),
                        shoulder = Vec2(0.33f, 0.48f),
                        elbow = Vec2(0.32f, 0.68f),
                        wrist = Vec2(0.32f, 0.88f),
                        hip = Vec2(0.65f, 0.52f),
                        knee = Vec2(0.65f, 0.88f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.49f, 0.60f), Vec2(0.49f, 0.43f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.48f, shoulderY = 0.56f, hipY = 0.64f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.36f, 0.72f), elbowR = Vec2(0.64f, 0.72f),
                        wristL = Vec2(0.36f, 0.88f), wristR = Vec2(0.64f, 0.88f),
                    ),
                    endPose = frontStanding(
                        headY = 0.56f, shoulderY = 0.50f, hipY = 0.62f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.36f, 0.69f), elbowR = Vec2(0.64f, 0.69f),
                        wristL = Vec2(0.36f, 0.88f), wristR = Vec2(0.64f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 59. ROTAÇÃO TORÁCICA
            DualViewExerciseSpec(
                key = "thoracic_rotation",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Mantenha o quadril estável enquanto abre o peito e o cotovelo em direção ao teto.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.24f, 0.52f),
                        shoulder = Vec2(0.34f, 0.56f),
                        elbow = Vec2(0.33f, 0.72f),
                        wrist = Vec2(0.33f, 0.88f),
                        hip = Vec2(0.65f, 0.56f),
                        knee = Vec2(0.65f, 0.88f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.24f, 0.52f),
                        shoulder = Vec2(0.34f, 0.56f),
                        elbow = Vec2(0.36f, 0.34f),
                        wrist = Vec2(0.30f, 0.45f),
                        elbowFar = Vec2(0.33f, 0.72f),
                        wristFar = Vec2(0.33f, 0.88f),
                        hip = Vec2(0.65f, 0.56f),
                        knee = Vec2(0.65f, 0.88f),
                        ankle = Vec2(0.81f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.38f, 0.60f), Vec2(0.37f, 0.35f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.36f, wristY = 0.30f, elbowHalf = 0.16f, wristHalf = 0.10f),
                    endPose = topSupine(elbowY = 0.36f, wristY = 0.32f, elbowHalf = 0.25f, wristHalf = 0.18f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.36f, 0.66f), Vec2(0.36f, 0.82f))),
                ),
            ),

            // 60. PASSAGEM DE OMBRO COM BASTÃO
            DualViewExerciseSpec(
                key = "shoulder_dislocate",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Pegada bem aberta; gire os braços estendidos por cima da cabeça sem dobrar cotovelos.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.47f, 0.19f),
                        shoulder = Vec2(0.47f, 0.30f),
                        elbow = Vec2(0.55f, 0.42f),
                        wrist = Vec2(0.63f, 0.52f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.47f, 0.73f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.47f, 0.19f),
                        shoulder = Vec2(0.47f, 0.30f),
                        elbow = Vec2(0.39f, 0.42f),
                        wrist = Vec2(0.31f, 0.52f),
                        hip = Vec2(0.47f, 0.55f),
                        knee = Vec2(0.47f, 0.73f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                    arrows = listOf(MotionArrow(Vec2(0.62f, 0.48f), Vec2(0.34f, 0.48f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.19f, shoulderY = 0.30f,
                        elbowL = Vec2(0.28f, 0.41f), elbowR = Vec2(0.72f, 0.41f),
                        wristL = Vec2(0.21f, 0.51f), wristR = Vec2(0.79f, 0.51f),
                    ),
                    endPose = frontStanding(
                        headY = 0.19f, shoulderY = 0.30f,
                        elbowL = Vec2(0.28f, 0.17f), elbowR = Vec2(0.72f, 0.17f),
                        wristL = Vec2(0.21f, 0.08f), wristR = Vec2(0.79f, 0.08f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR, hasBarbell = true, barbellTracksWrists = true),
                ),
            ),

            // 61. ALONGAMENTO PEITORAL NA PAREDE
            DualViewExerciseSpec(
                key = "chest_wall_stretch",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Antebraço na parede na altura do ombro; gire o tronco suavemente para o lado oposto.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.28f),
                        elbow = Vec2(0.66f, 0.28f),
                        wrist = Vec2(0.80f, 0.20f),
                        hip = Vec2(0.48f, 0.53f),
                        knee = Vec2(0.53f, 0.72f),
                        ankle = Vec2(0.55f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.52f, 0.18f),
                        shoulder = Vec2(0.52f, 0.29f),
                        elbow = Vec2(0.68f, 0.28f),
                        wrist = Vec2(0.80f, 0.20f),
                        hip = Vec2(0.50f, 0.53f),
                        knee = Vec2(0.55f, 0.72f),
                        ankle = Vec2(0.57f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.WALL_RIGHT),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.40f, wristY = 0.42f, elbowHalf = 0.24f, wristHalf = 0.34f, headX = 0.40f, shoulderX = 0.42f, hipX = 0.48f, ankleX = 0.54f),
                    endPose = topSupine(elbowY = 0.36f, wristY = 0.38f, elbowHalf = 0.24f, wristHalf = 0.34f, headX = 0.44f, shoulderX = 0.46f, hipX = 0.52f, ankleX = 0.58f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.42f, 0.50f), Vec2(0.52f, 0.62f))),
                ),
            ),

            // 62. ALONGAMENTO DORSAL NO BANCO
            DualViewExerciseSpec(
                key = "lat_bench_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelos apoiados no banco; afunde o peito em direção ao chão sem arquear a lombar.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.45f, 0.44f),
                        shoulder = Vec2(0.41f, 0.50f),
                        elbow = Vec2(0.58f, 0.49f),
                        wrist = Vec2(0.63f, 0.39f),
                        hip = Vec2(0.24f, 0.63f),
                        knee = Vec2(0.25f, 0.88f),
                        ankle = Vec2(0.11f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.46f, 0.57f),
                        shoulder = Vec2(0.43f, 0.59f),
                        elbow = Vec2(0.58f, 0.49f),
                        wrist = Vec2(0.63f, 0.39f),
                        hip = Vec2(0.24f, 0.65f),
                        knee = Vec2(0.25f, 0.88f),
                        ankle = Vec2(0.11f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                    arrows = listOf(MotionArrow(Vec2(0.41f, 0.50f), Vec2(0.43f, 0.62f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.48f, shoulderY = 0.53f, hipY = 0.64f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.36f, 0.48f), elbowR = Vec2(0.64f, 0.48f),
                        wristL = Vec2(0.39f, 0.38f), wristR = Vec2(0.61f, 0.38f),
                    ),
                    endPose = frontStanding(
                        headY = 0.58f, shoulderY = 0.60f, hipY = 0.65f, kneeY = 0.87f, ankleY = 0.88f,
                        elbowL = Vec2(0.36f, 0.48f), elbowR = Vec2(0.64f, 0.48f),
                        wristL = Vec2(0.39f, 0.38f), wristR = Vec2(0.61f, 0.38f),
                    ),
                    equip = EquipProp(EquipKind.BENCH_FLAT),
                ),
            ),

            // 63. MOBILIDADE QUADRIL 90/90
            DualViewExerciseSpec(
                key = "hip_90_90",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Mantenha tronco ereto e alterne os dois joelhos a 90° em rotação controlada.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.41f, 0.36f),
                        shoulder = Vec2(0.42f, 0.47f),
                        elbow = Vec2(0.45f, 0.59f),
                        wrist = Vec2(0.51f, 0.68f),
                        hip = Vec2(0.42f, 0.74f),
                        knee = Vec2(0.62f, 0.80f),
                        ankle = Vec2(0.57f, 0.88f),
                        kneeFar = Vec2(0.26f, 0.82f),
                        ankleFar = Vec2(0.18f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.51f, 0.44f),
                        shoulder = Vec2(0.50f, 0.52f),
                        elbow = Vec2(0.56f, 0.63f),
                        wrist = Vec2(0.62f, 0.72f),
                        hip = Vec2(0.42f, 0.74f),
                        knee = Vec2(0.62f, 0.80f),
                        ankle = Vec2(0.57f, 0.88f),
                        kneeFar = Vec2(0.26f, 0.82f),
                        ankleFar = Vec2(0.18f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = StickPose(
                        head = Vec2(0.50f, 0.44f),
                        neck = Vec2(0.50f, 0.48f),
                        shoulderL = Vec2(0.39f, 0.48f),
                        shoulderR = Vec2(0.61f, 0.48f),
                        elbowL = Vec2(0.34f, 0.56f),
                        elbowR = Vec2(0.66f, 0.56f),
                        wristL = Vec2(0.34f, 0.63f),
                        wristR = Vec2(0.66f, 0.63f),
                        hipL = Vec2(0.42f, 0.52f),
                        hipR = Vec2(0.58f, 0.52f),
                        kneeL = Vec2(0.36f, 0.28f),
                        kneeR = Vec2(0.75f, 0.54f),
                        ankleL = Vec2(0.60f, 0.28f),
                        ankleR = Vec2(0.75f, 0.76f),
                    ),
                    endPose = StickPose(
                        head = Vec2(0.50f, 0.44f),
                        neck = Vec2(0.50f, 0.48f),
                        shoulderL = Vec2(0.39f, 0.48f),
                        shoulderR = Vec2(0.61f, 0.48f),
                        elbowL = Vec2(0.34f, 0.56f),
                        elbowR = Vec2(0.66f, 0.56f),
                        wristL = Vec2(0.34f, 0.63f),
                        wristR = Vec2(0.66f, 0.63f),
                        hipL = Vec2(0.42f, 0.52f),
                        hipR = Vec2(0.58f, 0.52f),
                        kneeL = Vec2(0.25f, 0.54f),
                        kneeR = Vec2(0.64f, 0.28f),
                        ankleL = Vec2(0.25f, 0.76f),
                        ankleR = Vec2(0.40f, 0.28f),
                    ),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.36f, 0.24f), Vec2(0.64f, 0.24f))),
                ),
            ),

            // 64. ALONGAMENTO FLEXORES DO QUADRIL (PSOAS)
            DualViewExerciseSpec(
                key = "hip_flexor_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Encaixe a pelve contraindo o glúteo traseiro antes de avançar suavemente o quadril.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.45f, 0.30f),
                        shoulder = Vec2(0.45f, 0.41f),
                        elbow = Vec2(0.47f, 0.55f),
                        wrist = Vec2(0.49f, 0.64f),
                        hip = Vec2(0.45f, 0.66f),
                        knee = Vec2(0.65f, 0.68f),
                        ankle = Vec2(0.65f, 0.88f),
                        kneeFar = Vec2(0.45f, 0.88f),
                        ankleFar = Vec2(0.25f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.55f, 0.31f),
                        shoulder = Vec2(0.55f, 0.42f),
                        elbow = Vec2(0.56f, 0.55f),
                        wrist = Vec2(0.59f, 0.64f),
                        hip = Vec2(0.55f, 0.67f),
                        knee = Vec2(0.73f, 0.68f),
                        ankle = Vec2(0.68f, 0.88f),
                        kneeFar = Vec2(0.43f, 0.88f),
                        ankleFar = Vec2(0.24f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.46f, 0.63f), Vec2(0.57f, 0.63f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.30f, shoulderY = 0.41f, hipY = 0.66f, kneeY = 0.72f, ankleY = 0.88f,
                        elbowL = Vec2(0.35f, 0.54f), elbowR = Vec2(0.65f, 0.54f),
                        wristL = Vec2(0.40f, 0.63f), wristR = Vec2(0.60f, 0.63f),
                    ),
                    endPose = frontStanding(
                        headY = 0.31f, shoulderY = 0.42f, hipY = 0.67f, kneeY = 0.72f, ankleY = 0.88f,
                        elbowL = Vec2(0.35f, 0.54f), elbowR = Vec2(0.65f, 0.54f),
                        wristL = Vec2(0.40f, 0.63f), wristR = Vec2(0.60f, 0.63f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 65. SAPO (ADUTORES)
            DualViewExerciseSpec(
                key = "frog_stretch",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Joelhos abertos alinhados aos tornozelos; empurre o quadril devagar para trás.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.24f, 0.62f),
                        shoulder = Vec2(0.33f, 0.68f),
                        elbow = Vec2(0.32f, 0.87f),
                        wrist = Vec2(0.24f, 0.87f),
                        hip = Vec2(0.62f, 0.66f),
                        knee = Vec2(0.62f, 0.87f),
                        ankle = Vec2(0.76f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.29f, 0.64f),
                        shoulder = Vec2(0.37f, 0.69f),
                        elbow = Vec2(0.32f, 0.87f),
                        wrist = Vec2(0.24f, 0.87f),
                        hip = Vec2(0.70f, 0.70f),
                        knee = Vec2(0.64f, 0.87f),
                        ankle = Vec2(0.78f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.60f, 0.62f), Vec2(0.71f, 0.66f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.32f, wristY = 0.24f, elbowHalf = 0.14f, wristHalf = 0.10f)
                        .copy(kneeL = Vec2(0.66f, 0.26f), kneeR = Vec2(0.66f, 0.74f), ankleL = Vec2(0.84f, 0.26f), ankleR = Vec2(0.84f, 0.74f)),
                    endPose = topSupine(elbowY = 0.34f, wristY = 0.26f, elbowHalf = 0.14f, wristHalf = 0.10f, hipX = 0.70f)
                        .copy(kneeL = Vec2(0.66f, 0.20f), kneeR = Vec2(0.66f, 0.80f), ankleL = Vec2(0.84f, 0.20f), ankleR = Vec2(0.84f, 0.80f)),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(
                        MotionArrow(Vec2(0.66f, 0.29f), Vec2(0.66f, 0.18f)),
                        MotionArrow(Vec2(0.66f, 0.71f), Vec2(0.66f, 0.82f)),
                    ),
                ),
            ),

            // 66. CÓCORAS PROFUNDAS
            DualViewExerciseSpec(
                key = "deep_squat_hold",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Calcanhares apoiados, peito aberto e cotovelos pressionando suavemente os joelhos para fora.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.56f, 0.39f),
                        shoulder = Vec2(0.51f, 0.47f),
                        elbow = Vec2(0.58f, 0.63f),
                        wrist = Vec2(0.64f, 0.56f),
                        hip = Vec2(0.35f, 0.73f),
                        knee = Vec2(0.57f, 0.69f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.53f, 0.36f),
                        shoulder = Vec2(0.49f, 0.45f),
                        elbow = Vec2(0.57f, 0.63f),
                        wrist = Vec2(0.63f, 0.54f),
                        hip = Vec2(0.34f, 0.74f),
                        knee = Vec2(0.57f, 0.69f),
                        ankle = Vec2(0.47f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.36f, shoulderY = 0.46f, hipY = 0.74f, kneeY = 0.69f, ankleY = 0.89f,
                        kneeHalf = 0.17f, ankleHalf = 0.13f,
                        elbowL = Vec2(0.37f, 0.64f), elbowR = Vec2(0.63f, 0.64f),
                        wristL = Vec2(0.46f, 0.54f), wristR = Vec2(0.54f, 0.54f),
                    ),
                    endPose = frontStanding(
                        headY = 0.35f, shoulderY = 0.45f, hipY = 0.75f, kneeY = 0.69f, ankleY = 0.89f,
                        kneeHalf = 0.21f, ankleHalf = 0.13f,
                        elbowL = Vec2(0.34f, 0.65f), elbowR = Vec2(0.66f, 0.65f),
                        wristL = Vec2(0.46f, 0.54f), wristR = Vec2(0.54f, 0.54f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(
                        MotionArrow(Vec2(0.35f, 0.69f), Vec2(0.28f, 0.69f)),
                        MotionArrow(Vec2(0.65f, 0.69f), Vec2(0.72f, 0.69f)),
                    ),
                ),
            ),

            // 67. WORLD'S GREATEST STRETCH
            DualViewExerciseSpec(
                key = "worlds_greatest",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Avanço longo com perna de trás estendida; abra o braço girando o tronco para o teto.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.64f, 0.61f),
                        shoulder = Vec2(0.57f, 0.66f),
                        elbow = Vec2(0.60f, 0.78f),
                        wrist = Vec2(0.60f, 0.88f),
                        elbowFar = Vec2(0.54f, 0.77f),
                        wristFar = Vec2(0.54f, 0.88f),
                        hip = Vec2(0.41f, 0.72f),
                        knee = Vec2(0.68f, 0.69f),
                        ankle = Vec2(0.69f, 0.88f),
                        kneeFar = Vec2(0.29f, 0.80f),
                        ankleFar = Vec2(0.17f, 0.88f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.64f, 0.56f),
                        shoulder = Vec2(0.57f, 0.61f),
                        elbow = Vec2(0.57f, 0.42f),
                        wrist = Vec2(0.57f, 0.25f),
                        elbowFar = Vec2(0.54f, 0.75f),
                        wristFar = Vec2(0.54f, 0.88f),
                        hip = Vec2(0.41f, 0.72f),
                        knee = Vec2(0.68f, 0.69f),
                        ankle = Vec2(0.69f, 0.88f),
                        kneeFar = Vec2(0.29f, 0.80f),
                        ankleFar = Vec2(0.17f, 0.88f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.61f, 0.76f), Vec2(0.60f, 0.28f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.58f, shoulderY = 0.64f, hipY = 0.72f, kneeY = 0.76f, ankleY = 0.88f,
                        elbowL = Vec2(0.37f, 0.76f), elbowR = Vec2(0.63f, 0.76f),
                        wristL = Vec2(0.37f, 0.88f), wristR = Vec2(0.63f, 0.88f),
                    ),
                    endPose = frontStanding(
                        headY = 0.55f, shoulderY = 0.61f, hipY = 0.72f, kneeY = 0.76f, ankleY = 0.88f,
                        elbowL = Vec2(0.37f, 0.75f), elbowR = Vec2(0.64f, 0.44f),
                        wristL = Vec2(0.37f, 0.88f), wristR = Vec2(0.67f, 0.26f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 68. ALONGAMENTO POSTERIOR DE COXA
            DualViewExerciseSpec(
                key = "hamstring_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Incline o tronco a partir do quadril com peito aberto e coluna reta.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.32f, 0.31f),
                        shoulder = Vec2(0.32f, 0.42f),
                        elbow = Vec2(0.39f, 0.55f),
                        wrist = Vec2(0.49f, 0.66f),
                        hip = Vec2(0.33f, 0.76f),
                        knee = Vec2(0.55f, 0.80f),
                        ankle = Vec2(0.77f, 0.84f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.53f, 0.44f),
                        shoulder = Vec2(0.47f, 0.52f),
                        elbow = Vec2(0.60f, 0.62f),
                        wrist = Vec2(0.73f, 0.74f),
                        hip = Vec2(0.33f, 0.76f),
                        knee = Vec2(0.55f, 0.80f),
                        ankle = Vec2(0.77f, 0.84f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.38f, 0.43f), Vec2(0.51f, 0.52f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        headY = 0.34f, shoulderY = 0.44f, hipY = 0.75f, kneeY = 0.80f, ankleY = 0.86f,
                        elbowL = Vec2(0.35f, 0.56f), elbowR = Vec2(0.65f, 0.56f),
                        wristL = Vec2(0.38f, 0.68f), wristR = Vec2(0.62f, 0.68f),
                    ),
                    endPose = frontStanding(
                        headY = 0.52f, shoulderY = 0.58f, hipY = 0.75f, kneeY = 0.80f, ankleY = 0.86f,
                        elbowL = Vec2(0.38f, 0.68f), elbowR = Vec2(0.62f, 0.68f),
                        wristL = Vec2(0.41f, 0.81f), wristR = Vec2(0.59f, 0.81f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 69. POMBO (GLÚTEO)
            DualViewExerciseSpec(
                key = "pigeon_stretch",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Quadril alinhado paralelo ao solo enquanto o tronco desce suavemente à frente.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.58f, 0.35f),
                        shoulder = Vec2(0.56f, 0.45f),
                        elbow = Vec2(0.62f, 0.62f),
                        wrist = Vec2(0.65f, 0.86f),
                        hip = Vec2(0.48f, 0.72f),
                        knee = Vec2(0.65f, 0.84f),
                        ankle = Vec2(0.52f, 0.87f),
                        kneeFar = Vec2(0.30f, 0.82f),
                        ankleFar = Vec2(0.14f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.73f, 0.64f),
                        shoulder = Vec2(0.67f, 0.69f),
                        elbow = Vec2(0.76f, 0.86f),
                        wrist = Vec2(0.84f, 0.87f),
                        hip = Vec2(0.48f, 0.74f),
                        knee = Vec2(0.65f, 0.84f),
                        ankle = Vec2(0.52f, 0.87f),
                        kneeFar = Vec2(0.30f, 0.82f),
                        ankleFar = Vec2(0.14f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.59f, 0.46f), Vec2(0.70f, 0.65f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = StickPose(
                        head = Vec2(0.46f, 0.50f),
                        neck = Vec2(0.49f, 0.50f),
                        shoulderL = Vec2(0.49f, 0.39f),
                        shoulderR = Vec2(0.49f, 0.61f),
                        elbowL = Vec2(0.42f, 0.37f),
                        elbowR = Vec2(0.42f, 0.63f),
                        wristL = Vec2(0.34f, 0.40f),
                        wristR = Vec2(0.34f, 0.60f),
                        hipL = Vec2(0.56f, 0.42f),
                        hipR = Vec2(0.56f, 0.58f),
                        kneeL = Vec2(0.36f, 0.34f),
                        kneeR = Vec2(0.72f, 0.57f),
                        ankleL = Vec2(0.43f, 0.56f),
                        ankleR = Vec2(0.88f, 0.56f),
                    ),
                    endPose = StickPose(
                        head = Vec2(0.24f, 0.50f),
                        neck = Vec2(0.32f, 0.50f),
                        shoulderL = Vec2(0.34f, 0.39f),
                        shoulderR = Vec2(0.34f, 0.61f),
                        elbowL = Vec2(0.24f, 0.38f),
                        elbowR = Vec2(0.24f, 0.62f),
                        wristL = Vec2(0.16f, 0.42f),
                        wristR = Vec2(0.16f, 0.58f),
                        hipL = Vec2(0.54f, 0.42f),
                        hipR = Vec2(0.54f, 0.58f),
                        kneeL = Vec2(0.36f, 0.34f),
                        kneeR = Vec2(0.72f, 0.57f),
                        ankleL = Vec2(0.43f, 0.56f),
                        ankleR = Vec2(0.88f, 0.56f),
                    ),
                    equip = EquipProp(EquipKind.NONE),
                ),
            ),

            // 70. ALONGAMENTO DE QUADRÍCEPS
            DualViewExerciseSpec(
                key = "quad_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Joelhos alinhados lado a lado; contraia levemente o glúteo para evitar arquear a lombar.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.28f),
                        elbow = Vec2(0.46f, 0.42f),
                        wrist = Vec2(0.38f, 0.55f),
                        hip = Vec2(0.48f, 0.53f),
                        knee = Vec2(0.48f, 0.72f),
                        ankle = Vec2(0.48f, 0.89f),
                        kneeFar = Vec2(0.47f, 0.72f),
                        ankleFar = Vec2(0.35f, 0.56f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.48f, 0.17f),
                        shoulder = Vec2(0.48f, 0.28f),
                        elbow = Vec2(0.45f, 0.42f),
                        wrist = Vec2(0.38f, 0.53f),
                        hip = Vec2(0.49f, 0.53f),
                        knee = Vec2(0.48f, 0.72f),
                        ankle = Vec2(0.48f, 0.89f),
                        kneeFar = Vec2(0.45f, 0.72f),
                        ankleFar = Vec2(0.38f, 0.53f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    guides = listOf(PostureGuide(Vec2(0.48f, 0.53f), Vec2(0.47f, 0.72f), "Joelhos juntos")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.38f, 0.54f), wristR = Vec2(0.68f, 0.54f),
                    ).copy(ankleL = Vec2(0.41f, 0.56f)),
                    endPose = frontStanding(
                        elbowL = Vec2(0.34f, 0.42f), elbowR = Vec2(0.66f, 0.42f),
                        wristL = Vec2(0.40f, 0.53f), wristR = Vec2(0.68f, 0.54f),
                    ).copy(ankleL = Vec2(0.41f, 0.53f)),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 71. MOBILIDADE TORNOZELO NA PAREDE
            DualViewExerciseSpec(
                key = "ankle_wall_mob",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Avance o joelho em direção à parede sem levantar o calcanhar do chão.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.51f, 0.22f),
                        shoulder = Vec2(0.51f, 0.33f),
                        elbow = Vec2(0.64f, 0.36f),
                        wrist = Vec2(0.79f, 0.34f),
                        hip = Vec2(0.49f, 0.56f),
                        knee = Vec2(0.59f, 0.72f),
                        ankle = Vec2(0.59f, 0.89f),
                        kneeFar = Vec2(0.37f, 0.73f),
                        ankleFar = Vec2(0.31f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.56f, 0.25f),
                        shoulder = Vec2(0.56f, 0.36f),
                        elbow = Vec2(0.67f, 0.36f),
                        wrist = Vec2(0.79f, 0.34f),
                        hip = Vec2(0.56f, 0.59f),
                        knee = Vec2(0.73f, 0.72f),
                        ankle = Vec2(0.59f, 0.89f),
                        kneeFar = Vec2(0.41f, 0.74f),
                        ankleFar = Vec2(0.31f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.WALL_RIGHT),
                    arrows = listOf(MotionArrow(Vec2(0.61f, 0.72f), Vec2(0.74f, 0.72f))),
                    guides = listOf(PostureGuide(Vec2(0.55f, 0.89f), Vec2(0.64f, 0.89f), "Calcanhar fixo")),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.35f, 0.38f), elbowR = Vec2(0.65f, 0.38f),
                        wristL = Vec2(0.39f, 0.34f), wristR = Vec2(0.61f, 0.34f),
                    ),
                    endPose = frontStanding(
                        headY = 0.21f, shoulderY = 0.32f, hipY = 0.58f, kneeY = 0.73f, ankleY = 0.89f,
                        elbowL = Vec2(0.35f, 0.37f), elbowR = Vec2(0.65f, 0.37f),
                        wristL = Vec2(0.39f, 0.34f), wristR = Vec2(0.61f, 0.34f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    guides = listOf(PostureGuide(Vec2(0.41f, 0.73f), Vec2(0.41f, 0.89f), "Joelho alinhado")),
                ),
            ),

            // 72. ALONGAMENTO PANTURRILHA PAREDE
            DualViewExerciseSpec(
                key = "calf_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Perna de trás estendida e calcanhar colado no solo; avance levemente o quadril.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.54f, 0.20f),
                        shoulder = Vec2(0.56f, 0.30f),
                        elbow = Vec2(0.67f, 0.32f),
                        wrist = Vec2(0.79f, 0.31f),
                        hip = Vec2(0.47f, 0.54f),
                        knee = Vec2(0.62f, 0.71f),
                        ankle = Vec2(0.63f, 0.89f),
                        kneeFar = Vec2(0.37f, 0.72f),
                        ankleFar = Vec2(0.26f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.60f, 0.23f),
                        shoulder = Vec2(0.62f, 0.32f),
                        elbow = Vec2(0.71f, 0.32f),
                        wrist = Vec2(0.79f, 0.31f),
                        hip = Vec2(0.52f, 0.56f),
                        knee = Vec2(0.66f, 0.72f),
                        ankle = Vec2(0.63f, 0.89f),
                        kneeFar = Vec2(0.39f, 0.72f),
                        ankleFar = Vec2(0.26f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.WALL_RIGHT),
                    arrows = listOf(MotionArrow(Vec2(0.47f, 0.52f), Vec2(0.56f, 0.54f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.35f, 0.36f), elbowR = Vec2(0.65f, 0.36f),
                        wristL = Vec2(0.39f, 0.32f), wristR = Vec2(0.61f, 0.32f),
                    ),
                    endPose = frontStanding(
                        headY = 0.21f, shoulderY = 0.32f,
                        elbowL = Vec2(0.35f, 0.36f), elbowR = Vec2(0.65f, 0.36f),
                        wristL = Vec2(0.39f, 0.32f), wristR = Vec2(0.61f, 0.32f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),

            // 73. POSTURA DA CRIANÇA
            DualViewExerciseSpec(
                key = "child_pose",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Quadril repousa sobre os calcanhares; braços estendidos à frente descomprimindo a lombar.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.49f, 0.79f),
                        shoulder = Vec2(0.43f, 0.77f),
                        elbow = Vec2(0.61f, 0.82f),
                        wrist = Vec2(0.79f, 0.87f),
                        hip = Vec2(0.23f, 0.73f),
                        knee = Vec2(0.36f, 0.87f),
                        ankle = Vec2(0.16f, 0.87f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.51f, 0.81f),
                        shoulder = Vec2(0.45f, 0.79f),
                        elbow = Vec2(0.64f, 0.84f),
                        wrist = Vec2(0.83f, 0.87f),
                        hip = Vec2(0.21f, 0.74f),
                        knee = Vec2(0.36f, 0.87f),
                        ankle = Vec2(0.16f, 0.87f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.24f, wristY = 0.14f, elbowHalf = 0.14f, wristHalf = 0.12f, headX = 0.36f, shoulderX = 0.42f, hipX = 0.66f, ankleX = 0.74f),
                    endPose = topSupine(elbowY = 0.20f, wristY = 0.10f, elbowHalf = 0.14f, wristHalf = 0.12f, headX = 0.36f, shoulderX = 0.42f, hipX = 0.68f, ankleX = 0.74f),
                    equip = EquipProp(EquipKind.NONE),
                    arrows = listOf(MotionArrow(Vec2(0.20f, 0.36f), Vec2(0.10f, 0.36f))),
                ),
            ),

            // 74. SLEEPER STRETCH
            DualViewExerciseSpec(
                key = "sleeper_stretch",
                viewPairType = ViewPairType.LATERAL_TOP,
                primaryCue = "Deitado de lado sobre a escápula estabilizada; pressione o punho suavemente para baixo.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.22f, 0.75f),
                        shoulder = Vec2(0.34f, 0.78f),
                        elbow = Vec2(0.34f, 0.63f),
                        wrist = Vec2(0.45f, 0.56f),
                        hip = Vec2(0.62f, 0.79f),
                        knee = Vec2(0.75f, 0.70f),
                        ankle = Vec2(0.86f, 0.85f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.22f, 0.75f),
                        shoulder = Vec2(0.34f, 0.78f),
                        elbow = Vec2(0.34f, 0.63f),
                        wrist = Vec2(0.48f, 0.74f),
                        hip = Vec2(0.62f, 0.79f),
                        knee = Vec2(0.75f, 0.70f),
                        ankle = Vec2(0.86f, 0.85f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.48f, 0.57f), Vec2(0.50f, 0.74f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Superior",
                    startPose = topSupine(elbowY = 0.36f, wristY = 0.44f, elbowHalf = 0.22f, wristHalf = 0.20f),
                    endPose = topSupine(elbowY = 0.36f, wristY = 0.52f, elbowHalf = 0.22f, wristHalf = 0.14f),
                    equip = EquipProp(EquipKind.NONE),
                ),
            ),

            // 75. ALONGAMENTO DE ANTEBRAÇO
            DualViewExerciseSpec(
                key = "forearm_stretch",
                viewPairType = ViewPairType.LATERAL_FRONT,
                primaryCue = "Cotovelo totalmente estendido à frente; puxe os dedos devagar em sua direção.",
                viewA = ViewFrameSpec(
                    viewLabel = "Lateral",
                    startPose = sidePose(
                        head = Vec2(0.44f, 0.17f),
                        shoulder = Vec2(0.44f, 0.28f),
                        elbow = Vec2(0.59f, 0.30f),
                        wrist = Vec2(0.74f, 0.31f),
                        elbowFar = Vec2(0.55f, 0.36f),
                        wristFar = Vec2(0.72f, 0.33f),
                        hip = Vec2(0.44f, 0.53f),
                        knee = Vec2(0.44f, 0.72f),
                        ankle = Vec2(0.44f, 0.89f),
                    ),
                    endPose = sidePose(
                        head = Vec2(0.44f, 0.17f),
                        shoulder = Vec2(0.44f, 0.28f),
                        elbow = Vec2(0.59f, 0.30f),
                        wrist = Vec2(0.74f, 0.29f),
                        elbowFar = Vec2(0.56f, 0.35f),
                        wristFar = Vec2(0.74f, 0.31f),
                        hip = Vec2(0.44f, 0.53f),
                        knee = Vec2(0.44f, 0.72f),
                        ankle = Vec2(0.44f, 0.89f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                    arrows = listOf(MotionArrow(Vec2(0.77f, 0.35f), Vec2(0.70f, 0.26f))),
                ),
                viewB = ViewFrameSpec(
                    viewLabel = "Frontal",
                    startPose = frontStanding(
                        elbowL = Vec2(0.39f, 0.32f), elbowR = Vec2(0.57f, 0.34f),
                        wristL = Vec2(0.47f, 0.31f), wristR = Vec2(0.49f, 0.32f),
                    ),
                    endPose = frontStanding(
                        elbowL = Vec2(0.39f, 0.32f), elbowR = Vec2(0.57f, 0.34f),
                        wristL = Vec2(0.47f, 0.30f), wristR = Vec2(0.49f, 0.31f),
                    ),
                    equip = EquipProp(EquipKind.FLOOR),
                ),
            ),
        ).associateBy { it.key }
    }

    private val aliasMap: Map<String, String> = mapOf(
        "hammer_curl" to "biceps_curl",
        "stair_climber" to "elliptical",
    )

    fun resolve(key: String): DualViewExerciseSpec {
        val normalized = aliasMap[key] ?: key
        return specsMap[normalized] ?: specsMap.getValue("squat")
    }

    fun hasSpecFor(key: String): Boolean {
        val normalized = aliasMap[key] ?: key
        return normalized in specsMap
    }
}
