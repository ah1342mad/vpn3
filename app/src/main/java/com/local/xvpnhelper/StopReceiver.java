package com.local.xvpnhelper;
import android.content.*;
import android.app.NotificationManager;
public class StopReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){Store.stop(c); c.getSystemService(NotificationManager.class).cancel(42);}
}
