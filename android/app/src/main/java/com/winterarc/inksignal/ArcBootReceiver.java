package com.winterarc.inksignal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ArcBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            ArcNotificationHelper.rescheduleAll(context);
        }
    }
}
