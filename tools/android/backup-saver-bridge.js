import { registerPlugin } from '@capacitor/core';

// Must match @CapacitorPlugin(name = "BackupSaver") in Java.
window.BackupSaver = registerPlugin('BackupSaver');
// Methods: saveFile, exitApp, selectAutoBackupFolder, saveAutoBackup.

// Native exact reminder alarms survive the app being closed and are restored after reboot.
window.ReminderAlarm = registerPlugin('ReminderAlarm');
