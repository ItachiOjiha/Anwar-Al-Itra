package com.anwar.alitra;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import org.json.JSONArray;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** يسمح للأذان بالعمل في وضع السكون: استثناء التطبيق من توفير البطارية (يُنسخ إلى مشروع أندرويد أثناء البناء). */
@CapacitorPlugin(name = "AnwarPower")
public class PowerPlugin extends Plugin {

    @PluginMethod
    public void status(PluginCall call) {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        JSObject r = new JSObject();
        r.put("ignoring", pm != null && pm.isIgnoringBatteryOptimizations(getContext().getPackageName()));
        call.resolve(r);
    }

    @PluginMethod
    public void request(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception e) {
            try {
                Intent j = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                j.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(j);
            } catch (Exception ignored) { }
        }
        call.resolve();
    }

    /** تشخيص كامل لحال الأذان على هذا الجهاز. */
    @PluginMethod
    public void info(PluginCall call) {
        Context c = getContext();
        JSObject r = new JSObject();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        r.put("ignoring", pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName()));
        r.put("notifEnabled", nm != null && nm.areNotificationsEnabled());
        int imp = -1;
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = nm.getNotificationChannel(AdhanAlarm.CH);
            if (ch != null) imp = ch.getImportance();
        }
        r.put("channelImportance", imp);
        r.put("lastFire", AdhanAlarm.prefs(c).getLong("lastFire", 0));
        r.put("lastDue", AdhanAlarm.prefs(c).getLong("lastDue", 0));
        r.put("testAt", AdhanAlarm.prefs(c).getLong("testAt", 0));
        r.put("lastError", AdhanAlarm.prefs(c).getString("lastError", ""));
        r.put("device", Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.SDK_INT);
        long next = 0; int count = 0;
        try {
            JSONArray arr = new JSONArray(AdhanAlarm.prefs(c).getString(AdhanAlarm.KEY, "[]"));
            count = arr.length();
            long now = System.currentTimeMillis();
            for (int i = 0; i < arr.length() && next == 0; i++) { long at = arr.getJSONObject(i).optLong("at", 0); if (at > now) next = at; }
        } catch (Exception ignored) { }
        r.put("next", next); r.put("count", count);
        call.resolve(r);
    }

    @PluginMethod
    public void openNotifSettings(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception ignored) { }
        call.resolve();
    }

    @PluginMethod
    public void openBatterySettings(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception ignored) { }
        call.resolve();
    }

    /** يحفظ جدول الأذانات [{at,title,body}] ويضبط منبّه النظام التالي (قائمة فارغة = إيقاف). */
    @PluginMethod
    public void schedule(PluginCall call) {
        JSArray items = call.getArray("items");
        AdhanAlarm.save(getContext(), items == null ? "[]" : items.toString());
        AdhanAlarm.scheduleNext(getContext());
        JSObject r = new JSObject();
        r.put("count", items == null ? 0 : items.length());
        call.resolve(r);
    }

    /** تنبيه تجريبي بعد عدد من الثواني، بنفس آلية الأذان الحقيقي. */
    @PluginMethod
    public void test(PluginCall call) {
        int sec = Math.max(5, Math.min(20, call.getInt("seconds", 20)));
        long at = System.currentTimeMillis() + sec * 1000L;
        AdhanAlarm.setClock(getContext(), at, AdhanAlarm.firePi(getContext(), at, "تجربة الأذان", "إن سمعت هذا الصوت فالأذان سيعمل في وقته", true));
        AdhanAlarm.setBackup(getContext(), at, at, "تجربة الأذان", "إن سمعت هذا الصوت فالأذان سيعمل في وقته", true);
        AdhanAlarm.prefs(getContext()).edit().putLong("testAt", at).apply();
        JSObject r = new JSObject();
        r.put("at", at);
        call.resolve(r);
    }

    /** إلغاء التجربة الجارية (إن ضُغط الزر بالخطأ). */
    @PluginMethod
    public void cancelTest(PluginCall call) {
        try {
            android.app.AlarmManager am = (android.app.AlarmManager) getContext().getSystemService(android.content.Context.ALARM_SERVICE);
            if (am != null) {
                am.cancel(AdhanAlarm.firePi(getContext(), 0, "", "", true));
                am.cancel(AdhanAlarm.firePi(getContext(), 0, "", "", true, true));
            }
        } catch (Throwable ignored) { }
        AdhanAlarm.prefs(getContext()).edit().remove("testAt").apply();
        call.resolve();
    }
}
