package com.winterarc.inksignal;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

public final class ArcNotificationHelper {
    private static final String PREFS = "arc_widget_prefs";
    private static final String KEY_REMINDERS = "reminders_json";
    private static final String CHANNEL_ID = "arc_custom_ops";

    private ArcNotificationHelper() {}

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "ARC Reminders & Custom Operations",
                        NotificationManager.IMPORTANCE_HIGH
                );
                ch.setDescription("Custom habit, food log, spending bill, and daily operation alerts");
                ch.enableVibration(true);
                nm.createNotificationChannel(ch);
            }
        }
    }

    public static boolean hasPermission(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static void saveAndSchedule(Context ctx, String remindersJson) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_REMINDERS, remindersJson).apply();
        rescheduleAll(ctx);
    }

    public static void rescheduleAll(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_REMINDERS, "[]");
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        // Cancel up to 48 previous slots cleanly
        for (int idx = 0; idx < 48; idx++) {
            PendingIntent old = PendingIntent.getBroadcast(
                    ctx,
                    5000 + idx,
                    new Intent(ctx, ArcReminderReceiver.class),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );
            if (old != null) am.cancel(old);
        }

        try {
            JSONArray arr = new JSONArray(raw);
            int limit = Math.min(arr.length(), 48);
            for (int i = 0; i < limit; i++) {
                JSONObject r = arr.optJSONObject(i);
                if (r == null || !r.optBoolean("on", false)) continue;
                String timeStr = r.optString("t", "08:00");
                String label = r.optString("l", "ARC Reminder");
                String op = r.optString("op", "today");
                JSONArray days = r.optJSONArray("days");

                long triggerAt = nextTriggerMillis(timeStr, days);
                if (triggerAt <= 0) continue;

                Intent intent = new Intent(ctx, ArcReminderReceiver.class);
                intent.putExtra("id", r.optString("id", "r" + i));
                intent.putExtra("label", label);
                intent.putExtra("op", op);
                intent.putExtra("notif_id", 7000 + i);

                PendingIntent pi = PendingIntent.getBroadcast(
                        ctx,
                        5000 + i,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (am.canScheduleExactAlarms()) {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                        } else {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    } else {
                        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    }
                } catch (SecurityException se) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    } else {
                        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static long nextTriggerMillis(String hhmm, JSONArray days) {
        try {
            String[] parts = hhmm.split(":");
            int hh = Integer.parseInt(parts[0]);
            int mm = Integer.parseInt(parts[1]);
            Calendar now = Calendar.getInstance();
            Calendar cand = Calendar.getInstance();
            cand.set(Calendar.HOUR_OF_DAY, hh);
            cand.set(Calendar.MINUTE, mm);
            cand.set(Calendar.SECOND, 0);
            cand.set(Calendar.MILLISECOND, 0);

            for (int addDays = 0; addDays < 8; addDays++) {
                Calendar c = (Calendar) cand.clone();
                c.add(Calendar.DAY_OF_YEAR, addDays);
                if (c.getTimeInMillis() <= now.getTimeInMillis() + 1000) continue;
                int monZero = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // 0=Mon..6=Sun
                if (days == null || days.length() == 0 || containsInt(days, monZero)) {
                    return c.getTimeInMillis();
                }
            }
        } catch (Exception ignored) {}
        return -1;
    }

    private static boolean containsInt(JSONArray arr, int target) {
        for (int i = 0; i < arr.length(); i++) {
            if (arr.optInt(i, -1) == target) return true;
        }
        return false;
    }

    public static void showNotification(Context ctx, int notifId, String title, String body, String route) {
        if (!hasPermission(ctx)) return;
        ensureChannel(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        PendingIntent tapPi = WidgetStore.launchIntent(ctx, route != null ? route : "today", 8000 + Math.abs(notifId));

        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);

        nb.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(tapPi);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            nb.setPriority(Notification.PRIORITY_HIGH);
        }

        nm.notify(notifId, nb.build());
    }
}
