const fs = require('fs');
const os = require('os');
const childProcess = require('child_process');
const path = require('path');
const vm = require('vm');
const nodeCrypto = require('crypto');
const html = fs.readFileSync(path.join(__dirname, '../web/index.html'), 'utf8');
if (fs.readFileSync(path.join(__dirname, '../index.html'), 'utf8') !== html) throw new Error('Root and web entrypoints are out of sync');
// Party management regression guards for the 5.1.6 first-stage correction.
for (const marker of [
  'function normalizePartyName(value)',
  'function findPartyByName(name, exceptId)',
  'async function savePartyName(id, proposedName)',
  'نام و نام خانوادگی طرف‌حساب',
  'title=\"ویرایش نام و نام خانوادگی\"',
  'طرف‌حساب جدید:'
]) if (!html.includes(marker)) throw new Error('Party management regression: missing ' + marker);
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
// Regression guards for the requested workflow fixes.
if (!html.includes("on('quickStockBtn','click', openQuickStock)")) throw new Error('Add-stock button is not connected');
if (!html.includes('این دسته در سوابق تراکنش یا انبار استفاده شده است')) throw new Error('Category deletion can orphan historical records');
if (!html.includes('این حساب دارای تراکنش است')) throw new Error('Account deletion can discard transactions');
if (!html.includes('این شخص دارای سوابق مالی یا مانده حساب است')) throw new Error('Party deletion can orphan financial records');
if (!html.includes('data-doc-edit=') || !html.includes('data-doc-delete=')) throw new Error('Document edit/delete controls missing');
if (!html.includes('id="eiAddStockBtn"') || !html.includes('id="eiLogBtn"')) throw new Error('Inventory operations are not available from item edit');
if (!html.includes('id="calendarBg"') || !html.includes('#calendarBg{z-index:360}')) throw new Error('Calendar overlay priority missing');
if (!html.includes('نام کالا از دسته اصلی انتخاب‌شده گرفته می‌شود') || !all.includes("siName = (cat || '').trim()")) throw new Error('Category-based stock naming missing');
if (!all.includes('واحد این کالا با واحد موجودی قبلی یکسان نیست')) throw new Error('Stock unit consistency check missing');
if (!html.includes('quickDocCatBtn') || !html.includes('quickDocOwnerBtn') || !html.includes('quickDocSubcatBtn')) throw new Error('Quick document metadata creation missing');
if (html.includes('id="docName"')) throw new Error('Redundant document name field remains');
if (!html.includes('انصراف و بازگشت')) throw new Error('Shopping list cancel control missing');
if (!all.includes('function printTransaction(id)') || !all.includes('async function shareTransaction(id)') || !all.includes('async function saveTransaction(id)')) throw new Error('Transaction print/share/save actions missing');
if (!all.includes('function buildReceiptPngBlob(x)') || !all.includes('async function shareCurrentReceipt()') || !all.includes('async function saveCurrentReceipt()') || !html.includes('id="receiptShareBtn"') || !html.includes('id="receiptSaveBtn"') || !html.includes('id="receiptCloseBtn"')) throw new Error('Transaction receipt share/gallery/close actions missing');
if (html.includes('id="receiptPrintBtn"') || html.includes('id="receiptArchiveBtn"')) throw new Error('Receipt must not expose print or document-archive actions');
if (html.includes('id="docViewPrintBtn"') || html.includes('id="docViewDeleteBtn"') || !html.includes('id="docViewShareBtn"') || !html.includes('id="docViewSaveBtn"') || !html.includes('id="docViewCloseActionBtn"')) throw new Error('Document viewer must expose share/save/close only; deletion belongs in archive list');
if (!all.includes('function normalizeBackupPayload(input)') || !all.includes('function validateBackupPayload(payload, fileName)')) throw new Error('Legacy backup normalization and integrity validation missing');
if (!all.includes('async function syncNativeReminders()') || !all.includes('requestExactAlarmPermission') || !all.includes('requestNotificationPermission')) throw new Error('Native background reminder scheduling is missing');
const lowPrintStart = all.indexOf('function printLowStock(){');
const lowPrintEnd = all.indexOf('// ============ نمایش/بستن لیست کالاها', lowPrintStart);
const lowPrintCode = all.slice(lowPrintStart, lowPrintEnd);
if (lowPrintCode.includes('setTimeout(()=>{window.print()')) throw new Error('Shopping list still opens print dialog automatically');
if (!lowPrintCode.includes('openPrintDocument(html')) throw new Error('Shopping list print preview actions are missing');

