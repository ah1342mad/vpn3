package com.local.xvpnhelper;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.Locale;

public class MainActivity extends Activity {
    private LinearLayout body; private TextView status, stats, history, access; private Button start;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){render();h.postDelayed(this,1000);}};
    private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->r.run());return b;}
    private void add(View v){body.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void toggle(String title,String key,boolean def){Switch sw=new Switch(this);sw.setText(title);sw.setTextSize(15);sw.setTextColor(Color.WHITE);sw.setPadding(0,dp(8),0,dp(8));sw.setChecked(Store.p(this).getBoolean(key,def));sw.setOnCheckedChangeListener((v,b)->Store.p(this).edit().putBoolean(key,b).apply());add(sw);}
    private void choose(String title,String key,int[] vals,int def){add(label(title,14,0xffafc1ca));Spinner sp=new Spinner(this);String[] names=new String[vals.length];int sel=0;for(int i=0;i<vals.length;i++){names[i]=vals[i]+" ثانیه";if(vals[i]==Store.p(this).getInt(key,def))sel=i;}ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);sp.setAdapter(a);sp.setSelection(sel);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int n,long id){Store.p(MainActivity.this).edit().putInt(key,vals[n]).apply();}public void onNothingSelected(AdapterView<?> p){}});add(sp);}
    @Override public void onCreate(Bundle b){super.onCreate(b);ScrollView scroll=new ScrollView(this);scroll.setFitsSystemWindows(true);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);body.setPadding(dp(22),dp(24),dp(22),dp(28));scroll.addView(body);setContentView(scroll);
        TextView title=label("X-VPN Helper",28,0xff35d2c8);title.setTypeface(null,Typeface.BOLD);title.setGravity(Gravity.CENTER);add(title);
        TextView sub=label("اتصال مجدد خودکار • نسخه آزمایشی ۱.۱",14,0xffafc1ca);sub.setGravity(Gravity.CENTER);add(sub);
        access=label("",14,Color.WHITE);add(access);add(button("فعال‌سازی دسترس‌پذیری",()->new AlertDialog.Builder(this).setTitle("دسترسی حساس اندروید").setMessage("این سرویس می‌تواند به ساختار رابط کاربری فعال دسترسی داشته باشد. کد برنامه فقط عناصر X-VPN را پردازش می‌کند و متن صفحه را ذخیره یا ارسال نمی‌کند. فقط در صورت موافقت و پس از بررسی امنیتی برنامه، به تنظیمات بروید.").setPositiveButton("تنظیمات",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("لغو",null).show()));
        start=button("شروع",()->{if(Store.running(this)){Store.stop(this);render();return;}if(!enabled()){new AlertDialog.Builder(this).setMessage("ابتدا سرویس X-VPN Helper را در تنظیمات دسترس‌پذیری فعال کنید.").setPositiveButton("تنظیمات",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("لغو",null).show();return;} if(getPackageManager().getLaunchIntentForPackage(Store.TARGET)==null){new AlertDialog.Builder(this).setMessage("نسخه مورد انتظار X-VPN نصب نیست.").setPositiveButton("باشه",null).show();return;}new AlertDialog.Builder(this).setTitle("رضایت برای کنترل X-VPN").setMessage("در صورت تأیید، فقط روی عناصر شناخته‌شده X-VPN کلیک می‌شود. هیچ متن صفحه‌ای ذخیره یا ارسال نمی‌شود. با توقف می‌توانید پایش را پایان دهید. در صورت فعال بودن گزینه باز کردن خودکار، X-VPN ممکن است روی برنامه فعلی ظاهر شود.").setPositiveButton("موافقم و شروع",(d,w)->begin()).setNegativeButton("لغو",null).show();});add(start);
        add(button("باز کردن X-VPN",()->{Intent i=getPackageManager().getLaunchIntentForPackage(Store.TARGET);if(i!=null)startActivity(i);else Toast.makeText(this,"X-VPN یافت نشد",Toast.LENGTH_SHORT).show();}));
        status=label("",18,0xff35d2c8);add(status);stats=label("",15,Color.WHITE);add(stats);
        choose("فاصله بررسی وضعیت", "interval",new int[]{2,5,10,15,30,60},2);choose("فاصله تلاش مجدد", "retry",new int[]{5,10,15,30,60},5);
        toggle("اتصال مجدد خودکار","auto",true);toggle("باز کردن خودکار X-VPN هنگام قطع (اختیاری)","foreground",false);toggle("ادامه پایش هنگام خاموشی یا قفل (بدون باز کردن قفل)","locked",true);toggle("ادامه پس از روشن شدن گوشی","boot",false);toggle("نمایش اعلان وضعیت و دکمه توقف","notify",true);
        add(label("تاریخچه آخرین رویدادها",19,0xff35d2c8));add(button("پاک کردن تاریخچه",()->{Store.p(this).edit().remove("history").apply();render();}));history=label("",13,0xffd5e0e5);history.setTextIsSelectable(true);add(history);
        add(label("این برنامه مستقل و غیررسمی است. دسترس‌پذیری فقط برای شناسایی و کلیک عناصر قابل تشخیص X-VPN استفاده می‌شود؛ نه خواندن پیام‌ها یا اطلاعات سایر برنامه‌ها. هیچ داده‌ای به سرور ارسال نمی‌شود. در صفحه قفل یا دکمه ناشناخته، دخالت دستی لازم است. سیستم فقط وجود یک تونل VPN را گزارش می‌کند، نه مالک آن.",13,0xffafc1ca));render();
    }
    private void begin(){Store.p(this).edit().putBoolean("running",true).putLong("started",System.currentTimeMillis()).putString("status","در انتظار بررسی").apply();Store.log(this,"شروع پایش با رضایت کاربر");if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);render();}
    private boolean enabled(){String s=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);if(s==null)return false;ComponentName ours=new ComponentName(this,ReconnectService.class);for(String part:s.split(":")){ComponentName n=ComponentName.unflattenFromString(part);if(ours.equals(n))return true;}return false;}
    private void render(){if(status==null)return;SharedPreferences p=Store.p(this);boolean run=Store.running(this);access.setText(enabled()?"دسترسی: فعال":"دسترسی: غیرفعال");start.setText(run?"توقف پایش":"شروع پایش");status.setText("وضعیت: "+(run&&!enabled()?"دسترسی غیرفعال است":p.getString("status","متوقف")));long sec=run?Math.max(0,(System.currentTimeMillis()-p.getLong("started",System.currentTimeMillis()))/1000):0;stats.setText("اتصال مجدد موفق: "+p.getInt("success",0)+"    |    تلاش: "+p.getInt("attempts",0)+"\nمدت از شروع پایش: "+String.format(Locale.US,"%02d:%02d:%02d",sec/3600,(sec/60)%60,sec%60));history.setText(p.getString("history","هنوز رویدادی ثبت نشده است."));}
    @Override protected void onResume(){super.onResume();h.removeCallbacks(refresh);h.post(refresh);}
    @Override protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
}
