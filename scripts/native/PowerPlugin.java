package com.anwar.alitra;

import android.content.Context;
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
        int sec = call.getInt("seconds", 20);
        long at = System.currentTimeMillis() + sec * 1000L;
        AdhanAlarm.setClock(getContext(), at, AdhanAlarm.firePi(getContext(), at, "تجربة الأذان", "إن سمعت هذا الصوت فالأذان سيعمل في وقته", true));
        call.resolve();
    }
}