const transListStart = all.indexOf('function renderTrans(){');
const transListEnd = all.indexOf('// ============ رندر انبار', transListStart);
const transListCode = all.slice(transListStart, transListEnd);
if (!transListCode.includes('data-trans-share') || !transListCode.includes('data-trans-save') || !transListCode.includes('data-edit') || !transListCode.includes('data-del')) throw new Error('Registered transactions must retain share/save/edit/delete actions');
if (transListCode.includes('data-trans-print') || transListCode.includes('data-view-receipt')) throw new Error('Extra print/receipt actions remain in registered transaction list');
if (!html.includes('id="printInventoryBtn"') || !all.includes('function printInventory()') || !all.includes('openPrintDocument(doc,\'موجودی کامل انبار\')')) throw new Error('Full inventory print/PDF feature missing');
if (!all.includes('function openPrintDocument(documentHtml, title)') || !all.includes("sharePrintDocument(String(documentHtml||''),title)")) throw new Error('Print preview share/save/back controls are missing');
const receiptShareStart = all.indexOf('async function shareCurrentReceipt()');
const receiptShareEnd = all.indexOf('// ============ Share Target', receiptShareStart);
const receiptShareCode = all.slice(receiptShareStart, receiptShareEnd);
if (!receiptShareCode.includes('receiptBlob(r)') || receiptShareCode.includes('buildReceiptPngBlob(x)')) throw new Error('Transaction attachment share/save must use the selected attachment, not an accounting receipt');
if (!all.includes('backup attachment missing:') || !all.includes('پشتیبان‌گیری متوقف شد؛ فایل پیوست')) throw new Error('Backup must not silently omit missing document attachments');
if (!html.includes('💾 ذخیره PDF') || !html.includes('📤 اشتراک‌گذاری') || !html.includes('↩️ بازگشت')) throw new Error('Print preview toolbar is missing a required action');
if (!html.includes('id="dueNoteReminderBg"') || !all.includes('function showDueNoteReminder(note)') || !all.includes('showDueNoteReminder(n)')) throw new Error('Due note reminder window is missing');
if (!html.includes('async function addOrUpdateNote()') || !html.includes("toast('یادداشت حذف شد')")) throw new Error('Note save/delete persistence flow incomplete');
if (!html.includes('function startInlineNoteEdit(id)') || !html.includes('ذخیره همین یادداشت')) throw new Error('Independent inline note editing is missing');
if (!html.includes("on('etPartyId','change'") || !html.includes("on('tPartyId','change', async")) throw new Error('Adding a party from both transaction forms is incomplete');
if (!html.includes('Signed owner/buyer grants remain valid across app updates')) throw new Error('Permanent signed licenses are still tied to the app build number');
if (!html.includes('ownerLicenseCode') || !html.includes('decodeSignedLicenseCode')) throw new Error('Buyer license code entry is missing');
if (html.includes('<option value=\"en\">English</option>') || html.includes('const UI_EN =')) throw new Error('English interface must be disabled in the Persian-only release');
if (!html.includes("function applyLanguage(_lang,persist)") || !html.includes("document.documentElement.dir='rtl'") || !html.includes("DB.data.ui.lang='fa'")) throw new Error('Persian-only RTL language enforcement is missing');
if (!html.includes("applyLanguage('fa', false)")) throw new Error('Persian language is not enforced on startup');
if (!html.includes('chooseAutoBackupFolderBtn') || !html.includes('writeAutoBackup')) throw new Error('Automatic backup folder UI/desktop bridge missing');
const nativePlugin = fs.readFileSync(path.join(__dirname, '../tools/android/BackupSaverPlugin.java'), 'utf8');
if (!nativePlugin.includes('ACTION_OPEN_DOCUMENT_TREE') || !nativePlugin.includes('takePersistableUriPermission') || !nativePlugin.includes('saveAutoBackup')) throw new Error('Android persistent automatic-backup folder support missing');
if (!nativePlugin.includes('saveImageToGallery') || !nativePlugin.includes('MediaStore.Images.Media.RELATIVE_PATH') || !nativePlugin.includes('shareFile') || !nativePlugin.includes('FileProvider') || !nativePlugin.includes('shareText')) throw new Error('Android gallery save or native Sharesheet bridge missing');
if (!fs.readFileSync(path.join(__dirname, '../desktop/preload.cjs'), 'utf8').includes('chooseAutoBackupFolder') || !fs.readFileSync(path.join(__dirname, '../desktop/preload.cjs'), 'utf8').includes('writeAutoBackup')) throw new Error('Desktop automatic-backup folder bridge missing');

