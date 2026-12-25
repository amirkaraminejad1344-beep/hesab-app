'use strict';
// Offline license signer. Keep this file and owner-private.pem outside the app/repository.
// Usage: node issue-license.cjs owner 09xxxxxxxxx
//        node issue-license.cjs buyer 09xxxxxxxxx
// Optional third argument: output JSON path.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

function fail(message) { console.error(message); process.exit(1); }
const type = String(process.argv[2] || '').toLowerCase();
const phone = String(process.argv[3] || '').replace(/[۰-۹]/g, d => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d))).replace(/[٠-٩]/g, d => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d))).replace(/[^0-9]/g, '');
if (type !== 'owner' && type !== 'buyer') fail('نوع مجوز باید owner یا buyer باشد.');
if (!/^09\d{9}$/.test(phone)) fail('شماره موبایل باید ۱۱ رقم و با 09 شروع شود.');
function locatePrivateKey() {
  const candidates = [];
  if (process.env.HF_LICENSE_PRIVATE_KEY) candidates.push(path.resolve(process.env.HF_LICENSE_PRIVATE_KEY));
  candidates.push(path.join(process.cwd(), 'owner-private.pem'));
  candidates.push(path.join(process.cwd(), 'hf515_signer_private', 'owner-private.pem'));
  candidates.push(path.join(__dirname, 'owner-private.pem'));
  candidates.push(path.join(__dirname, '..', 'license-issuer', 'owner-private.pem'));
  let current = process.cwd();
  for (let i = 0; i < 7 && current; i++) {
    candidates.push(path.join(current, 'hf515_signer_private', 'owner-private.pem'));
    candidates.push(path.join(current, 'owner-private.pem'));
    const parent = path.dirname(current);
    if (parent === current) break;
    current = parent;
  }
  return candidates.find(candidate => {
    try { return fs.existsSync(candidate) && fs.statSync(candidate).isFile(); } catch (_) { return false; }
  });
}
const keyPath = locatePrivateKey();
if (!keyPath) fail('فایل محرمانه owner-private.pem پیدا نشد. آن را فقط در پوشه hf515_signer_private نگه دارید؛ هرگز در GitHub بارگذاری نکنید.');
const output = process.argv[4] ? path.resolve(process.argv[4]) : path.join(__dirname, 'HesabFamily-' + type.toUpperCase() + '-' + phone + '.json');
const payload = {
  app: 'hesab-family',
  v: 1,
  type: type,
  phone: phone,
  issuedAt: Date.now(),
  expiresAt: null,
  licenseId: crypto.randomBytes(16).toString('hex')
};
const canonical = JSON.stringify({
  app: payload.app,
  v: payload.v,
  type: payload.type,
  phone: payload.phone,
  issuedAt: payload.issuedAt,
  expiresAt: payload.expiresAt,
  licenseId: payload.licenseId
});
try {
  const privateKey = fs.readFileSync(keyPath, 'utf8');
  const signature = crypto.sign('sha256', Buffer.from(canonical, 'utf8'), {
    key: privateKey,
    dsaEncoding: 'ieee-p1363'
  }).toString('base64');
  fs.writeFileSync(output, JSON.stringify({ payload: payload, signature: signature }, null, 2), { flag: 'wx' });
  const b64url = value => Buffer.from(value).toString('base64').replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');
  const code = 'HFL1.' + b64url(JSON.stringify(payload)) + '.' + b64url(Buffer.from(signature, 'base64'));
  const codePath = output.replace(/\.json$/i, '') + '.txt';
  fs.writeFileSync(codePath, code + '\n', { flag: 'wx' });
  console.log('SUCCESS: Signed ' + type + ' license created: ' + output);
  console.log('Shareable license code saved to: ' + codePath);
  console.log('Give the buyer the code or JSON file. Never copy or upload owner-private.pem.');
} catch (error) {
  fail('صدور مجوز انجام نشد: ' + (error && error.message ? error.message : String(error)));
}
