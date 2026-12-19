package com.anwar.alitra;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يعيد جدولة الأذان بعد إعادة تشغيل الجهاز أو تحديث التطبيق. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AdhanAlarm.scheduleNext(context);
    }
}
