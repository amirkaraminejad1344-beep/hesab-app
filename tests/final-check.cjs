const fs = require('fs');
const path = require('path');
const vm = require('vm');
const nodeCrypto = require('crypto');
const html = fs.readFileSync(path.join(__dirname, '../web/index.html'), 'utf8');
const rootHtml = fs.readFileSync(path.join(__dirname, '../index.html'), 'utf8');
if (rootHtml !== html) throw new Error('Root PWA index.html must match packaged web/index.html');
const scripts = [...html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script\s*>/gi)].map(x => x[1]).filter(x => x.trim());
if (!scripts.length) throw new Error('No inline JavaScript found');
for (const [i, code] of scripts.entries()) new vm.Script(code, { filename: `inline-script-${i}.js` });
const ids = [...html.matchAll(/\bid=["']([^"']+)["']/g)].map(x => x[1]);
const duplicates = [...new Set(ids.filter((x, i) => ids.indexOf(x) !== i))];
if (duplicates.length) throw new Error('Duplicate HTML IDs: ' + duplicates.join(', '));
const all = scripts.join('\n');
const required = [
  ['90-day trial', 'const GUEST_DAYS = 90'],
  ['signed-license verification', 'async function verifySignedLicense(doc)'],
  ['owner/buyer signature check', 'crypto.subtle.verify'],
  ['encrypted backup', 'async function encryptData(data, password)'],
  ['encrypted restore', 'async function decryptData(combined, password)'],
  ['document archive', 'DOCDB_NAME'],
  ['IndexedDB accounting store', 'IDB_NAME']
];
for (const [label, needle] of required) if (!all.includes(needle)) throw new Error('Missing ' + label);
if (html.includes('MOHAMMAD-FAMILY-MASTER')) throw new Error('Exposed hard-coded master code remains');
if (html.includes('برآورد و برنامه‌ریزی هزینه‌ها') || html.includes('پرداخت بانکی')) throw new Error('A retired feature appears to remain');
if (!html.includes('dir="rtl"')) throw new Error('Persian RTL direction missing');
const manifest = JSON.parse(fs.readFileSync(path.join(__dirname, '../web/manifest.json'), 'utf8'));
if (manifest.display !== 'standalone' || !manifest.icons.some(x => x.sizes === '192x192') || !manifest.icons.some(x => x.sizes === '512x512')) throw new Error('PWA manifest or icons incomplete');
const desktopMain = fs.readFileSync(path.join(__dirname, '../desktop/main.cjs'), 'utf8');
const desktopPreload = fs.readFileSync(path.join(__dirname, '../desktop/preload.cjs'), 'utf8');
new vm.Script(desktopMain, { filename: 'desktop/main.cjs' });
new vm.Script(desktopPreload, { filename: 'desktop/preload.cjs' });
if (!desktopMain.includes("dialog.showSaveDialog") || !desktopMain.includes("ipcMain.handle('app:quit'") || !desktopPreload.includes("backup:save")) throw new Error('Desktop save dialog bridge incomplete');
if (!html.includes('saveBackupBlob') || !html.includes('برنامه باز می‌ماند')) throw new Error('Safe backup-before-exit flow missing');
if (!html.includes('backup-saver-bridge.js') || !html.includes("callAndroidBackupPlugin('saveFile'") || !html.includes("callAndroidBackupPlugin('exitApp'")) throw new Error('Android JavaScript-to-native plugin bridge missing');
// Regression guards for the user-requested fixes. These are structural checks;
// real interaction testing is still required on Android and each Windows version.
const section = (start, end) => html.slice(html.indexOf(start), html.indexOf(end, html.indexOf(start) + start.length));
const lowStockPrint = section('function printLowStock(){', '// ============ نمایش/بستن لیست کالاها');
if (lowStockPrint.includes('setTimeout(()=>{window.print();')) throw new Error('Shopping list must not open the print dialog automatically');
if (!lowStockPrint.includes('onclick="window.print()"')) throw new Error('Shopping list must expose an explicit print command');
if (!html.includes("on('quickStockBtn','click', openQuickStock)") || !html.includes("on('qsOkBtn','click', confirmQuickStock)")) throw new Error('Quick stock controls are not connected');
if (!html.includes('findStoreItemByCategory(cat, subcat)') || !html.includes("siName = (subcat||'').trim()")) throw new Error('Purchase-to-stock item name must come from the selected subcategory');
if (!html.includes('data-doc-edit=') || !html.includes('data-doc-delete=') || !html.includes('async function editDocOpen(')) throw new Error('Document edit/delete controls are missing');
if (!html.includes('async function saveEditItemMove()') || !html.includes('function renderEditItemHistory(')) throw new Error('Stock movement/history controls are missing from item editor');
if (!html.includes('async function checkNoteReminders()') || !html.includes("on('enableNoteNotificationsBtn','click', enableNoteNotifications)")) throw new Error('Foreground note reminder controls are missing');
if (!html.includes("if(linked){ toast('این حساب دارای تراکنش است")) throw new Error('Account deletion must preserve linked financial transactions');
if (!html.includes("if(linked){ toast('این شخص سابقه تراکنش مالی دارد")) throw new Error('Party deletion must preserve linked financial transactions');
if (html.includes("DB.data.trans = DB.data.trans.filter(t => t.acct !== id)")) throw new Error('Account deletion still destroys linked transactions');
const workflow = fs.readFileSync(path.join(__dirname, '../.github/workflows/build.yml'), 'utf8');
if (!workflow.includes('windows-win7:') || !workflow.includes('windows-modern:') || !workflow.includes('electron@latest')) throw new Error('Separate Windows 7 and Windows 10/11 build jobs are missing');
const androidPluginSource = fs.readFileSync(path.join(__dirname, '../tools/android/BackupSaverPlugin.java'), 'utf8');
for (const method of ['chooseAutoBackupFolder', 'getAutoBackupFolder', 'saveAutoBackup', 'ACTION_OPEN_DOCUMENT_TREE', 'takePersistableUriPermission']) {
  if (!androidPluginSource.includes(method)) throw new Error('Android persistent auto-backup folder support missing: ' + method);
}
const desktopMainSource = fs.readFileSync(path.join(__dirname, '../desktop/main.cjs'), 'utf8');
for (const channel of ['backup:auto-folder:get', 'backup:auto-folder:choose', 'backup:auto-save']) {
  if (!desktopMainSource.includes(channel)) throw new Error('Desktop auto-backup folder support missing: ' + channel);
}
if (!html.includes("callAndroidBackupPlugin('chooseAutoBackupFolder'") || !html.includes("callAndroidBackupPlugin('saveAutoBackup'")) throw new Error('Android auto-backup folder calls missing from UI');
if (!html.includes('chooseAutoBackupFolder()') || !html.includes('saveAutoBackup({name')) throw new Error('Desktop auto-backup folder calls missing from UI');


