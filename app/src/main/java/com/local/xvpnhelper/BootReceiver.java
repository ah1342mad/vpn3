package com.local.xvpnhelper;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        if(!Store.p(c).getBoolean("boot",false)) Store.p(c).edit().putBoolean("running",false).putString("status","متوقف پس از راه‌اندازی").apply();
        else if(Store.running(c)) Store.log(c,"راه‌اندازی گوشی؛ انتظار برای سرویس و باز کردن قفل");
    }
}
