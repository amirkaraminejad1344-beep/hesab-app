const fs = require('fs');
const path = require('path');
const gradlePath = path.join(__dirname, '..', 'android', 'app', 'build.gradle');
const required = ['ANDROID_KEYSTORE_PASSWORD', 'ANDROID_KEY_ALIAS', 'ANDROID_KEY_PASSWORD'];
for (const name of required) if (!process.env[name]) throw new Error(`Missing required signing environment variable: ${name}`);
if (!fs.existsSync(gradlePath)) throw new Error('android/app/build.gradle not found; run after npx cap sync android.');
let gradle = fs.readFileSync(gradlePath, 'utf8');
if (gradle.includes('HF_STABLE_RELEASE_SIGNING')) {
  console.log('Stable Android signing is already configured.');
  process.exit(0);
}
const block = `\n// HF_STABLE_RELEASE_SIGNING: keep the keystore outside the repository and supply it via GitHub Actions secrets.\nandroid {\n    signingConfigs {\n        release {\n            storeFile file('release-key.jks')\n            storePassword System.getenv('ANDROID_KEYSTORE_PASSWORD')\n            keyAlias System.getenv('ANDROID_KEY_ALIAS')\n            keyPassword System.getenv('ANDROID_KEY_PASSWORD')\n        }\n    }\n    buildTypes {\n        release {\n            signingConfig signingConfigs.release\n        }\n    }\n}\n`;
fs.appendFileSync(gradlePath, block);
console.log('Stable Android release signing configured from environment variables.');
