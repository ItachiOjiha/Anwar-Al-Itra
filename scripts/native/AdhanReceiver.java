package com.anwar.alitra;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long at = intent.getLongExtra("at", System.currentTimeMillis());
        AdhanAlarm.show(context, at, intent.getStringExtra("title"), intent.getStringExtra("body"));
        if (!intent.getBooleanExtra("test", false)) {
            AdhanAlarm.dropUpTo(context, at);
            AdhanAlarm.scheduleNext(context);
        }
    }
}
