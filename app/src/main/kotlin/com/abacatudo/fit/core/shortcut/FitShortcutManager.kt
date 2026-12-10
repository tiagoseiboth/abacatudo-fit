package com.abacatudo.fit.core.shortcut

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.abacatudo.fit.MainActivity
import com.abacatudo.fit.R
import com.abacatudo.fit.widget.FitQuickWidgetProvider

object FitShortcutManager {

    const val ACTION_START_FREE_WORKOUT = "com.abacatudo.fit.action.START_FREE_WORKOUT"
    const val ACTION_START_LAST_TEMPLATE = "com.abacatudo.fit.action.START_LAST_TEMPLATE"
    const val EXTRA_TEMPLATE_ID = "extra_template_id"

    private const val PREFS_NAME = "abacatudo_fit_widget_cache"
    private const val KEY_WORKOUTS_WEEK = "workouts_week"
    private const val KEY_WEEKLY_GOAL = "weekly_goal"
    private const val KEY_HAS_ACTIVE = "has_active"
    private const val KEY_ACTIVE_TITLE = "active_title"
    private const val KEY_LAST_TEMPLATE_ID = "last_template_id"
    private const val KEY_LAST_TEMPLATE_NAME = "last_template_name"

    data class WidgetSnapshot(
        val workoutsThisWeek: Int = 0,
        val weeklyGoal: Int = 4,
        val hasActiveSession: Boolean = false,
        val activeSessionTitle: String? = null,
        val lastTemplateId: String? = null,
        val lastTemplateName: String? = null,
    )

    fun refreshShortcutsAndWidgets(context: Context, snapshot: WidgetSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_WORKOUTS_WEEK, snapshot.workoutsThisWeek)
            .putInt(KEY_WEEKLY_GOAL, snapshot.weeklyGoal.coerceIn(1, 7))
            .putBoolean(KEY_HAS_ACTIVE, snapshot.hasActiveSession)
            .putString(KEY_ACTIVE_TITLE, snapshot.activeSessionTitle)
            .putString(KEY_LAST_TEMPLATE_ID, snapshot.lastTemplateId)
            .putString(KEY_LAST_TEMPLATE_NAME, snapshot.lastTemplateName)
            .apply()

        val dynamicList = mutableListOf<ShortcutInfoCompat>()
        if (snapshot.hasActiveSession) {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_START_LAST_TEMPLATE
                snapshot.lastTemplateId?.let { putExtra(EXTRA_TEMPLATE_ID, it) }
            }
            dynamicList += ShortcutInfoCompat.Builder(context, "dynamic_resume_workout")
                .setShortLabel("Retomar treino")
                .setLongLabel("Retomar ${snapshot.activeSessionTitle ?: "treino"}")
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_workout))
                .setIntent(intent)
                .build()
        } else if (!snapshot.lastTemplateName.isNullOrBlank() && !snapshot.lastTemplateId.isNullOrBlank()) {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_START_LAST_TEMPLATE
                putExtra(EXTRA_TEMPLATE_ID, snapshot.lastTemplateId)
            }
            val shortName = snapshot.lastTemplateName.take(24)
            dynamicList += ShortcutInfoCompat.Builder(context, "dynamic_last_template")
                .setShortLabel(shortName)
                .setLongLabel("Iniciar ${snapshot.lastTemplateName}")
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_workout))
                .setIntent(intent)
                .build()
        }

        val freeIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_START_FREE_WORKOUT
        }
        dynamicList += ShortcutInfoCompat.Builder(context, "dynamic_free_workout")
            .setShortLabel("Treino livre")
            .setLongLabel("Iniciar treino livre")
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_play))
            .setIntent(freeIntent)
            .build()

        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(context, dynamicList.take(4))
        }
        FitQuickWidgetProvider.updateAll(context)
    }

    fun readSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            workoutsThisWeek = prefs.getInt(KEY_WORKOUTS_WEEK, 0),
            weeklyGoal = prefs.getInt(KEY_WEEKLY_GOAL, 4).coerceIn(1, 7),
            hasActiveSession = prefs.getBoolean(KEY_HAS_ACTIVE, false),
            activeSessionTitle = prefs.getString(KEY_ACTIVE_TITLE, null),
            lastTemplateId = prefs.getString(KEY_LAST_TEMPLATE_ID, null),
            lastTemplateName = prefs.getString(KEY_LAST_TEMPLATE_NAME, null),
        )
    }
}