const repairScript = fs.readFileSync(path.join(__dirname, '../repair-license-key.cjs'), 'utf8');
new vm.Script(repairScript, { filename: 'repair-license-key.cjs' });
if (!repairScript.includes('crypto.createPublicKey') || !repairScript.includes('owner-private.pem') || repairScript.includes('BEGIN PRIVATE KEY')) throw new Error('Local license-key repair tool is unsafe or incomplete');
const signer = fs.readFileSync(path.join(__dirname, '../tools/license/issue-license.cjs'), 'utf8');
new vm.Script(signer, { filename: 'tools/license/issue-license.cjs' });
if (!signer.includes("type !== 'owner' && type !== 'buyer'") || !signer.includes('owner-private.pem') || signer.includes('BEGIN PRIVATE KEY')) throw new Error('Offline buyer/owner license signer is unsafe or incomplete');
if (!signer.includes("type !== 'owner' && type !== 'buyer'") || !fs.existsSync(path.join(__dirname, '../tools/license/README_FA.txt'))) throw new Error('Buyer license issuance workflow is incomplete');

const manifest = JSON.parse(fs.readFileSync(path.join(__dirname, '../web/manifest.json'), 'utf8'));
if (manifest.display !== 'standalone' || !manifest.icons.some(x => x.sizes === '192x192') || !manifest.icons.some(x => x.sizes === '512x512')) throw new Error('PWA manifest or icons incomplete');
const desktopMain = fs.readFileSync(path.join(__dirname, '../desktop/main.cjs'), 'utf8');
const desktopPreload = fs.readFileSync(path.join(__dirname, '../desktop/preload.cjs'), 'utf8');
new vm.Script(desktopMain, { filename: 'desktop/main.cjs' });
new vm.Script(desktopPreload, { filename: 'desktop/preload.cjs' });
if (!desktopMain.includes("dialog.showSaveDialog") || !desktopMain.includes("ipcMain.handle('app:quit'") || !desktopPreload.includes("backup:save")) throw new Error('Desktop save dialog bridge incomplete');
if (!html.includes('saveBackupBlob') || !html.includes('برنامه باز می‌ماند')) throw new Error('Safe backup-before-exit flow missing');
if (!html.includes('backup-saver-bridge.js') || !html.includes("callAndroidBackupPlugin('saveFile'") || !html.includes("callAndroidBackupPlugin('exitApp'")) throw new Error('Android JavaScript-to-native plugin bridge missing');
const bridgeSource = fs.readFileSync(path.join(__dirname, '../tools/android/backup-saver-bridge.js'), 'utf8');
if (!bridgeSource.includes("registerPlugin('BackupSaver')")) throw new Error('Capacitor JavaScript plugin registration missing');
if (!bridgeSource.includes("registerPlugin('ReminderAlarm')")) throw new Error('Capacitor reminder plugin registration missing');
for (const f of ['ReminderAlarmPlugin.java','ReminderAlarmReceiver.java','ReminderAlarmService.java']) if (!fs.existsSync(path.join(__dirname, '../tools/android', f))) throw new Error('Android background reminder component missing: '+f);
const reminderPlugin = fs.readFileSync(path.join(__dirname, '../tools/android/ReminderAlarmPlugin.java'), 'utf8');
if (!reminderPlugin.includes('setExactAndAllowWhileIdle') || !reminderPlugin.includes('ACTION_REQUEST_SCHEDULE_EXACT_ALARM') || !reminderPlugin.includes('public void stopSound(PluginCall call)')) throw new Error('Exact background reminder scheduling or stop-sound action is incomplete');
const reminderService = fs.readFileSync(path.join(__dirname, '../tools/android/ReminderAlarmService.java'), 'utf8');
if (!reminderService.includes('خاموش کردن زنگ') || !reminderService.includes('ToneGenerator')) throw new Error('Alarm sound/stop action is missing');
if (!reminderService.includes('setFullScreenIntent') || !reminderService.includes('STOP_REMINDER_SOUND') || !reminderService.includes('CLOSE_REMINDER')) throw new Error('Full-screen reminder and independent sound-stop controls missing');
const reminderActivity = fs.readFileSync(path.join(__dirname, '../tools/android/ReminderActivity.java'), 'utf8');
if (!reminderActivity.includes('خاموش کردن زنگ') || !reminderActivity.includes('بستن یادآوری و بازگشت به برنامه') || !reminderActivity.includes('STOP_REMINDER_SOUND')) throw new Error('Native reminder activity controls missing');
const androidPrep = fs.readFileSync(path.join(__dirname, '../tools/prepare-android-native.cjs'), 'utf8');
if (!androidPrep.includes('ReminderActivity.java') || !androidPrep.includes('USE_FULL_SCREEN_INTENT') || !androidPrep.includes('FileProvider') || !fs.existsSync(path.join(__dirname, '../tools/android/file_paths.xml'))) throw new Error('Android manifest/activity/file-share preparation missing');
if (fs.existsSync(path.join(__dirname, '../web/backup-saver-bridge.js'))) { const builtBridge = fs.readFileSync(path.join(__dirname, '../web/backup-saver-bridge.js'), 'utf8'); if (!builtBridge.includes('BackupSaver')) throw new Error('Built Capacitor JavaScript bridge is invalid'); }
if (!html.includes('if(saved){') || !html.includes('محل ذخیره را دوباره انتخاب کنید')) throw new Error('Backup dialog must remain open until save is confirmed');
const androidPlugin = fs.readFileSync(path.join(__dirname, '../tools/android/BackupSaverPlugin.java'), 'utf8');
if (!androidPlugin.includes('ACTION_CREATE_DOCUMENT') || !androidPlugin.includes('openOutputStream') || !androidPlugin.includes('exitApp') || !androidPlugin.includes('bytesWritten') || !androidPlugin.includes('public void printHtml(PluginCall call)')) throw new Error('Android native save dialog bridge incomplete');
if (!androidPlugin.includes('finishAndRemoveTask')) throw new Error('Android native task exit behavior missing');
if (!androidPlugin.includes('public void saveImageToGallery(PluginCall call)') || !androidPlugin.includes('galleryPermissionResult') || !androidPlugin.includes('MediaStore.Images.Media.EXTERNAL_CONTENT_URI') || !androidPlugin.includes('RELATIVE_PATH') || !androidPlugin.includes('bytesWritten')) throw new Error('Direct Android gallery image saving is incomplete');
if (!all.includes('async function saveCurrentReceipt()') || !all.includes('const r=x.r,blob=receiptBlob(r)') || !all.includes('saveBackupBlob(blob,name,mime)')) throw new Error('Transaction attachment save must save the actual selected document');
if (!reminderPlugin.includes('requestFullScreenIntentPermission') || !reminderPlugin.includes('canUseFullScreenIntent')) throw new Error('Android full-screen reminder permission flow missing');
if (!reminderPlugin.includes('public void pickSound(PluginCall call)') || !reminderPlugin.includes('ACTION_RINGTONE_PICKER') || !reminderPlugin.includes('takePersistableUriPermission') || !reminderPlugin.includes('putString("sound_uri"')) throw new Error('Native ringtone selection/persistence is incomplete');
if (!/putString\(id\s*\+\s*\"\.sound\"\s*,\s*soundUri\)/.test(reminderPlugin) || !/putExtra\(\"soundUri\"\s*,\s*soundUri\)/.test(reminderPlugin)) throw new Error('Selected ringtone is not attached to scheduled alarms');
if (!reminderService.includes('MediaPlayer') || !reminderService.includes('setLooping(true)') || !reminderService.includes('startChosenSound') || !reminderService.includes('stopSoundOnly()')) throw new Error('Selected ringtone playback/stop behavior is incomplete');
const reminderReceiver = fs.readFileSync(path.join(__dirname, '../tools/android/ReminderAlarmReceiver.java'), 'utf8');
if (!reminderReceiver.includes('soundUri') || !reminderReceiver.includes('ACTION_BOOT_COMPLETED') && !reminderReceiver.includes('Intent.ACTION_BOOT_COMPLETED')) throw new Error('Selected ringtone is not restored after reboot');
if (!reminderReceiver.includes('id + ".sound"') || !reminderReceiver.includes('selectedSound')) throw new Error('Reminder sound preference fallback is missing during reboot restore');
if (!reminderPlugin.includes('soundUri.trim().isEmpty()') || !reminderPlugin.includes('selectedSound')) throw new Error('Empty reminder sound must fall back to the saved selected ringtone');
if (!reminderService.includes('TYPE_ALARM') || !reminderService.includes('toneLoop') || !reminderService.includes('postDelayed(this, 1600)')) throw new Error('Alarm sound fallback must continue until manually stopped');
if (!reminderService.includes('return START_NOT_STICKY') || !reminderService.includes('ACTION_STOP_SOUND')) throw new Error('Stopping reminder sound must not restart playback');
if (!androidPrep.includes('registerPlugin(BackupSaverPlugin.class)')) throw new Error('Android native plugin registration missing');
const sw = fs.readFileSync(path.join(__dirname, '../web/sw.js'), 'utf8');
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
  const licenseCtx = { crypto, TextEncoder, TextDecoder, Uint8Array, atob, btoa, console, Date, JSON, Number, String, RegExp,
    normPhone: value => String(value).replace(/[^0-9]/g, '') };
  vm.createContext(licenseCtx);
  vm.runInContext(licenseCode, licenseCtx);
  // Exercise the repair utility with a temporary key pair; never use a real private key in tests.
  const repairRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'hf-key-repair-'));
  const repairProject = path.join(repairRoot, 'project');
  fs.mkdirSync(path.join(repairProject, 'web'), {recursive:true});
  const placeholderHtml = '<script>const LICENSE_PUBLIC_KEY = {kty:\"EC\",crv:\"P-256\",x:\"old\",y:\"old\",ext:true};</script>';
  fs.writeFileSync(path.join(repairProject, 'package.json'), JSON.stringify({name:'hesab-family',version:'5.1.6'}));
  fs.writeFileSync(path.join(repairProject, 'web', 'index.html'), placeholderHtml);
  fs.writeFileSync(path.join(repairProject, 'index.html'), placeholderHtml);
  const repairKeyPath = path.join(repairRoot, 'owner-private.pem');
  fs.writeFileSync(repairKeyPath, keypair.privateKey.export({type:'pkcs8',format:'pem'}));
  childProcess.execFileSync(process.execPath, [path.join(__dirname, '../repair-license-key.cjs'), repairProject, repairKeyPath], {stdio:'pipe'});
  const repairedHtml = fs.readFileSync(path.join(repairProject, 'web', 'index.html'), 'utf8');
  if (!repairedHtml.includes('\"x\":\"' + pub.x + '\"') || !repairedHtml.includes('\"y\":\"' + pub.y + '\"')) throw new Error('Local key repair did not embed the matching public key');
  if (fs.readFileSync(path.join(repairProject, 'web', 'index.html'), 'utf8') !== fs.readFileSync(path.join(repairProject, 'index.html'), 'utf8')) throw new Error('Local key repair did not synchronize app entrypoints');
  if (!fs.readFileSync(path.join(repairProject, '.gitignore'), 'utf8').includes('owner-private.pem')) throw new Error('Private key ignore rule was not added');
  const payload = {app:'hesab-family',v:1,type:'buyer',phone:'09123456789',issuedAt:Date.now(),expiresAt:null,licenseId:'test-license'};
  const canonical = JSON.stringify({app:payload.app,v:payload.v,type:payload.type,phone:payload.phone,issuedAt:payload.issuedAt,expiresAt:payload.expiresAt,licenseId:payload.licenseId});
  const signature = nodeCrypto.sign('sha256', Buffer.from(canonical), {key:keypair.privateKey,dsaEncoding:'ieee-p1363'}).toString('base64');
  const signed = {payload,signature};
  if (!(await licenseCtx.verifySignedLicense(signed))) throw new Error('Valid signed license rejected');
  const b64url = value => Buffer.from(value).toString('base64').replace(/=/g,'').replace(/\+/g,'-').replace(/\//g,'_');
  const compactCode = 'HFL1.' + b64url(JSON.stringify(payload)) + '.' + b64url(Buffer.from(signature,'base64'));
  if (!(await licenseCtx.verifySignedLicense(compactCode))) throw new Error('Valid compact buyer license code rejected');
  const tempRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'hf-license-test-'));
  const licenseDir = path.join(tempRoot, 'tools', 'license');
  const issuerDir = path.join(tempRoot, 'tools', 'license-issuer');
  fs.mkdirSync(licenseDir, {recursive:true}); fs.mkdirSync(issuerDir, {recursive:true});
  fs.copyFileSync(path.join(__dirname, '../tools/license/issue-license.cjs'), path.join(licenseDir, 'issue-license.cjs'));
  fs.writeFileSync(path.join(issuerDir, 'owner-private.pem'), keypair.privateKey.export({type:'pkcs8',format:'pem'}));
  childProcess.execFileSync(process.execPath, [path.join(licenseDir, 'issue-license.cjs'), 'buyer', '09123456789'], {cwd:tempRoot,stdio:'pipe'});
  const generatedCode = fs.readFileSync(path.join(licenseDir, 'HesabFamily-BUYER-09123456789.txt'),'utf8').trim();
  if (!(await licenseCtx.verifySignedLicense(generatedCode))) throw new Error('Offline buyer issuer generated an invalid code');

  const tamperedCode = 'HFL1.' + b64url(JSON.stringify({...payload,phone:'09111111111'})) + '.' + compactCode.split('.')[2];
  if (await licenseCtx.verifySignedLicense(tamperedCode)) throw new Error('Tampered compact license code accepted');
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
  const legacyV1 = new Uint8Array(encrypted); legacyV1[0] = 1;
  const restoredV1 = await backupCtx.decryptData(legacyV1, 'test-password-strong');
  if (Buffer.from(restoredV1).compare(Buffer.from(original)) !== 0) throw new Error('Legacy encrypted backup v1 compatibility failed');
  let wrongPasswordRejected = false;
  try { await backupCtx.decryptData(encrypted, 'wrong-password'); } catch (_) { wrongPasswordRejected = true; }
  if (!wrongPasswordRejected) throw new Error('Wrong backup password accepted');
}

