package app.void_player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.void_player.MainActivity
import app.void_player.R
import app.void_player.playback.PlayerController

class VoidWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_void)
            val song = PlayerController.currentSong.value
            views.setTextViewText(
                R.id.widget_title,
                song?.title ?: context.getString(R.string.app_name)
            )
            views.setTextViewText(R.id.widget_artist, song?.artist ?: "")
            val intent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
