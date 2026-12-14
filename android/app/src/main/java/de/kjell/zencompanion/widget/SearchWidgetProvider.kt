package de.kjell.zencompanion.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import de.kjell.zencompanion.R

/**
 * The search bar for the home screen: tapping it opens a new tab with the
 * address field focused, and the button beside it a new private tab. Static
 * views only, so the widget never wakes the app or touches its data.
 */
class SearchWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    private fun buildViews(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_search).apply {
            setOnClickPendingIntent(R.id.widget_search_bar, pendingIntent(context, LauncherAction.NEW_TAB))
            setOnClickPendingIntent(R.id.widget_private, pendingIntent(context, LauncherAction.NEW_PRIVATE_TAB))
        }

    /** One request code per action, so the two buttons never share a pending intent. */
    private fun pendingIntent(context: Context, action: LauncherAction): PendingIntent =
        PendingIntent.getActivity(
            context,
            action.ordinal,
            action.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
