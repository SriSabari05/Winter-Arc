package com.winterarc.inksignal;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Locale;

public class ArcDialWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    public static void updateWidgets(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject s = WidgetStore.loadState(ctx);
        String chal = s.optString("challengeName", "75-DAY ARC");
        int day = s.optInt("day", 1);
        int total = s.optInt("totalDays", 75);
        int pct = s.optInt("pct", 0);
        int streak = s.optInt("streak", 0);
        int done = s.optInt("doneCount", 0);
        int tot = s.optInt("totalCount", 6);

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_arc_dial);
            rv.setTextViewText(R.id.w_dial_title, chal);
            rv.setTextViewText(R.id.w_dial_streak, streak + "D");
            rv.setTextViewText(R.id.w_dial_day, String.format(Locale.US, "%02d", day));
            rv.setTextViewText(R.id.w_dial_of, "OF " + total + " DAYS");
            rv.setTextViewText(R.id.w_dial_pct, pct + "%");
            rv.setProgressBar(R.id.w_dial_prog, 100, Math.max(0, Math.min(100, pct)), false);
            rv.setTextViewText(R.id.w_dial_count, done + "/" + tot + " habits");
            rv.setOnClickPendingIntent(R.id.w_dial_root, WidgetStore.launchIntent(ctx, "today", 101));
            mgr.updateAppWidget(id, rv);
        }
    }
}