const bridgeSource = fs.readFileSync(path.join(__dirname, '../tools/android/backup-saver-bridge.js'), 'utf8');
if (!bridgeSource.includes("registerPlugin('BackupSaver')")) throw new Error('Capacitor JavaScript plugin registration missing');
if (fs.existsSync(path.join(__dirname, '../web/backup-saver-bridge.js'))) { const builtBridge = fs.readFileSync(path.join(__dirname, '../web/backup-saver-bridge.js'), 'utf8'); if (!builtBridge.includes('BackupSaver')) throw new Error('Built Capacitor JavaScript bridge is invalid'); }
if (!html.includes('if(saved){') || !html.includes('محل ذخیره را دوباره انتخاب کنید')) throw new Error('Backup dialog must remain open until save is confirmed');
const androidPlugin = fs.readFileSync(path.join(__dirname, '../tools/android/BackupSaverPlugin.java'), 'utf8');
if (!androidPlugin.includes('ACTION_CREATE_DOCUMENT') || !androidPlugin.includes('openOutputStream') || !androidPlugin.includes('exitApp') || !androidPlugin.includes('bytesWritten')) throw new Error('Android native save dialog bridge incomplete');
if (!androidPlugin.includes('finishAndRemoveTask')) throw new Error('Android native task exit behavior missing');
const androidPrep = fs.readFileSync(path.join(__dirname, '../tools/prepare-android-native.cjs'), 'utf8');
if (!androidPrep.includes('registerPlugin(BackupSaverPlugin.class)')) throw new Error('Android native plugin registration missing');
const sw = fs.readFileSync(path.join(__dirname, '../web/sw.js'), 'utf8');
if (fs.readFileSync(path.join(__dirname, '../sw.js'), 'utf8') !== sw) throw new Error('Root PWA service worker must match packaged web/sw.js');
new vm.Script(sw, { filename: 'sw.js' });
if (!fs.existsSync(path.join(__dirname, '../web/icon-192.png')) || !fs.existsSync(path.join(__dirname, '../web/icon-512.png'))) throw new Error('App icons missing');
async function cryptographicChecks() {
  const crypto = nodeCrypto.webcrypto;
  const keypair = nodeCrypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
  const pub = keypair.publicKey.export({ format: 'jwk' });
  const start = html.indexOf('const LICENSE_KEY =');
  const end = html.indexOf('\nasync function isLicenseValid', start);
  if (start < 0 || end < 0) throw new Error('License verification section not found');
  let licenseCode = html.slice(start, end);
  licenseCode = licenseCode.replace(/const LICENSE_PUBLIC_KEY = \{[^}]+\};/, `const LICENSE_PUBLIC_KEY = ${JSON.stringify({kty:pub.kty,crv:pub.crv,x:pub.x,y:pub.y,ext:true})};`);
  const licenseCtx = { crypto, TextEncoder, Uint8Array, atob, console, Date, JSON, Number, String, RegExp,
    normPhone: value => String(value).replace(/[^0-9]/g, '') };
  vm.createContext(licenseCtx);
  vm.runInContext(licenseCode, licenseCtx);
  const payload = {app:'hesab-family',v:1,type:'buyer',phone:'09123456789',issuedAt:Date.now(),expiresAt:null,licenseId:'test-license'};
  const canonical = JSON.stringify({app:payload.app,v:payload.v,type:payload.type,phone:payload.phone,issuedAt:payload.issuedAt,expiresAt:payload.expiresAt,licenseId:payload.licenseId});
  const signature = nodeCrypto.sign('sha256', Buffer.from(canonical), {key:keypair.privateKey,dsaEncoding:'ieee-p1363'}).toString('base64');
  const signed = {payload,signature};
  if (!(await licenseCtx.verifySignedLicense(signed))) throw new Error('Valid signed license rejected');
  const changed = {payload:{...payload,phone:'09111111111'},signature};
  if (await licenseCtx.verifySignedLicense(changed)) throw new Error('Tampered license accepted');

  const a = html.indexOf('async function deriveKey(password, salt)');
  const b = html.indexOf('\nasync function gzipCompress', a);
  if (a < 0 || b < 0) throw new Error('Backup encryption functions not found');
  const backupCtx = {crypto, TextEncoder, Uint8Array, Error};
  vm.createContext(backupCtx);
  vm.runInContext(html.slice(a,b), backupCtx);
  const original = new TextEncoder().encode('family-accounting-backup-integrity');
  const encrypted = await backupCtx.encryptData(original, 'test-password-strong');
  const restored = await backupCtx.decryptData(encrypted, 'test-password-strong');
  if (Buffer.from(restored).compare(Buffer.from(original)) !== 0) throw new Error('Encrypted backup roundtrip failed');
  let wrongPasswordRejected = false;
  try { await backupCtx.decryptData(encrypted, 'wrong-password'); } catch (_) { wrongPasswordRejected = true; }
  if (!wrongPasswordRejected) throw new Error('Wrong backup password accepted');
}

cryptographicChecks().then(() => {
  console.log(JSON.stringify({ result: 'PASS', inlineScripts: scripts.length, uniqueHtmlIds: ids.length, duplicateIds: 0, trialDays: 90, signedLicenseVerification: 'pass (valid accepted, tampered rejected)', encryptedBackup: 'pass (AES-GCM/PBKDF2 roundtrip; wrong password rejected)', documentArchive: 'present', rtl: true, manifest: 'valid', serviceWorker: 'syntax valid' }, null, 2));
}).catch(error => { console.error(error); process.exit(1); });
