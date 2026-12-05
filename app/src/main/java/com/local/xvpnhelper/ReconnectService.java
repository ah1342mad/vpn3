package com.local.xvpnhelper;

import android.accessibilityservice.*;
import android.app.*;
import android.content.*;
import android.graphics.Rect;
import android.net.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;

public class ReconnectService extends AccessibilityService {
    private final Handler h=new Handler(Looper.getMainLooper());
    private boolean wasRunning, pending, lastNetwork, networkKnown, receiverRegistered;
    private long nextAction, deadline, absentSince, lastLaunch, uiGrace;
    private int backs;
    private String lastNotice="";
    private final Runnable tick=new Runnable(){public void run(){try{step();}catch(RuntimeException e){status("خطای موقت؛ بررسی دوباره"); nextAction=now()+5000;}finally{h.postDelayed(this,Math.max(2,Store.p(ReconnectService.this).getInt("interval",2))*1000L);}}};
    private final BroadcastReceiver screen=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){h.removeCallbacks(tick);h.post(tick);}};
    private long now(){return SystemClock.elapsedRealtime();}
    @Override protected void onServiceConnected(){super.onServiceConnected(); NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("monitor","X-VPN monitoring",NotificationManager.IMPORTANCE_LOW));IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);f.addAction(Intent.ACTION_SCREEN_OFF);if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screen,f);receiverRegistered=true;h.removeCallbacks(tick);h.post(tick);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){/* Events are filtered to X-VPN by XML; no event content retained. */}
    @Override public void onInterrupt(){h.removeCallbacks(tick);h.postDelayed(tick,2000);}
    @Override public void onDestroy(){h.removeCallbacks(tick);if(receiverRegistered)unregisterReceiver(screen);getSystemService(NotificationManager.class).cancel(42);super.onDestroy();}
    private void status(String s){SharedPreferences p=Store.p(this);if(!s.equals(p.getString("status","")))p.edit().putString("status",s).apply();NotificationManager nm=getSystemService(NotificationManager.class);if(!Store.running(this)||!p.getBoolean("notify",true)){nm.cancel(42);lastNotice="";return;}if(s.equals(lastNotice))return;if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getBroadcast(this,2,new Intent(this,StopReceiver.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);nm.notify(42,new Notification.Builder(this,"monitor").setSmallIcon(R.drawable.ic_helper).setContentTitle("X-VPN Helper").setContentText(s).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"توقف",stop).build()).build());lastNotice=s;}
    private boolean vpn(){ConnectivityManager cm=getSystemService(ConnectivityManager.class);Network active=cm.getActiveNetwork();NetworkCapabilities a=active==null?null:cm.getNetworkCapabilities(active);if(a!=null&&a.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return true;for(Network n:cm.getAllNetworks()){NetworkCapabilities c=cm.getNetworkCapabilities(n);if(c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return true;}return false;}
    private void resetCycle(){pending=false;backs=0;deadline=0;nextAction=0;lastLaunch=0;absentSince=0;uiGrace=0;networkKnown=false;}
    private void success(){if(pending){SharedPreferences p=Store.p(this);p.edit().putInt("success",p.getInt("success",0)+1).apply();Store.log(this,"فعال شدن تونل پس از درخواست اتصال");pending=false;}backs=0;}
    private void step(){
        SharedPreferences p=Store.p(this);long t=now();if(!Store.running(this)){if(wasRunning){resetCycle();wasRunning=false;}status("متوقف");return;}if(!wasRunning){resetCycle();wasRunning=true;}
        boolean locked=getSystemService(KeyguardManager.class).isKeyguardLocked()||!getSystemService(PowerManager.class).isInteractive();
        if(locked&&!p.getBoolean("locked",true)){status("پایش در زمان قفل متوقف است");return;}
        boolean connected=vpn();if(!networkKnown||connected!=lastNetwork){if(networkKnown)Store.log(this,connected?"تونل VPN فعال شد":"تونل VPN قطع شد");lastNetwork=connected;networkKnown=true;absentSince=connected?0:t;}if(!connected&&absentSince==0)absentSince=t;
        if(locked){if(connected&&pending)success();status(connected?"تونل فعال؛ صفحه قفل است":"اتصال قطع؛ در انتظار باز شدن صفحه");return;}
        if(!p.getBoolean("auto",true)){pending=false;status(connected?"تونل فعال؛ اتصال خودکار خاموش":"اتصال قطع؛ اتصال خودکار خاموش");return;}
        if(connected){if(pending)success();status("یک تونل VPN فعال است؛ مالک تونل نامشخص");return;}
        AccessibilityNodeInfo root=getRootInActiveWindow();String pkg=root==null||root.getPackageName()==null?"":root.getPackageName().toString();boolean target=Store.TARGET.equals(pkg);
        // The network API identifies a VPN transport, not its owning app. Never touch another VPN.
        if(t<nextAction)return;
        if(pending&&t>=deadline){pending=false;Store.log(this,"مهلت اتصال تمام شد؛ تلاش مجدد");nextAction=t+Math.max(5,p.getInt("retry",5))*1000L;status("اتصال ناموفق؛ انتظار برای تلاش مجدد");return;}
        if(!target){
            if(t<uiGrace){status("اتصال اعلام شده؛ انتظار برای تأیید شبکه");return;}
            if(pending){status("در انتظار نتیجه اتصال");return;}
            if(!p.getBoolean("foreground",false)){status("اتصال قطع؛ X-VPN را باز کنید");return;}
            if(pkg.isEmpty()||pkg.equals("com.android.systemui")||pkg.equals("com.android.settings")||pkg.equals("com.google.android.permissioncontroller")||pkg.equals("com.android.permissioncontroller")){status("در انتظار صفحه مناسب");return;}
            if(t-lastLaunch<10000&&lastLaunch!=0){status("در انتظار باز شدن X-VPN");return;}
            Intent i=getPackageManager().getLaunchIntentForPackage(Store.TARGET);if(i==null){status("X-VPN نصب نیست یا شناسه متفاوت است");return;}
            backs=0;i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);lastLaunch=t;nextAction=t+2000;startActivity(i);status("در حال باز کردن X-VPN");return;
        }
        if(root==null)return;
        ArrayList<AccessibilityNodeInfo> nodes=new ArrayList<>();collect(root,nodes,0);
        boolean dialog=has(nodes,"disconnected")&&(contains(nodes,"session limit")||contains(nodes,"upgrade to unlimited"));
        boolean off=has(nodes,"vpn is off");boolean on=has(nodes,"vpn is on");boolean successPage=has(nodes,"connected")&&(contains(nodes,"securely connected")||has(nodes,"free server")||has(nodes,"share with friends"));boolean connecting=has(nodes,"connecting")||contains(nodes,"connecting...")||contains(nodes,"establishing connection");
        if(dialog){if(pending){pending=false;Store.log(this,"پیام قطع نشست مشاهده شد");}status("پیام قطع اتصال؛ بستن پنجره");boolean clicked=clickClose(nodes);nextAction=t+(clicked?1800:5000);if(!clicked)status("ضربدر قابل شناسایی نیست؛ بررسی دوباره");return;}
        if(on||successPage){uiGrace=t+12000;status("X-VPN اتصال را اعلام کرده؛ انتظار تأیید شبکه");
            // Only if Android reports no VPN for a sustained period, check whether the result page is stale.
            if(successPage&&!pending&&t-absentSince>12000&&backs<1){if(clickExact(nodes,"back")){backs++;nextAction=t+2000;}}
            return;}
        if(connecting||pending){status("در انتظار نتیجه اتصال");return;}
        if(off&&has(nodes,"free servers")&&has(nodes,"home")){
            boolean clicked=clickConnect(nodes);
            if(clicked){p.edit().putInt("attempts",p.getInt("attempts",0)+1).apply();Store.log(this,"درخواست اتصال جدید");pending=true;deadline=t+30000;nextAction=t+2500;status("در حال اتصال مجدد");}else{status("دکمه اتصال قابل شناسایی نیست");nextAction=t+5000;}return;
        }
        // Bounded navigation only within X-VPN; never click upgrade, purchase, ads, or system dialogs.
        if(backs<2&&has(nodes,"home")){if(clickExact(nodes,"home")){backs++;nextAction=t+2000;status("بازگشت به صفحه اصلی X-VPN");return;}}
        status("صفحه X-VPN نامشخص؛ نیاز به بررسی دستی");nextAction=t+5000;
    }
    private void collect(AccessibilityNodeInfo n,ArrayList<AccessibilityNodeInfo> out,int depth){if(n==null||depth>32||out.size()>=900||!Store.TARGET.contentEquals(n.getPackageName()==null?"":n.getPackageName()))return;if(n.isVisibleToUser())out.add(n);for(int i=0;i<n.getChildCount()&&out.size()<900;i++)collect(n.getChild(i),out,depth+1);}
    private String norm(CharSequence s){return s==null?"":s.toString().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    private boolean matches(AccessibilityNodeInfo n,String s){return norm(n.getText()).equals(s)||norm(n.getContentDescription()).equals(s);}
    private boolean has(ArrayList<AccessibilityNodeInfo> ns,String s){for(AccessibilityNodeInfo n:ns)if(matches(n,s))return true;return false;}
    private boolean contains(ArrayList<AccessibilityNodeInfo> ns,String s){for(AccessibilityNodeInfo n:ns)if(norm(n.getText()).contains(s)||norm(n.getContentDescription()).contains(s))return true;return false;}
    private boolean click(AccessibilityNodeInfo n){AccessibilityNodeInfo a=getRootInActiveWindow();if(!Store.running(this)||getSystemService(KeyguardManager.class).isKeyguardLocked()||!getSystemService(PowerManager.class).isInteractive()||a==null||!Store.TARGET.contentEquals(a.getPackageName()==null?"":a.getPackageName()))return false;for(int i=0;n!=null&&i<4;i++,n=n.getParent())if(n.isEnabled()&&n.isVisibleToUser()&&n.isClickable()&&Store.TARGET.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;return false;}
    private boolean clickExact(ArrayList<AccessibilityNodeInfo> ns,String s){for(AccessibilityNodeInfo n:ns)if(matches(n,s)&&click(n))return true;return false;}
    private boolean clickClose(ArrayList<AccessibilityNodeInfo> ns){for(AccessibilityNodeInfo n:ns){String id=norm(n.getViewIdResourceName());if(matches(n,"close")||matches(n,"dismiss")||matches(n,"×")||matches(n,"x")||id.endsWith("/iv_close")||id.endsWith("/btn_close")){Rect r=new Rect();n.getBoundsInScreen(r);android.util.DisplayMetrics m=metrics();if(r.centerX()>m.widthPixels*.60&&r.centerY()>m.heightPixels*.24&&r.centerY()<m.heightPixels*.50&&click(n))return true;}}return false;}
    private boolean clickConnect(ArrayList<AccessibilityNodeInfo> ns){for(AccessibilityNodeInfo n:ns){String id=norm(n.getViewIdResourceName());if(matches(n,"connect")||matches(n,"power")||id.endsWith("/btn_connect")||id.endsWith("/connect_button")){Rect r=new Rect();n.getBoundsInScreen(r);android.util.DisplayMetrics m=metrics();if(r.centerX()>m.widthPixels*.25&&r.centerX()<m.widthPixels*.75&&r.centerY()>m.heightPixels*.22&&r.centerY()<m.heightPixels*.48&&click(n))return true;}}return false;}
    @SuppressWarnings("deprecation") private android.util.DisplayMetrics metrics(){android.util.DisplayMetrics m=new android.util.DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(m);return m;}
}
