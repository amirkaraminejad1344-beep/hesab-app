package ir.hesabkhanevade.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.JSArray;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONObject;

@CapacitorPlugin(name = "ReminderAlarm")
public class ReminderAlarmPlugin extends Plugin {
  @PluginMethod
  public void requestExactAlarmPermission(PluginCall call) {
    if (Build.VERSION.SDK_INT < 31) { call.resolve(); return; }
    AlarmManager am = (AlarmManager)getContext().getSystemService(Context.ALARM_SERVICE);
    if (am != null && am.canScheduleExactAlarms()) { com.getcapacitor.JSObject r=new com.getcapacitor.JSObject(); r.put("alreadyGranted",true); call.resolve(r); return; }
    try {
      Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        Uri.parse("package:" + getContext().getPackageName()));
      getActivity().startActivity(i);
      com.getcapacitor.JSObject r=new com.getcapacitor.JSObject(); r.put("settingsOpened",true); call.resolve(r);
    } catch (Exception e) { call.reject("برای زنگ دقیق، اجازه زمان‌بندی هشدارها لازم است: " + e.getMessage(), e); }
  }

  @PluginMethod
  public void requestNotificationPermission(PluginCall call) {
    if (Build.VERSION.SDK_INT < 33 || getContext().checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) { call.resolve(); return; }
    try { getActivity().requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 193); call.resolve(); }
    catch (Exception e) { call.reject("درخواست اجازه اعلان انجام نشد: "+e.getMessage(),e); }
  }

  @PluginMethod
  public void schedule(PluginCall call) {
    JSArray arr = call.getArray("reminders");
    if (arr == null) { call.reject("فهرست یادآوری‌ها ارسال نشده است"); return; }
    try {
      Context c = getContext();
      android.content.SharedPreferences prefs = c.getSharedPreferences("family_reminders", 0);
      AlarmManager am = (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
      if (am == null) throw new Exception("سرویس هشدار اندروید در دسترس نیست");
      for (String key : prefs.getAll().keySet()) if (key.endsWith(".at")) {
        String oldId=key.substring(0,key.length()-3);
        Intent oldIntent=new Intent(c,ReminderAlarmReceiver.class).setAction("ir.hesabkhanevade.app.REMINDER").setData(Uri.parse("family-reminder://"+Uri.encode(oldId)));
        int oldFlags=PendingIntent.FLAG_NO_CREATE; if(Build.VERSION.SDK_INT>=23)oldFlags|=PendingIntent.FLAG_IMMUTABLE;
        PendingIntent oldPi=PendingIntent.getBroadcast(c,oldId.hashCode(),oldIntent,oldFlags);
        if(oldPi!=null){am.cancel(oldPi);oldPi.cancel();}
      }
      android.content.SharedPreferences.Editor ed = prefs.edit().clear();
      for (int i=0;i<arr.length();i++) {
        JSONObject o = arr.getJSONObject(i);
        String id=o.optString("id", ""); long at=o.optLong("at", 0L);
        if (id.isEmpty() || at <= System.currentTimeMillis()) continue;
        String title=o.optString("title", "یادآوری حساب خانواده");
        String body=o.optString("body", "زمان یادداشت فرا رسیده است");
        ed.putLong(id+".at",at).putString(id+".title",title).putString(id+".body",body);
        Intent intent=new Intent(c, ReminderAlarmReceiver.class).setAction("ir.hesabkhanevade.app.REMINDER").setData(Uri.parse("family-reminder://"+Uri.encode(id)));
        intent.putExtra("id",id).putExtra("title",title).putExtra("body",body);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=23) flags|=PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi=PendingIntent.getBroadcast(c, id.hashCode(), intent, flags);
        if(Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) {
          ed.apply(); call.reject("اجازه هشدار دقیق اندروید فعال نیست؛ یک‌بار گزینه اجازه زنگ دقیق را فعال کنید."); return;
        }
        if(Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        else am.setExact(AlarmManager.RTC_WAKEUP,at,pi);
      }
      ed.apply(); call.resolve();
    } catch(Exception e) { call.reject("تنظیم زنگ یادآوری ناموفق بود: "+e.getMessage(),e); }
  }
}
