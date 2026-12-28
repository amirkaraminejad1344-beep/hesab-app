
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const pkg = 'ir/hesabkhanevade/app';
const javaDir = path.join(root, 'android', 'app', 'src', 'main', 'java', pkg);

fs.mkdirSync(javaDir, { recursive: true });

const nativeFiles = [
  'BackupSaverPlugin.java',
  'ReminderAlarmPlugin.java',
  'ReminderAlarmReceiver.java',
  'ReminderAlarmService.java',
  'ReminderActivity.java'
];

for (const file of nativeFiles) {
  const source = path.join(__dirname, 'android', file);
  if (!fs.existsSync(source)) {
    throw new Error('Android source file missing: ' + file);
  }
  fs.copyFileSync(source, path.join(javaDir, file));
}

const main = `package ir.hesabkhanevade.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  @Override
  public void onCreate(Bundle savedInstanceState) {
    registerPlugin(BackupSaverPlugin.class);
    registerPlugin(ReminderAlarmPlugin.class);
    super.onCreate(savedInstanceState);
  }
}
`;

fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), main);

const manifestPath = path.join(
  root, 'android', 'app', 'src', 'main', 'AndroidManifest.xml'
);

if (!fs.existsSync(manifestPath)) {
  throw new Error('AndroidManifest.xml not found');
}

let manifest = fs.readFileSync(manifestPath, 'utf8');

const permissions = [
  'android.permission.RECEIVE_BOOT_COMPLETED',
  'android.permission.SCHEDULE_EXACT_ALARM',
  'android.permission.POST_NOTIFICATIONS',
  'android.permission.FOREGROUND_SERVICE',
  'android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK',
  'android.permission.WAKE_LOCK',
  'android.permission.USE_FULL_SCREEN_INTENT'
];

for (const permission of permissions) {
  if (!manifest.includes(permission)) {
    manifest = manifest.replace(
      '<application',
      `<uses-permission android:name="${permission}" />\n    <application`
    );
  }
}

if (!manifest.includes('.ReminderAlarmReceiver')) {
  manifest = manifest.replace(
    '</application>',
    `
        <receiver
            android:name=".ReminderAlarmReceiver"
            android:enabled="true"
            android:exported="false">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
            </intent-filter>
        </receiver>
        <service
            android:name=".ReminderAlarmService"
            android:enabled="true"
            android:exported="false"
            android:foregroundServiceType="mediaPlayback" />
        <activity
            android:name=".ReminderActivity"
            android:exported="false"
            android:showWhenLocked="true"
            android:turnScreenOn="true"
            android:launchMode="singleTop" />
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${'${applicationId}'}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>`
  );
}

fs.writeFileSync(manifestPath, manifest);

const sourcePaths = path.join(__dirname, 'android', 'file_paths.xml');
const resourceDir = path.join(
  root, 'android', 'app', 'src', 'main', 'res', 'xml'
);

if (!fs.existsSync(sourcePaths)) {
  throw new Error('tools/android/file_paths.xml is missing');
}

fs.mkdirSync(resourceDir, { recursive: true });
fs.copyFileSync(sourcePaths, path.join(resourceDir, 'file_paths.xml'));

const resDir = path.join(root, 'android', 'app', 'src', 'main', 'res');

for (const density of ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']) {
  const mipmapDir = path.join(resDir, `mipmap-${density}`);
  fs.mkdirSync(mipmapDir, { recursive: true });

  const sourceIcon = path.join(
    __dirname, 'android', 'launcher-icons',
    `ic_launcher-${density}.png`
  );

  if (fs.existsSync(sourceIcon)) {
    for (const name of [
      'ic_launcher.png',
      'ic_launcher_round.png',
      'ic_launcher_foreground.png'
    ]) {
      fs.copyFileSync(sourceIcon, path.join(mipmapDir, name));
    }
  }
}

console.log('Android native plugins, reminder activity and FileProvider prepared.');
