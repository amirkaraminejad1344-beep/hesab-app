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
const phone = String(process.argv[3] || '').replace(/[^0-9]/g, '');
if (type !== 'owner' && type !== 'buyer') fail('نوع مجوز باید owner یا buyer باشد.');
if (!/^09\d{9}$/.test(phone)) fail('شماره موبایل باید ۱۱ رقم و با 09 شروع شود.');
const keyPath = path.join(__dirname, 'owner-private.pem');
if (!fs.existsSync(keyPath)) fail('فایل owner-private.pem باید کنار این اسکریپت باشد.');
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
  console.log('SUCCESS: Signed ' + type + ' license created: ' + output);
  console.log('Import this JSON file in the app. Never copy or upload owner-private.pem.');
} catch (error) {
  fail('صدور مجوز انجام نشد: ' + (error && error.message ? error.message : String(error)));
}
