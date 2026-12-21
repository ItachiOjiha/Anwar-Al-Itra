package com.anwar.alitra;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.GeomagneticField;
import android.view.Surface;
import android.view.WindowManager;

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
        r.put("lastVia", AdhanAlarm.prefs(c).getString("lastVia", ""));
        try { android.media.AudioManager au = (android.media.AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            r.put("alarmVol", au.getStreamVolume(android.media.AudioManager.STREAM_ALARM)); r.put("alarmMax", au.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM)); } catch (Throwable ignored) { }
        r.put("device", Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.SDK_INT);
        long next = 0; int count = 0; String nextBody = "";
        try {
            JSONArray arr = new JSONArray(AdhanAlarm.prefs(c).getString(AdhanAlarm.KEY, "[]"));
            count = arr.length();
            long now = System.currentTimeMillis();
            for (int i = 0; i < arr.length() && next == 0; i++) { JSONObject o = arr.getJSONObject(i); long at = o.optLong("at", 0); if (at > now) { next = at; nextBody = o.optString("body"); } }
        } catch (Exception ignored) { }
        r.put("next", next); r.put("count", count); r.put("nextBody", nextBody);
        r.put("armed", AdhanAlarm.prefs(c).getInt("armed", 0));
        r.put("armedAt", AdhanAlarm.prefs(c).getLong("armedAt", 0));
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

    /** تجربة المسار الحقيقي كاملاً: تُدرج أذاناً وهمياً في الجدول المخزَّن فيمرّ بنفس الجدولة والمستقبِل وإعادة جدولة ما بعده. */
    @PluginMethod
    public void testReal(PluginCall call) {
        Context c = getContext();
        int sec = Math.max(30, Math.min(300, call.getInt("seconds", 60)));
        long at = System.currentTimeMillis() + sec * 1000L;
        try {
            JSONArray arr = new JSONArray(AdhanAlarm.prefs(c).getString(AdhanAlarm.KEY, "[]")), out = new JSONArray();
            JSONObject t = new JSONObject().put("at", at).put("title", "تجربة مسار الأذان الحقيقي")
                .put("body", "مرّ هذا التنبيه بنفس مسار الأذان الحقيقي: جدولة ثم منبّه ثم إشعار ثم جدولة التالي");
            boolean put = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (!put && o.optLong("at", 0) > at) { out.put(t); put = true; }
                out.put(o);
            }
            if (!put) out.put(t);
            AdhanAlarm.save(c, out.toString());
            AdhanAlarm.scheduleNext(c);
            JSObject r = new JSObject();
            r.put("at", at); r.put("count", out.length());
            call.resolve(r);
        } catch (Exception e) { call.reject(String.valueOf(e)); }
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

    /* ── البوصلة من مستشعر النظام (متجه الدوران المدمج) بدل أحداث المتصفح غير المنضبطة ── */
    private SensorManager sm;
    private SensorEventListener sl;
    private volatile double compH = -1;
    private volatile int compAcc = 0;
    private float decl = 0f;

    @PluginMethod
    public void compassStart(PluginCall call) {
        try {
            if (call.hasOption("lat") && call.hasOption("lng")) {
                decl = new GeomagneticField(call.getDouble("lat").floatValue(), call.getDouble("lng").floatValue(), 0f, System.currentTimeMillis()).getDeclination();
            }
            startCompass();
            JSObject r = new JSObject();
            r.put("ok", sl != null);
            r.put("decl", decl);
            call.resolve(r);
        } catch (Throwable t) { call.reject(String.valueOf(t)); }
    }

    private void startCompass() {
        if (sl != null) return;
        sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        Sensor rv = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rv == null) return;
        final float[] R = new float[9];
        sl = new SensorEventListener() {
            public void onAccuracyChanged(Sensor s, int a) { compAcc = a; }
            public void onSensorChanged(SensorEvent e) {
                SensorManager.getRotationMatrixFromVector(R, e.values);
                int rot = Surface.ROTATION_0;
                try { rot = ((WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRotation(); } catch (Throwable ignored) { }
                double th = rot * Math.PI / 2, ux = Math.sin(th), uy = Math.cos(th);
                /* اتجاه وجهك: أعلى الشاشة إن كان الجهاز أفقياً، وظهر الجهاز إن كان قائماً */
                double upE = R[0] * ux + R[1] * uy, upN = R[3] * ux + R[4] * uy;
                double bkE = -R[2], bkN = -R[5];
                boolean useUp = upE * upE + upN * upN >= bkE * bkE + bkN * bkN;
                double fe = useUp ? upE : bkE, fn = useUp ? upN : bkN;
                double h = Math.toDegrees(Math.atan2(fe, fn)) + decl;
                compH = ((h % 360) + 360) % 360;
            }
        };
        sm.registerListener(sl, rv, SensorManager.SENSOR_DELAY_GAME);
    }

    @PluginMethod
    public void compassHeading(PluginCall call) {
        startCompass();
        JSObject r = new JSObject();
        r.put("ok", sl != null);
        r.put("h", compH);
        r.put("acc", compAcc);
        call.resolve(r);
    }

    @PluginMethod
    public void compassStop(PluginCall call) {
        stopCompass();
        call.resolve();
    }

    private void stopCompass() {
        try { if (sm != null && sl != null) sm.unregisterListener(sl); } catch (Throwable ignored) { }
        sl = null; compH = -1;
    }

    @Override
    protected void handleOnPause() { stopCompass(); }
}
