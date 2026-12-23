package com.anwar.alitra;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;

/**
 * يشغّل الأذان بنفسه كمنبّه حقيقي (MediaPlayer على قناة المنبّه) بدل الاعتماد على صوت قناة الإشعار،
 * فلا يُكتم بإعدادات القناة. يظهر إشعار صامت فيه زر «إيقاف»، وإن تعذّر التشغيل يُرفع الإشعار القديم بصوته.
 */
public class AdhanService extends Service {
    static final String CH = "adhan-play-v2", STOP = "com.anwar.alitra.ADHAN_STOP";
    private MediaPlayer mp;
    private AudioManager am;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        long at = intent == null ? System.currentTimeMillis() : intent.getLongExtra("at", System.currentTimeMillis());
        String title = intent == null ? null : intent.getStringExtra("title");
        String body = intent == null ? null : intent.getStringExtra("body");
        if (title == null) title = "حان وقت الأذان";
        if (body == null) body = "";
        boolean fg = false;
        try {
            startForegroundCompat((int) (at / 60000L), buildNotification(title, body));
            fg = true;
        } catch (Throwable t) {
            AdhanAlarm.prefs(this).edit().putString("lastError", "foreground: " + t).apply();
        }
        boolean played = false;
        if (fg) {
            try { play(); played = true; } catch (Throwable t) { AdhanAlarm.prefs(this).edit().putString("lastError", "play: " + t).apply(); }
        }
        AdhanAlarm.prefs(this).edit().putString("lastVia", played ? "service" : "notification").apply();
        if (!played) {
            try { AdhanAlarm.show(this, at, title, body); } catch (Throwable t) { AdhanAlarm.prefs(this).edit().putString("lastError", "show: " + t).apply(); }
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String title, String body) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CH, "تشغيل الأذان", NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("إشعار يظهر فوراً على الشاشة أثناء رفع الأذان مع زر الإيقاف");
                ch.setSound(null, null);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
            b = new Notification.Builder(this, CH);
            if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        } else {
            b = new Notification.Builder(this).setPriority(Notification.PRIORITY_HIGH);
        }
        PendingIntent stop = PendingIntent.getService(this, 7301, new Intent(this, AdhanService.class).setAction(STOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(body)
            .setContentIntent(AdhanAlarm.showPi(this)).setOngoing(true).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause, "إيقاف", stop).build());
        return b.build();
    }

    private void startForegroundCompat(int id, Notification n) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(id, n);
    }

    private void play() throws Exception {
        release();
        int res = getResources().getIdentifier("adhan", "raw", getPackageName());
        if (res == 0) throw new IllegalStateException("raw/adhan missing");
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        mp = new MediaPlayer();
        mp.setAudioAttributes(attrs);
        AssetFileDescriptor afd = getResources().openRawResourceFd(res);
        try { mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength()); } finally { afd.close(); }
        mp.setWakeMode(getApplicationContext(), android.os.PowerManager.PARTIAL_WAKE_LOCK);
        mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer p) { stopSelf(); }
        });
        mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer p, int what, int extra) {
                AdhanAlarm.prefs(AdhanService.this).edit().putString("lastError", "mediaplayer " + what + "/" + extra).apply();
                stopSelf(); return true;
            }
        });
        /* نحجز تركيز الصوت كمنبّه ونتجاهل فقدانه: لا يُوقف الأذان لأن تطبيقاً/متصفحاً أخذ التركيز عند لمس الشاشة */
        try {
            AudioManager.OnAudioFocusChangeListener l = new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) { /* نتجاهل عمداً */ }
            };
            if (Build.VERSION.SDK_INT >= 26) {
                focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attrs).setOnAudioFocusChangeListener(l).setWillPauseWhenDucked(false).build();
                am.requestAudioFocus(focusReq);
            } else {
                am.requestAudioFocus(l, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE);
            }
        } catch (Throwable ignored) { }
        mp.prepare();
        mp.start();
    }

    private AudioFocusRequest focusReq;

    private void release() {
        try { if (am != null && focusReq != null && Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focusReq); } catch (Throwable ignored) { }
        focusReq = null;
        try { if (mp != null) { try { mp.stop(); } catch (Throwable ignored) { } mp.release(); } } catch (Throwable ignored) { }
        mp = null;
    }

    @Override
    public void onDestroy() {
        release();
        try { stopForeground(true); } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
