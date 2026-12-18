import { registerPlugin } from '@capacitor/core';

// Must match @CapacitorPlugin(name = "BackupSaver") in Java.
window.BackupSaver = registerPlugin('BackupSaver');
// Methods: saveFile, exitApp, selectAutoBackupFolder, saveAutoBackup.
