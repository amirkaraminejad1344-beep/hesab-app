const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..');
const pkg = 'ir/hesabkhanevade/app';
const javaDir = path.join(root, 'android', 'app', 'src', 'main', 'java', pkg);
fs.mkdirSync(javaDir, { recursive: true });
fs.copyFileSync(path.join(__dirname, 'android', 'BackupSaverPlugin.java'), path.join(javaDir, 'BackupSaverPlugin.java'));
for (const file of ['ReminderAlarmPlugin.java','ReminderAlarmReceiver.java','ReminderAlarmService.java']) fs.copyFileSync(path.join(__dirname, 'android', file), path.join(javaDir, file));
const main = `package ir.hesabkhanevade.app;\n\nimport android.os.Bundle;\nimport com.getcapacitor.BridgeActivity;\n\npublic class MainActivity extends BridgeActivity {\n  @Override\n  public void onCreate(Bundle savedInstanceState) {\n    registerPlugin(BackupSaverPlugin.class);
    registerPlugin(ReminderAlarmPlugin.class);\n    super.onCreate(savedInstanceState);\n  }\n}\n`;
fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), main);
console.log('Android BackupSaver and ReminderAlarm native bridges installed.');

// Declare exact alarms, notification foreground service, and reboot restoration.
const manifestPath = path.join(root, 'android', 'app', 'src', 'main', 'AndroidManifest.xml');
if (fs.existsSync(manifestPath)) {
  let manifest = fs.readFileSync(manifestPath, 'utf8');
  const perms = ['android.permission.RECEIVE_BOOT_COMPLETED','android.permission.SCHEDULE_EXACT_ALARM','android.permission.POST_NOTIFICATIONS','android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK','android.permission.WAKE_LOCK'];
  for (const perm of perms) if (!manifest.includes('android:name=\"' + perm + '\"')) manifest = manifest.replace('<application', '<uses-permission android:name=\"' + perm + '\" />\n    <application');
  const components = `\n        <receiver android:name=\".ReminderAlarmReceiver\" android:enabled=\"true\" android:exported=\"false\">\n            <intent-filter><action android:name=\"android.intent.action.BOOT_COMPLETED\" /></intent-filter>\n            <intent-filter><action android:name=\"android.intent.action.MY_PACKAGE_REPLACED\" /></intent-filter>\n        </receiver>\n        <service android:name=\".ReminderAlarmService\" android:enabled=\"true\" android:exported=\"false\" android:foregroundServiceType=\"mediaPlayback\" />\n    `;
  if (!manifest.includes('.ReminderAlarmReceiver')) manifest = manifest.replace('</application>', components + '</application>');
  fs.writeFileSync(manifestPath, manifest);
} else { throw new Error('AndroidManifest.xml not found; run after npx cap add android'); }

// Apply the same house-and-money-bag launcher artwork to generated Android resources.
const resDir = path.join(root, 'android', 'app', 'src', 'main', 'res');
for (const density of ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']) {
  const mipmapDir = path.join(resDir, `mipmap-${density}`);
  fs.mkdirSync(mipmapDir, { recursive: true });
  const sourceIcon = path.join(__dirname, 'android', 'launcher-icons', `ic_launcher-${density}.png`);
  for (const targetName of ['ic_launcher.png', 'ic_launcher_round.png', 'ic_launcher_foreground.png']) {
    if (fs.existsSync(sourceIcon)) {
      fs.copyFileSync(sourceIcon, path.join(mipmapDir, targetName));
    }
  }
}
console.log('Android launcher icons updated.');
