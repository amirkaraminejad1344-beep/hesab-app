const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..');
const pkg = 'ir/hesabkhanevade/app';
const javaDir = path.join(root, 'android', 'app', 'src', 'main', 'java', pkg);
fs.mkdirSync(javaDir, { recursive: true });
fs.copyFileSync(path.join(__dirname, 'android', 'BackupSaverPlugin.java'), path.join(javaDir, 'BackupSaverPlugin.java'));
const appGradle = path.join(root, 'android', 'app', 'build.gradle');
if (fs.existsSync(appGradle)) {
  let gradle = fs.readFileSync(appGradle, 'utf8');
  if (!gradle.includes('androidx.documentfile:documentfile')) {
    gradle = gradle.replace(/dependencies\s*\{/, match => match + String.fromCharCode(10) + "    implementation 'androidx.documentfile:documentfile:1.0.1'" + String.fromCharCode(10));
    fs.writeFileSync(appGradle, gradle);
  }
}
const main = `package ir.hesabkhanevade.app;\n\nimport android.os.Bundle;\nimport com.getcapacitor.BridgeActivity;\n\npublic class MainActivity extends BridgeActivity {\n  @Override\n  public void onCreate(Bundle savedInstanceState) {\n    registerPlugin(BackupSaverPlugin.class);\n    super.onCreate(savedInstanceState);\n  }\n}\n`;
fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), main);
console.log('Android BackupSaver native bridge installed.');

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
