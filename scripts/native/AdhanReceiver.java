package com.anwar.alitra;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long at = intent.getLongExtra("at", System.currentTimeMillis());
        AdhanAlarm.prefs(context).edit().putLong("lastFire", System.currentTimeMillis()).remove("lastError").apply();
        try {
            AdhanAlarm.show(context, at, intent.getStringExtra("title"), intent.getStringExtra("body"));
        } catch (Throwable t) {
            AdhanAlarm.prefs(context).edit().putString("lastError", String.valueOf(t)).apply();
        }
        if (!intent.getBooleanExtra("test", false)) {
            AdhanAlarm.dropUpTo(context, at);
            AdhanAlarm.scheduleNext(context);
        }
    }
}
