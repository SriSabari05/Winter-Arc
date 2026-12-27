package com.winterarc.inksignal;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public final class WidgetStore {
    private static final String PREFS = "arc_widget_prefs";
    private static final String KEY_STATE = "state_json";
    private static final String KEY_PENDING = "pending_actions";

    private WidgetStore() {}

    public static void saveState(Context ctx, String json) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_STATE, json).apply();
        updateAllWidgets(ctx);
    }

    public static JSONObject loadState(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_STATE, null);
        if (raw != null) {
            try {
                return new JSONObject(raw);
            } catch (Exception ignored) {}
        }
        return defaultState();
    }

    private static JSONObject defaultState() {
        JSONObject o = new JSONObject();
        try {
            o.put("brandTitle", "ARC");
            o.put("challengeName", "75-DAY ARC");
            o.put("day", 1);
            o.put("totalDays", 75);
            o.put("pct", 0);
            o.put("streak", 0);
            o.put("doneCount", 0);
            o.put("totalCount", 6);
            o.put("water", 0);
            o.put("dailyBudget", 1200);
            o.put("todaySpent", 0);
            o.put("currency", "₹");
            o.put("habits", new JSONArray());
            o.put("todayItems", new JSONArray());
        } catch (Exception ignored) {}
        return o;
    }

    public static synchronized void toggleHabit(Context ctx, String habitId) {
        if (habitId == null || habitId.isEmpty()) return;
        JSONObject state = loadState(ctx);
        try {
            JSONArray habits = state.optJSONArray("habits");
            if (habits != null) {
                int done = 0;
                Boolean newVal = null;
                for (int i = 0; i < habits.length(); i++) {
                    JSONObject h = habits.getJSONObject(i);
                    if (habitId.equals(h.optString("id"))) {
                        newVal = !h.optBoolean("done", false);
                        h.put("done", newVal);
                    }
                    if (h.optBoolean("done", false)) done++;
                }
                int tot = state.optInt("totalCount", habits.length());
                state.put("doneCount", done);
                state.put("pct", tot > 0 ? Math.round((done * 100f) / tot) : 0);
                if (newVal != null) {
                    queueAction(ctx, new JSONObject().put("type", "tog").put("id", habitId).put("val", newVal));
                }
                saveState(ctx, state.toString());
            }
        } catch (Exception ignored) {}
    }

    public static synchronized void addWater(Context ctx, int delta) {
        JSONObject state = loadState(ctx);
        try {
            int cur = state.optInt("water", 0);
            int next = Math.max(0, Math.min(20, cur + delta));
            state.put("water", next);
            queueAction(ctx, new JSONObject().put("type", "water").put("delta", delta));
            saveState(ctx, state.toString());
        } catch (Exception ignored) {}
    }

    private static void queueAction(Context ctx, JSONObject act) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(sp.getString(KEY_PENDING, "[]"));
            arr.put(act);
            sp.edit().putString(KEY_PENDING, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static synchronized String pullPendingActions(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_PENDING, "[]");
        if (!"[]".equals(raw)) {
            sp.edit().putString(KEY_PENDING, "[]").apply();
        }
        return raw;
    }

    public static PendingIntent launchIntent(Context ctx, String route, int reqCode) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (route != null) i.putExtra("arc_route", route);
        return PendingIntent.getActivity(ctx, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void updateAllWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] dialIds = mgr.getAppWidgetIds(new ComponentName(ctx, ArcDialWidgetProvider.class));
        if (dialIds.length > 0) ArcDialWidgetProvider.updateWidgets(ctx, mgr, dialIds);

        int[] billIds = mgr.getAppWidgetIds(new ComponentName(ctx, ArcBillWidgetProvider.class));
        if (billIds.length > 0) ArcBillWidgetProvider.updateWidgets(ctx, mgr, billIds);

        int[] protIds = mgr.getAppWidgetIds(new ComponentName(ctx, ArcProtocolWidgetProvider.class));
        if (protIds.length > 0) ArcProtocolWidgetProvider.updateWidgets(ctx, mgr, protIds);
    }
}
