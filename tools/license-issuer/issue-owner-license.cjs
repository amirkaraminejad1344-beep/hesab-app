'use strict';
const fs = require('fs');
const crypto = require('crypto');
const readline = require('readline');
const path = require('path');
const rl = readline.createInterface({input: process.stdin, output: process.stdout});
const ask = q => new Promise(resolve => rl.question(q, resolve));
function normalizePhone(s){ return String(s||'').replace(/[۰-۹]/g,d=>'۰۱۲۳۴۵۶۷۸۹'.indexOf(d)).replace(/[٠-٩]/g,d=>'٠١٢٣٤٥٦٧٨٩'.indexOf(d)).replace(/\D/g,''); }
(async()=>{
 try {
  const phone = normalizePhone(await ask('Owner mobile number (09xxxxxxxxx): '));
  if(!/^09\d{9}$/.test(phone)) throw new Error('Invalid Iranian mobile number.');
  const keyPath = path.join(__dirname, 'owner-private.pem');
  if(!fs.existsSync(keyPath)) throw new Error('owner-private.pem not found. Keep it beside this script.');
  const payload = {app:'hesab-family',v:1,type:'owner',phone,issuedAt:Date.now(),expiresAt:null,licenseId:'OWN-'+crypto.randomBytes(8).toString('hex').toUpperCase()};
  const canonical = JSON.stringify({app:payload.app,v:payload.v,type:payload.type,phone:payload.phone,issuedAt:payload.issuedAt,expiresAt:payload.expiresAt,licenseId:payload.licenseId});
  const privateKey = fs.readFileSync(keyPath,'utf8');
  const signature = crypto.sign('sha256',Buffer.from(canonical,'utf8'),{key:privateKey,dsaEncoding:'ieee-p1363'}).toString('base64');
  const license = {payload,signature};
  const out = path.join(process.cwd(),`HesabFamily-OWNER-${phone}.json`);
  fs.writeFileSync(out,JSON.stringify(license,null,2),'utf8');
  console.log('\nSUCCESS: Permanent owner license created: '+out);
  console.log('Import this JSON file in Family Accounting. Do not upload or share the private key.');
 } catch(e){ console.error('\nERROR: '+e.message); process.exitCode=1; }
 finally { rl.close(); }
})();
