package com.anwar.alitra;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long at = intent.getLongExtra("at", System.currentTimeMillis());
        boolean isTest = intent.getBooleanExtra("test", false);
        String hk = isTest ? "handledTest" : "handledAdhan";
        if (at <= AdhanAlarm.prefs(context).getLong(hk, 0)) return; /* المنبّه الاحتياطي: سبق التعامل مع هذا الموعد */
        AdhanAlarm.prefs(context).edit().putLong(hk, at).putLong("lastFire", System.currentTimeMillis()).putLong("lastDue", at).remove("lastError").apply();
        if (isTest) AdhanAlarm.prefs(context).edit().remove("testAt").apply();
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
