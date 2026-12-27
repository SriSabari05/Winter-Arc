package com.winterarc.inksignal;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

public class ArcProtocolWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_TOGGLE_HABIT = "com.winterarc.inksignal.ACTION_TOGGLE_HABIT";
    public static final String ACTION_ADD_WATER = "com.winterarc.inksignal.ACTION_ADD_WATER";
    public static final String EXTRA_HABIT_ID = "habit_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_TOGGLE_HABIT.equals(act)) {
            String hid = intent.getStringExtra(EXTRA_HABIT_ID);
            WidgetStore.toggleHabit(context, hid);
        } else if (ACTION_ADD_WATER.equals(act)) {
            WidgetStore.addWater(context, 1);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    private static PendingIntent toggleIntent(Context ctx, String habitId, int reqCode) {
        Intent i = new Intent(ctx, ArcProtocolWidgetProvider.class);
        i.setAction(ACTION_TOGGLE_HABIT);
        i.putExtra(EXTRA_HABIT_ID, habitId);
        return PendingIntent.getBroadcast(ctx, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent waterIntent(Context ctx) {
        Intent i = new Intent(ctx, ArcProtocolWidgetProvider.class);
        i.setAction(ACTION_ADD_WATER);
        return PendingIntent.getBroadcast(ctx, 309, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void updateWidgets(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject s = WidgetStore.loadState(ctx);
        String brand = s.optString("brandTitle", "ARC");
        int water = s.optInt("water", 0);
        JSONArray habits = s.optJSONArray("habits");

        int[] rowIds = {R.id.w_h1, R.id.w_h2, R.id.w_h3, R.id.w_h4};
        int[] chkIds = {R.id.w_h1_chk, R.id.w_h2_chk, R.id.w_h3_chk, R.id.w_h4_chk};
        int[] nmIds = {R.id.w_h1_nm, R.id.w_h2_nm, R.id.w_h3_nm, R.id.w_h4_nm};

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_daily_protocol);
            rv.setTextViewText(R.id.w_prot_title, brand + " · TAP TO CHECK");
            rv.setTextViewText(R.id.w_prot_water, "+ Water (" + water + "/8)");
            rv.setOnClickPendingIntent(R.id.w_prot_water, waterIntent(ctx));
            rv.setOnClickPendingIntent(R.id.w_prot_title, WidgetStore.launchIntent(ctx, "today", 301));

            for (int k = 0; k < 4; k++) {
                if (habits != null && k < habits.length()) {
                    JSONObject h = habits.optJSONObject(k);
                    String hid = h.optString("id", "");
                    String name = h.optString("name", "Habit");
                    boolean done = h.optBoolean("done", false);

                    rv.setViewVisibility(rowIds[k], View.VISIBLE);
                    rv.setTextViewText(nmIds[k], name);
                    rv.setInt(chkIds[k], "setBackgroundResource", done ? R.drawable.widget_check_on : R.drawable.widget_check_off);
                    rv.setTextViewText(chkIds[k], done ? "✓" : "");
                    rv.setOnClickPendingIntent(rowIds[k], toggleIntent(ctx, hid, 310 + k));
                } else {
                    rv.setViewVisibility(rowIds[k], View.INVISIBLE);
                }
            }

            mgr.updateAppWidget(id, rv);
        }
    }
}
