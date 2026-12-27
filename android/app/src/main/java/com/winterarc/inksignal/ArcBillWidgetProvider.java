package com.winterarc.inksignal;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Locale;

public class ArcBillWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    public static void updateWidgets(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject s = WidgetStore.loadState(ctx);
        String cur = s.optString("currency", "₹");
        double spent = s.optDouble("todaySpent", 0);
        double cap = Math.max(1, s.optDouble("dailyBudget", 1200));
        int pct = (int) Math.min(100, Math.round((spent / cap) * 100));
        JSONArray items = s.optJSONArray("todayItems");
        NumberFormat nf = NumberFormat.getIntegerInstance(new Locale("en", "IN"));

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_daily_bill);
            rv.setTextViewText(R.id.w_bill_total, cur + nf.format(Math.round(spent)));
            rv.setProgressBar(R.id.w_bill_prog, 100, pct, false);

            if (items != null && items.length() > 0) {
                JSONObject it1 = items.optJSONObject(0);
                rv.setTextViewText(R.id.w_bill_n1, it1.optString("note", "Spend"));
                rv.setTextViewText(R.id.w_bill_a1, cur + nf.format(it1.optInt("amt", 0)));
                rv.setViewVisibility(R.id.w_bill_r1, View.VISIBLE);

                if (items.length() > 1) {
                    JSONObject it2 = items.optJSONObject(1);
                    rv.setTextViewText(R.id.w_bill_n2, it2.optString("note", "Spend"));
                    rv.setTextViewText(R.id.w_bill_a2, cur + nf.format(it2.optInt("amt", 0)));
                    rv.setViewVisibility(R.id.w_bill_r2, View.VISIBLE);
                } else {
                    rv.setViewVisibility(R.id.w_bill_r2, View.GONE);
                }
            } else {
                rv.setTextViewText(R.id.w_bill_n1, "No spends today");
                rv.setTextViewText(R.id.w_bill_a1, "");
                rv.setViewVisibility(R.id.w_bill_r2, View.GONE);
            }

            rv.setOnClickPendingIntent(R.id.w_bill_root, WidgetStore.launchIntent(ctx, "money", 201));
            rv.setOnClickPendingIntent(R.id.w_bill_add, WidgetStore.launchIntent(ctx, "capture", 202));
            mgr.updateAppWidget(id, rv);
        }
    }
}
