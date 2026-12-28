
package ir.hesabkhanevade.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;

public class ReminderAlarmService extends Service {
  private static final String CHANNEL = "family_reminder_alarm";
  private ToneGenerator tone;
  private MediaPlayer player;
  private PowerManager.WakeLock wakeLock;

  @Override
  public void onCreate() {
    super.onCreate();
    createChannel();
  }

  private void createChannel() {
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(
        CHANNEL,
        "زنگ یادآوری حساب خانواده",
        NotificationManager.IMPORTANCE_HIGH
      );
      ch.setDescription("هشدار زمان یادداشت‌ها");
      ch.setSound(null, null);
      ((NotificationManager)getSystemService(NOTIFICATION_SERVICE))
        .createNotificationChannel(ch);
    }
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent != null &&
        "ir.hesabkhanevade.app.STOP_REMINDER_SOUND".equals(intent.getAction())) {
      stopSoundOnly();
      return START_STICKY;
    }

    if (intent != null &&
        "ir.hesabkhanevade.app.CLOSE_REMINDER".equals(intent.getAction())) {
      stopAlarm();
      return START_NOT_STICKY;
    }

    String title = intent == null ? "یادآوری حساب خانواده"
      : intent.getStringExtra("title");
    String body = intent == null ? "زمان یادداشت فرا رسیده است"
      : intent.getStringExtra("body");

    Intent stop = new Intent(this, ReminderAlarmService.class)
      .setAction("ir.hesabkhanevade.app.STOP_REMINDER_SOUND");

    int f = PendingIntent.FLAG_UPDATE_CURRENT;
    if (Build.VERSION.SDK_INT >= 23) f |= PendingIntent.FLAG_IMMUTABLE;

    PendingIntent stopPi = PendingIntent.getService(this, 991, stop, f);

    Intent openReminder = new Intent(this, ReminderActivity.class)
      .putExtra("title", title)
      .putExtra("body", body)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

    PendingIntent contentPi = PendingIntent.getActivity(this, 992, openReminder, f);

    Notification n = new NotificationCompat.Builder(this, CHANNEL)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(title == null ? "یادآوری حساب خانواده" : title)
      .setContentText(body == null ? "زمان یادداشت فرا رسیده است" : body)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setOngoing(true)
      .setContentIntent(contentPi)
      .setFullScreenIntent(contentPi, true)
      .addAction(0, "خاموش کردن زنگ", stopPi)
      .build();

    startForeground(991, n);

    try {
      PowerManager pm = (PowerManager)getSystemService(POWER_SERVICE);
      if (pm != null) {
        wakeLock = pm.newWakeLock(
          PowerManager.PARTIAL_WAKE_LOCK,
          "HesabFamily:ReminderAlarm"
        );
        wakeLock.acquire(10 * 60 * 1000L);
      }
    } catch (Exception ignored) {}

    startChosenSound(intent == null ? null : intent.getStringExtra("soundUri"));
    return START_STICKY;
  }

  private void startChosenSound(String soundUri) {
    try {
      Uri uri = (soundUri == null || soundUri.trim().isEmpty())
        ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        : Uri.parse(soundUri);

      player = new MediaPlayer();

      if (Build.VERSION.SDK_INT >= 21) {
        player.setAudioAttributes(new AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build());
      } else {
        player.setAudioStreamType(AudioManager.STREAM_ALARM);
      }

      player.setDataSource(this, uri);
      player.setLooping(true);
      player.setOnErrorListener((mp, what, extra) -> {
        stopSoundOnly();
        return true;
      });
      player.prepare();
      player.start();

    } catch (Exception e) {
      try {
        if (player != null) {
          player.release();
          player = null;
        }
        tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
      } catch (Exception ignored) {}
    }
  }

  private void stopSoundOnly() {
    if (player != null) {
      try {
        if (player.isPlaying()) player.stop();
      } catch (Exception ignored) {}
      try {
        player.release();
      } catch (Exception ignored) {}
      player = null;
    }

    if (tone != null) {
      try {
        tone.stopTone();
        tone.release();
      } catch (Exception ignored) {}
      tone = null;
    }
  }

  private void stopAlarm() {
    stopSoundOnly();

    if (wakeLock != null && wakeLock.isHeld()) {
      wakeLock.release();
      wakeLock = null;
    }

    stopForeground(true);
    stopSelf();
  }

  @Override
  public void onDestroy() {
    stopAlarm();
    super.onDestroy();
  }

  @Override
  public IBinder onBind(Intent i) {
    return null;
  }
}
