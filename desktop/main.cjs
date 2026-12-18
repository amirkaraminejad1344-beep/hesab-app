const { app, BrowserWindow, dialog, ipcMain } = require('electron');
const fs = require('fs').promises;
const path = require('path');

ipcMain.handle('backup:save', async (event, payload) => {
  if (!payload || typeof payload.dataBase64 !== 'string' || typeof payload.name !== 'string') {
    throw new Error('اطلاعات فایل پشتیبان نامعتبر است');
  }
  const result = await dialog.showSaveDialog(BrowserWindow.fromWebContents(event.sender), {
    title: 'انتخاب محل ذخیره پشتیبان',
    defaultPath: payload.name,
    buttonLabel: 'ذخیره'
  });
  if (result.canceled || !result.filePath) return { saved: false, canceled: true };
  const raw = payload.dataBase64.replace(/^data:[^,]*,/, '');
  await fs.writeFile(result.filePath, Buffer.from(raw, 'base64'));
  return { saved: true, filePath: result.filePath };
});


const autoBackupSettingsPath = () => path.join(app.getPath('userData'), 'auto-backup-folder.json');
async function readAutoBackupFolder() {
  try { const cfg = JSON.parse(await fs.readFile(autoBackupSettingsPath(), 'utf8')); return typeof cfg.folder === 'string' ? cfg.folder : ''; }
  catch (_) { return ''; }
}

ipcMain.handle('backup:auto-folder:get', async () => {
  const folder = await readAutoBackupFolder();
  return { selected: !!folder, folder };
});

ipcMain.handle('backup:auto-folder:choose', async (event) => {
  const result = await dialog.showOpenDialog(BrowserWindow.fromWebContents(event.sender), {
    title: 'انتخاب پوشه پشتیبان‌گیری خودکار',
    properties: ['openDirectory', 'createDirectory']
  });
  if (result.canceled || !result.filePaths || !result.filePaths[0]) return { selected: false, canceled: true };
  const folder = result.filePaths[0];
  await fs.mkdir(folder, { recursive: true });
  await fs.mkdir(app.getPath('userData'), { recursive: true });
  await fs.writeFile(autoBackupSettingsPath(), JSON.stringify({ folder }), 'utf8');
  return { selected: true, folder };
});

ipcMain.handle('backup:auto-save', async (_event, payload) => {
  if (!payload || typeof payload.dataBase64 !== 'string' || typeof payload.name !== 'string') throw new Error('اطلاعات پشتیبان خودکار نامعتبر است');
  const folder = await readAutoBackupFolder();
  if (!folder) return { saved: false, needsFolder: true };
  await fs.mkdir(folder, { recursive: true });
  const raw = payload.dataBase64.replace(/^data:[^,]*,/, '');
  const target = path.join(folder, path.basename(payload.name));
  await fs.writeFile(target, Buffer.from(raw, 'base64'));
  const names = (await fs.readdir(folder)).filter(n => /^family-auto-backup-.*\.json$/i.test(n));
  const files = await Promise.all(names.map(async name => { const full = path.join(folder, name); const stat = await fs.stat(full); return { full, mtime: stat.mtimeMs }; }));
  files.sort((a, b) => a.mtime - b.mtime);
  while (files.length > 3) { const old = files.shift(); if (old.full !== target) await fs.unlink(old.full).catch(() => {}); }
  return { saved: true, filePath: target };
});

ipcMain.handle('app:quit', () => { app.quit(); return { closed: true }; });

function createWindow() {
  const win = new BrowserWindow({
    width: 1280,
    height: 850,
    minWidth: 900,
    minHeight: 650,
    autoHideMenuBar: true,
    icon: path.join(__dirname, '..', 'icon.ico'),
    backgroundColor: '#f5f7fa',
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      nodeIntegration: false,
      contextIsolation: true,
      sandbox: true
    }
  });
  win.loadFile(path.join(__dirname, '..', 'web', 'index.html'));
}
app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});
app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
