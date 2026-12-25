'use strict';
// Repair the app's embedded PUBLIC key from the local issuer PRIVATE key.
// The private key is read locally and is never copied into the project.
// Run from the private signer folder: node repair-license-key.cjs
// Optional: node repair-license-key.cjs "D:\\path\\to\\project" "D:\\path\\to\\owner-private.pem"
var fs = require('fs');
var path = require('path');
var crypto = require('crypto');

function isProject(dir) {
  try {
    var pkg = JSON.parse(fs.readFileSync(path.join(dir, 'package.json'), 'utf8'));
    return pkg.name === 'hesab-family' && fs.existsSync(path.join(dir, 'web', 'index.html')) && fs.existsSync(path.join(dir, 'index.html'));
  } catch (_) { return false; }
}
function skipDir(name) { return name === 'node_modules' || name === '.git' || name === 'android' || name === 'release' || name === 'dist' || name === 'out'; }
function findProjects(start, maxDepth, out, seen) {
  if (maxDepth < 0 || out.length > 100) return;
  var real;
  try { real = fs.realpathSync(start); } catch (_) { return; }
  if (seen[real]) return;
  seen[real] = true;
  if (isProject(real)) { out.push(real); return; }
  var entries;
  try { entries = fs.readdirSync(real, { withFileTypes: true }); } catch (_) { return; }
  for (var i = 0; i < entries.length; i++) {
    if (!entries[i].isDirectory() || skipDir(entries[i].name)) continue;
    findProjects(path.join(real, entries[i].name), maxDepth - 1, out, seen);
  }
}
function locateProject(explicit) {
  if (explicit) {
    var given = path.resolve(explicit);
    if (isProject(given)) return given;
    throw new Error('پوشه منبع انتخاب‌شده معتبر نیست: ' + given);
  }
  var candidates = [], seen = Object.create(null), cur = process.cwd();
  for (var up = 0; up < 5 && cur; up++) {
    findProjects(cur, 4, candidates, seen);
    var parent = path.dirname(cur);
    if (parent === cur) break;
    cur = parent;
  }
  if (!candidates.length) throw new Error('پوشه منبع برنامه پیدا نشد. فایل ZIP منبع را از حالت فشرده خارج کنید و مسیر پوشه اصلی را به‌عنوان آرگومان اول بدهید.');
  candidates.sort(function (a, b) {
    function score(p) {
      var pkg = JSON.parse(fs.readFileSync(path.join(p, 'package.json'), 'utf8'));
      var n = pkg.version === '5.1.6' ? 100 : 0;
      try { n += Math.floor(fs.statSync(path.join(p, 'web', 'index.html')).mtimeMs / 1000000000); } catch (_) {}
      return n;
    }
    return score(b) - score(a);
  });
  if (candidates.length > 1) console.log('چند پوشه منبع پیدا شد؛ جدیدترین نامزد انتخاب شد: ' + candidates[0]);
  return candidates[0];
}
function locatePrivateKey(explicit) {
  var list = [];
  if (explicit) list.push(path.resolve(explicit));
  if (process.env.HF_LICENSE_PRIVATE_KEY) list.push(path.resolve(process.env.HF_LICENSE_PRIVATE_KEY));
  list.push(path.join(process.cwd(), 'owner-private.pem'));
  list.push(path.join(__dirname, 'owner-private.pem'));
  var cur = process.cwd();
  for (var i = 0; i < 6 && cur; i++) {
    list.push(path.join(cur, 'hf515_signer_private', 'owner-private.pem'));
    list.push(path.join(cur, 'tools', 'license-issuer', 'owner-private.pem'));
    list.push(path.join(cur, 'owner-private.pem'));
    var parent = path.dirname(cur); if (parent === cur) break; cur = parent;
  }
  for (var j = 0; j < list.length; j++) if (fs.existsSync(list[j]) && fs.statSync(list[j]).isFile()) return list[j];
  throw new Error('فایل owner-private.pem پیدا نشد. آن را فقط در پوشه محرمانه خود نگه دارید و مسیرش را به‌عنوان آرگومان دوم بدهید.');
}
function deriveJwk(privatePath) {
  var privateKey = fs.readFileSync(privatePath, 'utf8');
  var publicKey = crypto.createPublicKey(privateKey);
  if (publicKey.asymmetricKeyType !== 'ec') throw new Error('کلید انتخاب‌شده از نوع EC نیست.');
  var der = publicKey.export({ type: 'spki', format: 'der' });
  var oid = Buffer.from([0x06,0x08,0x2a,0x86,0x48,0xce,0x3d,0x03,0x01,0x07]);
  if (der.indexOf(oid) < 0) throw new Error('کلید باید از منحنی P-256 باشد.');
  var point = der.slice(der.length - 65);
  if (point.length !== 65 || point[0] !== 0x04) throw new Error('ساختار کلید عمومی P-256 قابل تشخیص نیست.');
  function b64url(buf) { return buf.toString('base64').replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_'); }
  return { kty: 'EC', crv: 'P-256', x: b64url(point.slice(1, 33)), y: b64url(point.slice(33, 65)), ext: true };
}
function patchFile(file, jwk) {
  var source = fs.readFileSync(file, 'utf8');
  var re = /const LICENSE_PUBLIC_KEY\s*=\s*\{[^}]*\};/;
  if (!re.test(source)) throw new Error('تعریف کلید عمومی در فایل پیدا نشد: ' + file);
  var replacement = 'const LICENSE_PUBLIC_KEY = ' + JSON.stringify(jwk) + ';';
  var updated = source.replace(re, replacement);
  if (updated !== source) fs.writeFileSync(file, updated, 'utf8');
}
function ensureGitIgnore(project) {
  var file = path.join(project, '.gitignore');
  var existing = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
  var rules = ['# Never commit license signing private keys', 'owner-private.pem', '*.private.pem', '*_private.pem', 'hf515_signer_private/'];
  var lines = existing.split(/\r?\n/);
  var add = rules.filter(function (r) { return lines.indexOf(r) < 0; });
  if (add.length) fs.writeFileSync(file, existing + (existing && !/\n$/.test(existing) ? '\n' : '') + add.join('\n') + '\n', 'utf8');
}
(function main() {
  try {
    var project = locateProject(process.argv[2]);
    var privatePath = locatePrivateKey(process.argv[3]);
    var jwk = deriveJwk(privatePath);
    var files = [path.join(project, 'web', 'index.html'), path.join(project, 'index.html')];
    files.forEach(function (f) { patchFile(f, jwk); });
    ensureGitIgnore(project);
    // Confirm active web/root entrypoints now contain the exact same public key.
    var a = fs.readFileSync(path.join(project, 'web', 'index.html'), 'utf8');
    var b = fs.readFileSync(path.join(project, 'index.html'), 'utf8');
    if (a !== b) throw new Error('فایل index.html اصلی و web/index.html همسان نیستند.');
    console.log('\nموفق: کلید عمومی برنامه با کلید خصوصی محلی صادرکننده هماهنگ شد.');
    console.log('پوشه منبع: ' + project);
    console.log('فایل کلید خصوصی فقط خوانده شد و کپی یا بارگذاری نشد.');
    console.log('اکنون پوشه منبع را در شاخه build-final-515 بارگذاری کنید تا GitHub نسخه‌های ویندوز و اندروید را بسازد.');
  } catch (e) {
    console.error('\nخطا: ' + e.message);
    process.exitCode = 1;
  }
})();
