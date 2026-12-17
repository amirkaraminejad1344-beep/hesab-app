import { registerPlugin } from '@capacitor/core';

// Must match @CapacitorPlugin(name = "BackupSaver") in Java.
window.BackupSaver = registerPlugin('BackupSaver');