const normalizerStart = html.indexOf('function normalizeBackupPayload(input)');
const normalizerEnd = html.indexOf('\nfunction encRestoreOpen()', normalizerStart);
if (normalizerStart < 0 || normalizerEnd < 0) throw new Error('Backup compatibility helper section missing');
const backupCtx = {};
vm.createContext(backupCtx);
vm.runInContext(html.slice(normalizerStart, normalizerEnd), backupCtx);
const legacyDb = {schema: 8, accounts:[{id:'old-a',name:'حساب قدیمی'}], trans:[{id:1}], documents:[]};
const legacyDirect = backupCtx.validateBackupPayload(backupCtx.normalizeBackupPayload(legacyDb), 'legacy-direct.json');
if (legacyDirect.data.accounts[0].id !== 'old-a') throw new Error('Legacy direct JSON backup was not normalized');
const legacyWrapped = backupCtx.validateBackupPayload(backupCtx.normalizeBackupPayload({version:1,data:JSON.stringify(legacyDb),docFiles:{}}), 'legacy-wrapped.json');
if (legacyWrapped.data.accounts[0].name !== 'حساب قدیمی') throw new Error('Legacy JSON-string data wrapper was not normalized');
const nested = backupCtx.validateBackupPayload(backupCtx.normalizeBackupPayload({payload:{data:legacyDb},attachments:{'doc-1':'data:application/pdf;base64,AA=='}}), 'legacy-nested.json');
if (!nested.docFiles['doc-1']) throw new Error('Legacy attachment map was not retained');
const continuation = backupCtx.validateBackupPayload(backupCtx.normalizeBackupPayload({version:2,partInfo:{current:2,total:2,partId:'test'},data:null,docFiles:{'doc-2':'data:image/png;base64,AA=='}}), 'part-two.hesab');
if (!continuation.partInfo || continuation.partInfo.current !== 2) throw new Error('Multi-part backup continuation was not retained');

cryptographicChecks().then(() => {
  console.log(JSON.stringify({ result: 'PASS', inlineScripts: scripts.length, uniqueHtmlIds: ids.length, duplicateIds: 0, trialDays: 90, signedLicenseVerification: 'pass (valid accepted, tampered rejected)', licenseKeyRepair: 'pass (public key derived locally; private key not copied)', encryptedBackup: 'pass (AES-GCM/PBKDF2 v1/v2; wrong password rejected)', documentArchive: 'present', legacyBackupNormalization: 'pass (direct JSON, wrapped JSON, nested payload, multipart continuation)', nativeGalleryAndSharesheet: 'source guards pass; Android build/device test pending', reminderSoundAndFullScreen: 'source guards pass; Android build/device test pending', rtl: true, manifest: 'valid', serviceWorker: 'syntax valid' }, null, 2));
}).catch(error => { console.error(error); process.exit(1); });
