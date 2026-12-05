package com.local.xvpnhelper;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Store {
    static final String TARGET="com.security.xvpn.z35kb";
    static SharedPreferences p(Context c){return c.getSharedPreferences("helper",0);}
    static boolean running(Context c){return p(c).getBoolean("running",false);}
    static void log(Context c,String msg){
        SharedPreferences p=p(c);
        String line=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(new Date())+"  "+msg;
        String[] old=p.getString("history","").split("\n");
        StringBuilder b=new StringBuilder(line);
        for(int i=0;i<Math.min(79,old.length);i++) if(!old[i].isEmpty()) b.append('\n').append(old[i]);
        p.edit().putString("history",b.toString()).apply();
    }
    static void stop(Context c){p(c).edit().putBoolean("running",false).putString("status","متوقف").apply(); log(c,"توقف توسط کاربر");}
}
