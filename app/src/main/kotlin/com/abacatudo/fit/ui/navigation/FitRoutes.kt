package com.abacatudo.fit.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector

enum class FitBottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    TREINAR(
        route = "tab_treinar",
        label = "Treinar",
        icon = Icons.Outlined.FitnessCenter,
        selectedIcon = Icons.Rounded.FitnessCenter,
    ),
    EXERCICIOS(
        route = "tab_exercicios",
        label = "Exercícios",
        icon = Icons.AutoMirrored.Outlined.ListAlt,
        selectedIcon = Icons.AutoMirrored.Rounded.ListAlt,
    ),
    EVOLUCAO(
        route = "tab_evolucao",
        label = "Evolução",
        icon = Icons.AutoMirrored.Outlined.ShowChart,
        selectedIcon = Icons.AutoMirrored.Rounded.ShowChart,
    ),
    AMIGOS(
        route = "tab_amigos",
        label = "Amigos",
        icon = Icons.Outlined.Groups,
        selectedIcon = Icons.Rounded.Groups,
    ),
    PERFIL(
        route = "tab_perfil",
        label = "Perfil",
        icon = Icons.Outlined.Person,
        selectedIcon = Icons.Rounded.Person,
    ),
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

    const val BACKUP_SETTINGS = "backup_settings"

    const val GROUP_DETAIL = "group_detail/{groupId}"
    fun groupDetail(groupId: String): String = "group_detail/$groupId"
}
