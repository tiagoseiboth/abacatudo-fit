package com.abacatudo.fit.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.ui.graphics.vector.ImageVector

enum class FitBottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    TREINAR("tab_treinar", "Treinar", Icons.Outlined.FitnessCenter),
    EXERCICIOS("tab_exercicios", "Exercícios", Icons.Outlined.ListAlt),
    EVOLUCAO("tab_evolucao", "Evolução", Icons.Outlined.ShowChart),
    PERFIL("tab_perfil", "Perfil", Icons.Outlined.Person),
}

object FitRoutes {
    const val TEMPLATE_EDITOR = "template_editor?templateId={templateId}"
    fun templateEditor(templateId: String? = null): String =
        if (templateId == null) "template_editor" else "template_editor?templateId=$templateId"

    const val ACTIVE_WORKOUT = "active_workout/{sessionId}"
    fun activeWorkout(sessionId: String): String = "active_workout/$sessionId"

    const val FINISH_CHECKIN = "finish_checkin/{sessionId}"
    fun finishCheckin(sessionId: String): String = "finish_checkin/$sessionId"

    const val EXERCISE_DETAIL = "exercise_detail/{exerciseId}"
    fun exerciseDetail(exerciseId: String): String = "exercise_detail/$exerciseId"

    const val SESSION_DETAIL = "session_detail/{sessionId}"
    fun sessionDetail(sessionId: String): String = "session_detail/$sessionId"
}
