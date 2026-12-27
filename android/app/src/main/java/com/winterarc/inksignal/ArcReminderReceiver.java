package com.winterarc.inksignal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ArcReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String label = intent.getStringExtra("label");
        String op = intent.getStringExtra("op");
        int notifId = intent.getIntExtra("notif_id", 7001);

        ArcNotificationHelper.showNotification(
                context,
                notifId,
                "ARC · Custom Reminder",
                label != null && !label.isEmpty() ? label : "Time for your daily protocol",
                op != null ? op : "today"
        );

        // Schedule next occurrence
        ArcNotificationHelper.rescheduleAll(context);
    }
}
