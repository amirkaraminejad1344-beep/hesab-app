package ir.hesabkhanevade.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.net.Uri;
import android.os.Build;

public class ReminderAlarmReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent in) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(in.getAction()) || "android.intent.action.MY_PACKAGE_REPLACED".equals(in.getAction())) { restore(c); return; }
    Intent service=new Intent(c, ReminderAlarmService.class);
    service.putExtras(in.getExtras()==null?new android.os.Bundle():in.getExtras());
    if(Build.VERSION.SDK_INT>=26) c.startForegroundService(service); else c.startService(service);
  }
  static void restore(Context c) {
    android.content.SharedPreferences p=c.getSharedPreferences("family_reminders",0);
    AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE); if(am==null)return;
    for(String k:p.getAll().keySet()) if(k.endsWith(".at")) {
      String id=k.substring(0,k.length()-3); long at=p.getLong(k,0L); if(at<=System.currentTimeMillis())continue;
      Intent i=new Intent(c,ReminderAlarmReceiver.class).setAction("ir.hesabkhanevade.app.REMINDER").setData(Uri.parse("family-reminder://"+Uri.encode(id)));
      i.putExtra("id",id).putExtra("title",p.getString(id+".title","یادآوری حساب خانواده")).putExtra("body",p.getString(id+".body","زمان یادداشت فرا رسیده است"));
      int f=PendingIntent.FLAG_UPDATE_CURRENT; if(Build.VERSION.SDK_INT>=23)f|=PendingIntent.FLAG_IMMUTABLE;
      PendingIntent pi=PendingIntent.getBroadcast(c,id.hashCode(),i,f);
      try { if(Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) continue; if(Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);else am.setExact(AlarmManager.RTC_WAKEUP,at,pi); } catch(Exception ignored){}
    }
  }
}
