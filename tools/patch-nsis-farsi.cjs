'use strict';

const fs = require('fs');
const modulePath = require.resolve('app-builder-lib/out/util/langs');
const marker = '// HesabFamily Persian NSIS locale compatibility patch';

let source = fs.readFileSync(modulePath, 'utf8');
if (!source.includes(marker)) {
  if (!source.includes('langIdToName') || !source.includes('lcid')) {
    throw new Error('ساختار فایل زبان electron-builder با نسخه مورد انتظار مطابقت ندارد.');
  }

  source += `
\n${marker}\nexports.langIdToName.fa = "Farsi";\nexports.lcid.fa_IR = 1065;\n`;
  fs.writeFileSync(modulePath, source, 'utf8');
}

const langs = require(modulePath);
if (!langs.langIdToName || langs.langIdToName.fa !== 'Farsi' ||
    !langs.lcid || Number(langs.lcid.fa_IR) !== 1065) {
  throw new Error('تنظیم زبان فارسی برای نصب‌کننده انجام نشد.');
}

console.log('NSIS Persian locale ready: fa_IR -> Farsi (LCID 1065)');
