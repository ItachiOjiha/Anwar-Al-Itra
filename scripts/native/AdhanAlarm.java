package com.anwar.alitra;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.net.Uri;
import android.app.Notification;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * أذان كمنبّه نظام (AlarmManager.setAlarmClock): لا يؤجّله وضع السكون (Doze) ويوقظ الجهاز.
 * يُخزَّن جدول الأذانات ويُجدول التالي فقط، ثم يعيد المستقبِل جدولة ما بعده، وكذلك بعد إعادة التشغيل.
 */
final class AdhanAlarm {
    static final String PREFS = "anwar_adhan_alarm", KEY = "items", CH = "adhan-alarm-v1", ACTION = "com.anwar.alitra.ADHAN";

    private AdhanAlarm() { }

    static PendingIntent firePi(Context c, long at, String title, String body, boolean test) { return firePi(c, at, title, body, test, false); }

    static PendingIntent firePi(Context c, long at, String title, String body, boolean test, boolean backup) {
        Intent i = new Intent(c, AdhanReceiver.class).setAction(ACTION)
            .putExtra("at", at).putExtra("title", title).putExtra("body", body).putExtra("test", test);
        return PendingIntent.getBroadcast(c, (test ? 7002 : 7001) + (backup ? 10 : 0), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent showPi(Context c) {
        Intent l = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (l == null) l = new Intent();
        return PendingIntent.getActivity(c, 7003, l, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void setClock(Context c, long trigger, PendingIntent p) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.setAlarmClock(new AlarmManager.AlarmClockInfo(trigger, showPi(c)), p);
    }

    /** منبّه احتياطي مستقل (exact + allowWhileIdle) بعد المنبّه الأساسي بثانيتين؛ المستقبِل يتجاهل المكرر. */
    static void setBackup(Context c, long at, long trigger, String title, String body, boolean test) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent p = firePi(c, at, title, body, test, true);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger + 2000L, p);
            else am.setExact(AlarmManager.RTC_WAKEUP, trigger + 2000L, p);
        } catch (Throwable ignored) { }
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static void save(Context c, String json) { prefs(c).edit().putString(KEY, json).apply(); }

    static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]"));
            long now = System.currentTimeMillis();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                long at = o.optLong("at", 0);
                if (at > now - 120000L) {
                    long trig = Math.max(at, now + 1000L);
                    setClock(c, trig, firePi(c, at, o.optString("title"), o.optString("body"), false));
                    setBackup(c, at, trig, o.optString("title"), o.optString("body"), false);
                    return;
                }
            }
        } catch (Exception ignored) { }
        if (am != null) { am.cancel(firePi(c, 0, "", "", false)); am.cancel(firePi(c, 0, "", "", false, true)); }
    }

    static void dropUpTo(Context c, long at) {
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(KEY, "[]")), keep = new JSONArray();
            for (int i = 0; i < arr.length(); i++) if (arr.getJSONObject(i).optLong("at", 0) > at) keep.put(arr.getJSONObject(i));
            save(c, keep.toString());
        } catch (Exception ignored) { }
    }

    static void show(Context c, long at, String title, String body) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        int res = c.getResources().getIdentifier("adhan", "raw", c.getPackageName());
        Uri snd = Uri.parse("android.resource://" + c.getPackageName() + "/" + res);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "الأذان", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("أذان الفجر والظهر والمغرب");
            ch.setSound(snd, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
            b = new Notification.Builder(c, CH);
        } else {
            b = new Notification.Builder(c).setSound(snd, AudioManager.STREAM_ALARM).setPriority(Notification.PRIORITY_MAX);
        }
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(body)
            .setContentIntent(showPi(c)).setAutoCancel(true).setCategory(Notification.CATEGORY_ALARM);
        nm.notify((int) (at / 60000L), b.build());
    }
}
