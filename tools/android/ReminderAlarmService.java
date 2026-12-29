package ir.hesabkhanevade.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;

import androidx.core.app.NotificationCompat;

public class ReminderAlarmService extends Service {
    private static final String CHANNEL = "family_reminder_alarm";
    private static final String ACTION_STOP_SOUND = "ir.hesabkhanevade.app.STOP_REMINDER_SOUND";
    private static final String ACTION_CLOSE = "ir.hesabkhanevade.app.CLOSE_REMINDER";

    private MediaPlayer player;
    private ToneGenerator tone;
    private Handler handler;
    private Runnable toneLoop;
    private PowerManager.WakeLock wakeLock;

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler();
        createChannel();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "زنگ یادآوری حساب خانواده", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("هشدار زمان یادداشت‌ها");
            channel.setSound(null, null);
            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP_SOUND.equals(action)) {
            stopSoundOnly();
            return START_NOT_STICKY;
        }
        if (ACTION_CLOSE.equals(action)) {
            stopAlarm();
            return START_NOT_STICKY;
        }

        String title = intent == null ? "یادآوری حساب خانواده" : intent.getStringExtra("title");
        String body = intent == null ? "زمان یادداشت فرا رسیده است" : intent.getStringExtra("body");
        if (title == null || title.trim().isEmpty()) title = "یادآوری حساب خانواده";
        if (body == null || body.trim().isEmpty()) body = "زمان یادداشت فرا رسیده است";

        Intent stop = new Intent(this, ReminderAlarmService.class).setAction(ACTION_STOP_SOUND);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent stopPendingIntent = PendingIntent.getService(this, 991, stop, pendingFlags);

        Intent open = new Intent(this, ReminderActivity.class)
                .putExtra("title", title).putExtra("body", body)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(this, 992, open, pendingFlags);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setContentIntent(contentPendingIntent)
                .setFullScreenIntent(contentPendingIntent, true)
                .addAction(0, "خاموش کردن زنگ", stopPendingIntent)
                .build();
        startForeground(991, notification);

        try {
            PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
            if (manager != null) {
                if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
                wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                        "HesabFamily:ReminderAlarm");
                wakeLock.acquire(10 * 60 * 1000L);
            }
        } catch (Exception ignored) { }

        startChosenSound(intent == null ? null : intent.getStringExtra("soundUri"));
        return START_STICKY;
    }

    private void startChosenSound(String soundUri) {
        stopSoundOnly();
        Uri selected = null;
        if (soundUri != null && !soundUri.trim().isEmpty()) {
            try { selected = Uri.parse(soundUri); } catch (Exception ignored) { }
        }
        if (tryStartPlayer(selected)) return;

        Uri fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (fallback == null) fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (tryStartPlayer(fallback)) return;

        // Last-resort audible fallback; repeat until the user stops the reminder.
        try {
            tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
            toneLoop = new Runnable() {
                @Override public void run() {
                    if (tone == null) return;
                    try { tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200); }
                    catch (Exception ignored) { }
                    handler.postDelayed(this, 1600);
                }
            };
            handler.post(toneLoop);
        } catch (Exception ignored) { stopSoundOnly(); }
    }

    private boolean tryStartPlayer(Uri uri) {
        if (uri == null) return false;
        MediaPlayer candidate = null;
        try {
            candidate = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) {
                candidate.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
            } else {
                candidate.setAudioStreamType(AudioManager.STREAM_ALARM);
            }
            candidate.setDataSource(this, uri);
            candidate.setLooping(true);
            candidate.setOnErrorListener((mp, what, extra) -> {
                stopSoundOnly();
                return true;
            });
            candidate.prepare();
            candidate.start();
            player = candidate;
            return true;
        } catch (Exception ignored) {
            if (candidate != null) {
                try { candidate.release(); } catch (Exception ignoredRelease) { }
            }
            return false;
        }
    }

    private void stopSoundOnly() {
        if (handler != null && toneLoop != null) handler.removeCallbacks(toneLoop);
        toneLoop = null;
        if (player != null) {
            try { if (player.isPlaying()) player.stop(); } catch (Exception ignored) { }
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
        if (tone != null) {
            try { tone.stopTone(); tone.release(); } catch (Exception ignored) { }
            tone = null;
        }
    }

    private void stopAlarm() {
        stopSoundOnly();
        if (wakeLock != null) {
            try { if (wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) { }
            wakeLock = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() { stopAlarm(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
