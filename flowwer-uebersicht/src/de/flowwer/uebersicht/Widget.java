package de.flowwer.uebersicht;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** Startbildschirm-Widget mit dem Stand des zuletzt geladenen Exports. */
public class Widget extends AppWidgetProvider {
    private static final int FLAG_IMMUTABLE = 0x04000000; // erst ab API 23 im SDK benannt

    static void save(Context c, String counts, String suppliers) {
        c.getSharedPreferences("widget", 0).edit().putString("counts", counts).putString("suppliers", suppliers).apply();
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        render(c, manager, manager.getAppWidgetIds(new ComponentName(c, Widget.class)));
    }

    /** Alte Zahlen bleiben stehen; darunter erscheint nur der Hinweis. */
    static void error(Context c, String note) {
        SharedPreferences data = c.getSharedPreferences("widget", 0);
        String old = data.getString("suppliers", "");
        int at = old.indexOf("\n⚠");
        save(c, data.getString("counts", "Beleg-Übersicht"), (at < 0 ? old : old.substring(0, at)) + "\n⚠ " + note);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        render(c, manager, ids);
        Sync.schedule(c);
    }

    private static void render(Context c, AppWidgetManager manager, int[] ids) {
        SharedPreferences data = c.getSharedPreferences("widget", 0);
        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget);
        views.setTextViewText(R.id.counts, data.getString("counts", "Beleg-Übersicht"));
        views.setTextViewText(R.id.suppliers, data.getString("suppliers", "Tippen und Zugang eintragen"));
        views.setOnClickPendingIntent(R.id.root,
                PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), FLAG_IMMUTABLE));
        for (int id : ids) manager.updateAppWidget(id, views);
    }
}
