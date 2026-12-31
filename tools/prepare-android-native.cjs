const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const pkg = 'ir/hesabkhanevade/app';
const sourceDir = path.join(__dirname, 'android');
const javaDir = path.join(root, 'android', 'app', 'src', 'main', 'java', pkg);
const manifestPath = path.join(root, 'android', 'app', 'src', 'main', 'AndroidManifest.xml');

if (!fs.existsSync(manifestPath)) {
  throw new Error('AndroidManifest.xml not found. Run this script after creating the Android platform with npx cap add android.');
}

// Copy every native Java component used by the Capacitor app.
const javaFiles = [
  'BackupSaverPlugin.java',
  'ReminderAlarmPlugin.java',
  'ReminderAlarmReceiver.java',
  'ReminderAlarmService.java',
  'ReminderActivity.java'
];
fs.mkdirSync(javaDir, { recursive: true });
for (const file of javaFiles) {
  const source = path.join(sourceDir, file);
  if (!fs.existsSync(source)) throw new Error(`Required Android source file is missing: ${source}`);
  fs.copyFileSync(source, path.join(javaDir, file));
}

const main = `package ir.hesabkhanevade.app;\n\nimport android.os.Bundle;\nimport com.getcapacitor.BridgeActivity;\n\npublic class MainActivity extends BridgeActivity {\n  @Override\n  public void onCreate(Bundle savedInstanceState) {\n    registerPlugin(BackupSaverPlugin.class);\n    registerPlugin(ReminderAlarmPlugin.class);\n    super.onCreate(savedInstanceState);\n  }\n}\n`;
fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), main);

let manifest = fs.readFileSync(manifestPath, 'utf8');
const permissions = [
  'android.permission.RECEIVE_BOOT_COMPLETED',
  'android.permission.SCHEDULE_EXACT_ALARM',
  'android.permission.POST_NOTIFICATIONS',
  'android.permission.USE_FULL_SCREEN_INTENT',
  'android.permission.FOREGROUND_SERVICE',
  'android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK',
  'android.permission.WAKE_LOCK'
];
for (const permission of permissions) {
  const escaped = permission.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  if (!new RegExp(`android:name\\s*=\\s*[\"']${escaped}[\"']`).test(manifest)) {
    manifest = manifest.replace(/<application\b/, `    <uses-permission android:name="${permission}" />\n    <application`);
  }
}

const receiver = `        <receiver android:name=".ReminderAlarmReceiver" android:enabled="true" android:exported="false">\n            <intent-filter>\n                <action android:name="android.intent.action.BOOT_COMPLETED" />\n            </intent-filter>\n            <intent-filter>\n                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />\n            </intent-filter>\n        </receiver>`;
const service = `        <service android:name=".ReminderAlarmService" android:enabled="true" android:exported="false" android:foregroundServiceType="mediaPlayback" />`;
const activity = `        <activity android:name=".ReminderActivity" android:enabled="true" android:exported="false" android:excludeFromRecents="true" android:showWhenLocked="true" android:turnScreenOn="true" android:launchMode="singleTop" />`;
const fileProvider = `        <provider android:name="androidx.core.content.FileProvider" android:authorities="\${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true"><meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/file_paths" /></provider>`;

if (!manifest.includes('android:name=".ReminderAlarmReceiver"')) {
  manifest = manifest.replace('</application>', `${receiver}\n        </application>`);
}
if (!manifest.includes('android:name=".ReminderAlarmService"')) {
  manifest = manifest.replace('</application>', `${service}\n    </application>`);
}
if (!manifest.includes('android:name=".ReminderActivity"')) {
  manifest = manifest.replace('</application>', `${activity}\n    </application>`);
}
if (!manifest.includes('androidx.core.content.FileProvider')) {
  manifest = manifest.replace('</application>', `${fileProvider}\n    </application>`);
}
if (!manifest.includes('</application>')) throw new Error('Could not locate </application> in AndroidManifest.xml.');
fs.writeFileSync(manifestPath, manifest);

// Install FileProvider path policy required for safe file sharing.
const resDir = path.join(root, 'android', 'app', 'src', 'main', 'res');
const xmlDir = path.join(resDir, 'xml');
fs.mkdirSync(xmlDir, { recursive: true });
fs.copyFileSync(path.join(sourceDir, 'file_paths.xml'), path.join(xmlDir, 'file_paths.xml'));

// Apply the app launcher artwork to generated Android resources.
for (const density of ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']) {
  const mipmapDir = path.join(resDir, `mipmap-${density}`);
  fs.mkdirSync(mipmapDir, { recursive: true });
  const sourceIcon = path.join(sourceDir, 'launcher-icons', `ic_launcher-${density}.png`);
  if (fs.existsSync(sourceIcon)) {
    for (const targetName of ['ic_launcher.png', 'ic_launcher_round.png']) {
      fs.copyFileSync(sourceIcon, path.join(mipmapDir, targetName));
    }
  }
}

console.log('Android native plugins, reminder activity, manifest entries, and launcher icons installed.');
