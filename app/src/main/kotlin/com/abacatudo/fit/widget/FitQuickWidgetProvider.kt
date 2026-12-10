package com.abacatudo.fit.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.abacatudo.fit.MainActivity
import com.abacatudo.fit.R
import com.abacatudo.fit.core.shortcut.FitShortcutManager

class FitQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = FitShortcutManager.readSnapshot(context)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context, snapshot))
        }
    }

    companion object {
        fun updateAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, FitQuickWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                val snapshot = FitShortcutManager.readSnapshot(context)
                ids.forEach { id ->
                    manager.updateAppWidget(id, buildRemoteViews(context, snapshot))
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            snapshot: FitShortcutManager.WidgetSnapshot,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_abacatudo_fit)
            views.setTextViewText(
                R.id.widget_weekly_summary,
                "${snapshot.workoutsThisWeek}/${snapshot.weeklyGoal} dias na semana",
            )

            val primaryLabel = when {
                snapshot.hasActiveSession -> "Retomar treino"
                !snapshot.lastTemplateName.isNullOrBlank() -> snapshot.lastTemplateName
                else -> "Último treino"
            }
            views.setTextViewText(R.id.widget_btn_primary, primaryLabel)

            val headerIntent = Intent(context, MainActivity::class.java)
            val headerPending = PendingIntent.getActivity(
                context,
                1001,
                headerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_header, headerPending)

            val primaryIntent = Intent(context, MainActivity::class.java).apply {
                action = FitShortcutManager.ACTION_START_LAST_TEMPLATE
                snapshot.lastTemplateId?.let { putExtra(FitShortcutManager.EXTRA_TEMPLATE_ID, it) }
            }
            val primaryPending = PendingIntent.getActivity(
                context,
                1002,
                primaryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_btn_primary, primaryPending)

            val freeIntent = Intent(context, MainActivity::class.java).apply {
                action = FitShortcutManager.ACTION_START_FREE_WORKOUT
            }
            val freePending = PendingIntent.getActivity(
                context,
                1003,
                freeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_btn_free, freePending)

            return views
        }
    }
}
