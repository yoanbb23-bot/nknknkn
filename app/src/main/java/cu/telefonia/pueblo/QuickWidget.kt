package cu.telefonia.pueblo

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

class QuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget)
        listOf(R.id.saldo to Shortcut.BALANCE, R.id.transferir to Shortcut.TRANSFER, R.id.nauta to Shortcut.NAUTA)
            .forEachIndexed { index, (id, action) ->
                val intent = Intent(context, MainActivity::class.java).setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
                views.setOnClickPendingIntent(id, PendingIntent.getActivity(context, index + 10, intent, flags))
            }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
