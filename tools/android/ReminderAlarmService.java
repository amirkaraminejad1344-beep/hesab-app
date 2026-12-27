package ir.hesabkhanevade.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;

public class ReminderAlarmService extends Service {
  private static final String CHANNEL="family_reminder_alarm";
  private ToneGenerator tone; private Handler handler; private Runnable beeper; private PowerManager.WakeLock wakeLock;
  @Override public void onCreate(){ super.onCreate(); handler=new Handler(); createChannel(); }
  private void createChannel(){ if(Build.VERSION.SDK_INT>=26){ NotificationChannel ch=new NotificationChannel(CHANNEL,"زنگ یادآوری حساب خانواده",NotificationManager.IMPORTANCE_HIGH); ch.setDescription("هشدار زمان یادداشت‌ها"); ch.setSound(null,null); ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch); } }
  @Override public int onStartCommand(Intent intent,int flags,int startId){
    if(intent!=null && "ir.hesabkhanevade.app.STOP_REMINDER".equals(intent.getAction())){ stopAlarm(); return START_NOT_STICKY; }
    String title=intent==null?"یادآوری حساب خانواده":intent.getStringExtra("title"); String body=intent==null?"زمان یادداشت فرا رسیده است":intent.getStringExtra("body");
    Intent stop=new Intent(this,ReminderAlarmService.class).setAction("ir.hesabkhanevade.app.STOP_REMINDER");
    int f=PendingIntent.FLAG_UPDATE_CURRENT; if(Build.VERSION.SDK_INT>=23)f|=PendingIntent.FLAG_IMMUTABLE;
    PendingIntent stopPi=PendingIntent.getService(this,991,stop,f);
    Notification n=new NotificationCompat.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title==null?"یادآوری حساب خانواده":title).setContentText(body==null?"زمان یادداشت فرا رسیده است":body).setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM).setOngoing(true).addAction(0,"خاموش کردن زنگ",stopPi).build();
    startForeground(991,n);
    try { PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE); if(pm!=null){wakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"HesabFamily:ReminderAlarm");wakeLock.acquire(10*60*1000L);} } catch(Exception ignored){}
    startBeep(); return START_STICKY;
  }
  private void startBeep(){ try{ tone=new ToneGenerator(AudioManager.STREAM_ALARM,100); beeper=new Runnable(){public void run(){ if(tone!=null){tone.startTone(ToneGenerator.TONE_PROP_BEEP2,260);handler.postDelayed(()->{if(tone!=null)tone.startTone(ToneGenerator.TONE_PROP_BEEP,520);},330);handler.postDelayed(this,1550);} }}; handler.post(beeper); }catch(Exception ignored){} }
  private void stopAlarm(){ if(handler!=null && beeper!=null)handler.removeCallbacks(beeper); if(tone!=null){tone.stopTone();tone.release();tone=null;} if(wakeLock!=null && wakeLock.isHeld()){wakeLock.release();wakeLock=null;} stopForeground(true); stopSelf(); }
  @Override public void onDestroy(){ stopAlarm(); super.onDestroy(); }
  @Override public IBinder onBind(Intent i){return null;}
}
