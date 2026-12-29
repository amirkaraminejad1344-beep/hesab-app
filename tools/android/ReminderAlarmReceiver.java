package ir.hesabkhanevade.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

public class ReminderAlarmReceiver extends BroadcastReceiver {
    private static final String PREFS = "family_reminders";
    private static final String ACTION_REMINDER = "ir.hesabkhanevade.app.REMINDER";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.MY_PACKAGE_REPLACED".equals(action)) {
            restore(context);
            return;
        }

        Intent service = new Intent(context, ReminderAlarmService.class);
        if (intent.getExtras() != null) service.putExtras(intent.getExtras());
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service);
        else context.startService(service);
    }

    static void restore(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        String selectedSound = prefs.getString("sound_uri", "");
        for (String key : prefs.getAll().keySet()) {
            if (!key.endsWith(".at")) continue;

            String id = key.substring(0, key.length() - 3);
            long at = prefs.getLong(key, 0L);
            if (at <= System.currentTimeMillis()) continue;

            String soundUri = prefs.getString(id + ".sound", "");
            if (soundUri == null || soundUri.trim().isEmpty()) soundUri = selectedSound;

            Intent alarmIntent = new Intent(context, ReminderAlarmReceiver.class)
                    .setAction(ACTION_REMINDER)
                    .setData(Uri.parse("family-reminder://" + Uri.encode(id)));
            alarmIntent.putExtra("id", id);
            alarmIntent.putExtra("title", prefs.getString(id + ".title", "یادآوری حساب خانواده"));
            alarmIntent.putExtra("body", prefs.getString(id + ".body", "زمان یادداشت فرا رسیده است"));
            alarmIntent.putExtra("soundUri", soundUri == null ? "" : soundUri);

            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, id.hashCode(), alarmIntent, flags);
            try {
                if (Build.VERSION.SDK_INT >= 31 && !alarmManager.canScheduleExactAlarms()) continue;
                if (Build.VERSION.SDK_INT >= 23) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, at, pendingIntent);
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, at, pendingIntent);
                }
            } catch (Exception ignored) {
                // Keep the saved reminder; it can be rescheduled after permission is granted.
            }
        }
    }
}
