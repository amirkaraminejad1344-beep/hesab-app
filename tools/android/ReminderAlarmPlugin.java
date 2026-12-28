package ir.hesabkhanevade.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.media.Ringtone;
import android.media.RingtoneManager;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import org.json.JSONObject;

@CapacitorPlugin(
    name = "ReminderAlarm",
    permissions = {
        @Permission(
            alias = "notifications",
            strings = { android.Manifest.permission.POST_NOTIFICATIONS }
        )
    }
)
public class ReminderAlarmPlugin extends Plugin {

    private static final String PREFS_NAME = "family_reminders";
    private static final String ACTION_REMINDER = "ir.hesabkhanevade.app.REMINDER";

    @PluginMethod
    public void requestExactAlarmPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 31) {
            call.resolve();
            return;
        }

        AlarmManager alarmManager = (AlarmManager) getContext()
            .getSystemService(Context.ALARM_SERVICE);

        if (alarmManager != null && alarmManager.canScheduleExactAlarms()) {
            JSObject result = new JSObject();
            result.put("alreadyGranted", true);
            call.resolve(result);
            return;
        }

        try {
            Intent intent = new Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + getContext().getPackageName())
            );
            getActivity().startActivity(intent);
            JSObject result = new JSObject();
            result.put("settingsOpened", true);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("ط¨ط±ط§غŒ ط²ظ†ع¯ ط¯ظ‚غŒظ‚طŒ ط§ط¬ط§ط²ظ‡ ط²ظ…ط§ظ†â€Œط¨ظ†ط¯غŒ ظ‡ط´ط¯ط§ط±ظ‡ط§ ظ„ط§ط²ظ… ط§ط³طھ: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void requestNotificationPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33 ||
            getContext().checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            call.resolve();
            return;
        }
        requestPermissionForAlias("notifications", call, "notificationPermissionResult");
    }

    @PermissionCallback
    private void notificationPermissionResult(PluginCall call) {
        if (call == null) return;

        if (Build.VERSION.SDK_INT < 33 ||
            getContext().checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            call.resolve();
        } else {
            call.reject("ط¨ط±ط§غŒ ظ†ظ…ط§غŒط´ غŒط§ط¯ط¢ظˆط±غŒ ظ‡ظ†ع¯ط§ظ… ط¨ط³طھظ‡â€Œط¨ظˆط¯ظ† ط¨ط±ظ†ط§ظ…ظ‡طŒ ط§ط¬ط§ط²ظ‡ ط§ط¹ظ„ط§ظ†â€Œظ‡ط§ ط±ط§ ظپط¹ط§ظ„ ع©ظ†غŒط¯.");
        }
    }

    @PluginMethod
    public void requestFullScreenIntentPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 34) {
            call.resolve();
            return;
        }

        try {
            android.app.NotificationManager notificationManager =
                (android.app.NotificationManager) getContext()
                    .getSystemService(Context.NOTIFICATION_SERVICE);

            if (notificationManager != null && notificationManager.canUseFullScreenIntent()) {
                JSObject result = new JSObject();
                result.put("alreadyGranted", true);
                call.resolve(result);
                return;
            }

            Intent settingsIntent = new Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:" + getContext().getPackageName())
            );
            getActivity().startActivity(settingsIntent);

            JSObject result = new JSObject();
            result.put("settingsOpened", true);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("ط¨ط±ط§غŒ ظ†ظ…ط§غŒط´ طھظ…ط§ظ…â€Œطµظپط­ظ‡ غŒط§ط¯ط¢ظˆط±غŒطŒ ط§ط¬ط§ط²ظ‡ ظ…ط±ط¨ظˆط· ط±ط§ ط¯ط± طھظ†ط¸غŒظ…ط§طھ ط¨ط±ط±ط³غŒ ع©ظ†غŒط¯: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void pickSound(PluginCall call) {
        try {
            Intent pickerIntent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            pickerIntent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL);
            pickerIntent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "ط§ظ†طھط®ط§ط¨ طµط¯ط§غŒ غŒط§ط¯ط¢ظˆط±غŒ");
            pickerIntent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
            pickerIntent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);

            String currentSound = getContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("sound_uri", null);
            if (currentSound != null && !currentSound.isEmpty()) {
                pickerIntent.putExtra(
                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                    Uri.parse(currentSound)
                );
            }

            startActivityForResult(call, pickerIntent, "soundPicked");
        } catch (Exception e) {
            call.reject("ط¨ط§ط²ع©ط±ط¯ظ† ط§ظ†طھط®ط§ط¨â€Œع¯ط± طµط¯ط§غŒ ع¯ظˆط´غŒ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void soundPicked(PluginCall call, ActivityResult result) {
        if (call == null) return;

        if (result == null || result.getResultCode() != android.app.Activity.RESULT_OK ||
            result.getData() == null) {
            JSObject canceled = new JSObject();
            canceled.put("canceled", true);
            call.resolve(canceled);
            return;
        }

        Uri soundUri = result.getData().getParcelableExtra(
            RingtoneManager.EXTRA_RINGTONE_PICKED_URI
        );
        if (soundUri == null) {
            soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        }
        if (soundUri == null) {
            call.reject("طµط¯ط§غŒ ظ¾غŒط´â€Œظپط±ط¶ ظ‡ط´ط¯ط§ط± ط¯ط± ع¯ظˆط´غŒ ط¯ط± ط¯ط³طھط±ط³ ظ†غŒط³طھ.");
            return;
        }

        try {
            int grantFlags = result.getData().getFlags() &
                (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            if ((grantFlags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0 &&
                (grantFlags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
                try {
                    getContext().getContentResolver().takePersistableUriPermission(
                        soundUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );
                } catch (Exception ignored) {
                    // Some ringtone providers do not grant persistable URI permissions.
                }
            }

            Ringtone ringtone = RingtoneManager.getRingtone(getContext(), soundUri);
            String soundTitle = ringtone == null
                ? "طµط¯ط§غŒ ط§ظ†طھط®ط§ط¨â€Œط´ط¯ظ‡ ط§ط² ع¯ظˆط´غŒ"
                : ringtone.getTitle(getContext());

            getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("sound_uri", soundUri.toString())
                .apply();

            JSObject response = new JSObject();
            response.put("soundUri", soundUri.toString());
            response.put("title", soundTitle);
            call.resolve(response);
        } catch (Exception e) {
            call.reject("ط°ط®غŒط±ظ‡ طµط¯ط§غŒ ط§ظ†طھط®ط§ط¨â€Œط´ط¯ظ‡ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void schedule(PluginCall call) {
        JSArray reminders = call.getArray("reminders");
        if (reminders == null) {
            call.reject("ظپظ‡ط±ط³طھ غŒط§ط¯ط¢ظˆط±غŒâ€Œظ‡ط§ ط§ط±ط³ط§ظ„ ظ†ط´ط¯ظ‡ ط§ط³طھ.");
            return;
        }

        try {
            Context context = getContext();
            android.content.SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            );
            AlarmManager alarmManager = (AlarmManager) context
                .getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) {
                throw new Exception("ط³ط±ظˆغŒط³ ظ‡ط´ط¯ط§ط± ط§ظ†ط¯ط±ظˆغŒط¯ ط¯ط± ط¯ط³طھط±ط³ ظ†غŒط³طھ.");
            }

            // Cancel previously scheduled reminders and remove only their data.
            // The selected sound_uri is deliberately preserved.
            android.content.SharedPreferences.Editor editor = prefs.edit();
            for (String key : prefs.getAll().keySet()) {
                if (!key.endsWith(".at")) continue;

                String oldId = key.substring(0, key.length() - 3);
                Intent oldIntent = new Intent(context, ReminderAlarmReceiver.class)
                    .setAction(ACTION_REMINDER)
                    .setData(Uri.parse("family-reminder://" + Uri.encode(oldId)));

                int oldFlags = PendingIntent.FLAG_NO_CREATE;
                if (Build.VERSION.SDK_INT >= 23) oldFlags |= PendingIntent.FLAG_IMMUTABLE;

                PendingIntent oldPendingIntent = PendingIntent.getBroadcast(
                    context,
                    oldId.hashCode(),
                    oldIntent,
                    oldFlags
                );
                if (oldPendingIntent != null) {
                    alarmManager.cancel(oldPendingIntent);
                    oldPendingIntent.cancel();
                }

                editor.remove(oldId + ".at");
                editor.remove(oldId + ".title");
                editor.remove(oldId + ".body");
                editor.remove(oldId + ".sound");
            }

            String selectedSound = prefs.getString("sound_uri", "");

            for (int i = 0; i < reminders.length(); i++) {
                JSONObject reminder = reminders.getJSONObject(i);
                String id = reminder.optString("id", "");
                long at = reminder.optLong("at", 0L);

                if (id.isEmpty() || at <= System.currentTimeMillis()) continue;

                String title = reminder.optString("title", "غŒط§ط¯ط¢ظˆط±غŒ ط­ط³ط§ط¨ ط®ط§ظ†ظˆط§ط¯ظ‡");
                String body = reminder.optString("body", "ط²ظ…ط§ظ† غŒط§ط¯ط¯ط§ط´طھ ظپط±ط§ ط±ط³غŒط¯ظ‡ ط§ط³طھ");
                String soundUri = reminder.optString("soundUri", selectedSound);

                editor.putLong(id + ".at", at)
                    .putString(id + ".title", title)
                    .putString(id + ".body", body)
                    .putString(id + ".sound", soundUri);

                Intent intent = new Intent(context, ReminderAlarmReceiver.class)
                    .setAction(ACTION_REMINDER)
                    .setData(Uri.parse("family-reminder://" + Uri.encode(id)));
                intent.putExtra("id", id);
                intent.putExtra("title", title);
                intent.putExtra("body", body);
                intent.putExtra("soundUri", soundUri);

                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;

                PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    id.hashCode(),
                    intent,
                    flags
                );

                if (Build.VERSION.SDK_INT >= 31 && !alarmManager.canScheduleExactAlarms()) {
                    editor.apply();
                    call.reject("ط§ط¬ط§ط²ظ‡ ظ‡ط´ط¯ط§ط± ط¯ظ‚غŒظ‚ ط§ظ†ط¯ط±ظˆغŒط¯ ظپط¹ط§ظ„ ظ†غŒط³طھط› ع¯ط²غŒظ†ظ‡ ط§ط¬ط§ط²ظ‡ ط²ظ†ع¯ ط¯ظ‚غŒظ‚ ط±ط§ ظپط¹ط§ظ„ ع©ظ†غŒط¯.");
                    return;
                }

                if (Build.VERSION.SDK_INT >= 23) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        at,
                        pendingIntent
                    );
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, at, pendingIntent);
                }
            }

            editor.apply();
            call.resolve();
        } catch (Exception e) {
            call.reject("طھظ†ط¸غŒظ… ط²ظ†ع¯ غŒط§ط¯ط¢ظˆط±غŒ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e);
        }
    }
}
